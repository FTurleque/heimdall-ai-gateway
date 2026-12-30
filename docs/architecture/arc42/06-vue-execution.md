# 6. Vue d'exécution

> **Version** : 1.19.0  
> **LastUpdate** : 2026-12-30  
> **But** : Montrer comment les blocs collaborent dans le temps, en marche normale, en erreur et en exploitation.

Les scénarios 6.1 à 6.5 et 6.7 à 6.10 décrivent la passerelle de `prototypes/quarkus-gateway/` ; les noms sont ceux du [chapitre 5](05-vue-blocs.md). Le scénario 6.6 est réalisé et [essayé sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) ; ses participants portent les noms du [chapitre 3](03-contexte-perimetre.md), et les composants qui l'exécutent sont ceux de la vue « Vecteurs » du [chapitre 5](05-vue-blocs.md#vecteurs). L'essai du 18 décembre 2026 qualifie le profil avec GPU, pas le processeur seul.

L'ordre des contrôles et les états sont dessinés par capacité : [réception](../diagrams/request-intake.md), [résumé](../diagrams/local-summary.md), [vecteurs](../diagrams/local-embeddings.md), [génération](../diagrams/local-generation.md), [stratégie de prompt](../diagrams/prompt-strategy.md).

## 6.1 Scénario nominal — résumer un article

**Déclencheur** : ARGOS envoie un texte et, au choix, un schéma de réponse. **Précondition** : modèle en mémoire ([sinon](#charger-le-modèle-dune-demande)), cloud du moteur désactivé. **Résultat** : 200 avec `summary`, ou `output` conforme au schéma.

**Type** : `sequenceDiagram` · **Portée** : demande acceptée

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant summaryResource as SummaryResource
    participant requestIntake as RequestIntake
    participant summarizeUseCase as SummarizeUseCase
    participant clientPolicy as ClientPolicy
    participant admissionGate as AdmissionGate
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant ollama as Ollama

    argos->>summaryResource: POST /v1/summaries
    summaryResource->>requestIntake: Confie la réception
    requestIntake->>summarizeUseCase: Autorise le jeton
    summarizeUseCase->>clientPolicy: Vérifie le droit « summary »
    clientPolicy-->>summarizeUseCase: Client
    requestIntake->>summaryResource: Demande autorisée
    summaryResource->>summaryResource: Contrôle la taille, les champs et le schéma
    summaryResource->>summarizeUseCase: Exécute avec le texte et le schéma
    summarizeUseCase->>admissionGate: Demande une place
    admissionGate-->>summarizeUseCase: Permis
    summarizeUseCase->>ollamaAdapter: Demande un résumé, temps restant
    ollamaAdapter->>ollama: GET /api/status
    ollama-->>ollamaAdapter: Cloud désactivé
    ollamaAdapter->>ollama: POST /api/chat, stream=false
    ollama-->>ollamaAdapter: Réponse complète
    ollamaAdapter->>ollamaAdapter: Vérifie fin, taille et conformité au schéma
    ollamaAdapter-->>summarizeUseCase: Réponse vérifiée
    summarizeUseCase->>admissionGate: Rend le permis
    summarizeUseCase-->>summaryResource: Réponse et durées
    summaryResource-->>argos: 200 avec summary ou output
```

## 6.2 Scénario d'erreur — demande refusée avant inférence

**Détection** : avant tout envoi de texte à Ollama. **Effet** : code stable, aucune consommation. **Journal** : alias et issue, sans contenu. **Reprise** : décision du client.

**Type** : `sequenceDiagram` · **Portée** : refus

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant summaryResource as SummaryResource
    participant requestIntake as RequestIntake
    participant summarizeUseCase as SummarizeUseCase
    participant clientQuota as ClientQuota
    participant admissionGate as AdmissionGate

    argos->>summaryResource: POST /v1/summaries
    summaryResource->>requestIntake: Confie la réception
    requestIntake->>summarizeUseCase: Autorise le jeton
    alt Jeton absent ou inconnu
        summaryResource-->>argos: 401 UNAUTHENTICATED
    else Opération interdite
        summaryResource-->>argos: 403 FORBIDDEN
    else Corps au-delà de la borne de l'opération
        summaryResource-->>argos: 413 TOO_LARGE
    else Champ inconnu, texte ou schéma refusé
        summaryResource-->>argos: 400 INVALID_INPUT
    else Quota de l'application épuisé
        summarizeUseCase->>clientQuota: Réserve une demande
        clientQuota-->>summarizeUseCase: Refus
        summaryResource-->>argos: 429 QUOTA_EXHAUSTED, Retry-After
    else File de l'application pleine ou attente maximale dépassée
        summarizeUseCase->>admissionGate: Demande une place
        admissionGate-->>summarizeUseCase: Refus
        summaryResource-->>argos: 429 BUSY
    else Échéance totale atteinte en file
        summarizeUseCase->>admissionGate: Demande une place
        admissionGate-->>summarizeUseCase: Refus
        summaryResource-->>argos: 504 TIMEOUT
    end
    argos->>argos: Poursuit la collecte sans résumé
```

`SummarizeUseCase` atteint `ClientQuota` et `AdmissionGate` par `Admitter`. `RequestIntake` traduit chaque refus, écrit sa ligne de journal et le compte. Un corps annoncé à plus de 262 144 octets est refusé avant ces étapes ([6.7](#67-borner-la-lecture-dune-demande)), un type de média inattendu y donne 415. Après l'obtention d'une place, un texte qui dépasse le contexte du modèle donne 422 et un moteur dont le cloud n'est pas déclaré désactivé, ou dont l'état ne se lit pas, donne 503 ([6.3](#état-du-cloud-illisible)).

## 6.3 Scénario d'erreur — moteur en panne

**Détection** : connexion, contenu ou échéance. **Effet** : 502, 503 ou 504. **Reprise** : aucune répétition et aucun repli distant.

**Type** : `sequenceDiagram` · **Portée** : panne d'Ollama

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant summaryResource as SummaryResource
    participant summarizeUseCase as SummarizeUseCase
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant ollama as Ollama

    argos->>summaryResource: POST /v1/summaries
    summaryResource->>summarizeUseCase: Exécute avec le texte
    summarizeUseCase->>ollamaAdapter: Demande un résumé, temps restant
    ollamaAdapter->>ollama: GET /api/status, puis POST /api/chat
    alt Connexion refusée, coupée ou statut d'erreur
        ollama--xollamaAdapter: Échec
        summaryResource-->>argos: 503 UNAVAILABLE
    else Réponse à l'inférence illisible, vide, tronquée, trop grande ou non conforme au schéma
        ollama-->>ollamaAdapter: Corps refusé
        summaryResource-->>argos: 502 BAD_RESPONSE
    else Échéance dépassée
        ollamaAdapter->>ollama: Interrompt le transport
        summaryResource-->>argos: 504 TIMEOUT
    end
    argos->>argos: Poursuit la collecte sans résumé
```

### État du cloud illisible

**Détection** : lecture de l'état du moteur, avant tout envoi de texte. **Effet** : 503 `UNAVAILABLE`, comme pour un cloud actif : le doute vaut refus. **Reprise** : aucune répétition.

**Type** : `sequenceDiagram` · **Portée** : les trois opérations, une fois la place active obtenue ; éprouvé sur moteur simulé · **Exigences** : LOC-03, SCH-06, GNR-02-S5

```mermaid
sequenceDiagram
    autonumber
    participant app as Application
    participant useCase as Cas d'usage
    participant adapter as «adapter» du moteur
    participant ollama as Ollama

    app->>useCase: Demande autorisée et valide
    useCase->>useCase: Prend la place active
    useCase->>adapter: Demande un résultat
    adapter->>ollama: GET /api/status
    alt État lisible, cloud désactivé
        adapter->>ollama: Envoie le texte
        ollama-->>adapter: Sortie
        alt Sortie conforme
            useCase-->>app: 200
        else Nombre trop grand pour être représenté
            useCase-->>app: 502 BAD_RESPONSE
        end
    else État illisible, trop grand, absent ou cloud actif
        adapter-->>useCase: UNAVAILABLE, aucun texte envoyé
        useCase-->>app: 503 UNAVAILABLE
    else Échéance atteinte pendant la lecture
        adapter-->>useCase: TIMEOUT, aucun texte envoyé
        useCase-->>app: 504 TIMEOUT
    end
    useCase->>useCase: Rend la place active
```

L'adaptateur est `OllamaAdapter` pour un résumé ou une génération, `OllamaEmbeddings` pour un lot de vecteurs.

## 6.4 Scénario d'exploitation — démarrer et vérifier

**Contexte** : démarrage du poste. **Bonne fin** : `/health/ready` répond 200. **Point de non-retour** : aucun, le service ne modifie aucune donnée.

**Type** : `sequenceDiagram` · **Portée** : chargement, échauffement du modèle et sondes

```mermaid
sequenceDiagram
    autonumber
    participant exploitant as Exploitant
    participant modelKeeper as ModelKeeper
    participant healthResource as HealthResource
    participant availability as Availability
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant ollama as Ollama

    exploitant->>ollama: Démarre avec OLLAMA_NO_CLOUD=1
    loop Au démarrage puis toutes les 30 s
        alt Échauffement non encore réussi
            modelKeeper->>ollamaAdapter: Demande le chargement, sous la place active
            ollamaAdapter->>ollama: GET /api/status
            ollamaAdapter->>ollama: POST /api/generate, keep_alive 5 min
            modelKeeper->>ollamaAdapter: Demande le résumé d'un texte fixe
            ollamaAdapter->>ollama: POST /api/chat
            opt Compte de l'instruction manquant
                modelKeeper->>modelKeeper: Attend la mesure, puis reprend l'échauffement
            end
        else Échauffement acquis et place active libre
            modelKeeper->>ollamaAdapter: Le modèle est-il en mémoire ?
            ollamaAdapter->>ollama: GET /api/ps
            opt Modèle en mémoire
                modelKeeper->>ollamaAdapter: Prolonge son maintien, 2 s au plus
                ollamaAdapter->>ollama: POST /api/generate, keep_alive 5 min
            end
        end
    end
    exploitant->>healthResource: GET /health/live
    healthResource-->>exploitant: 200, processus actif
    exploitant->>healthResource: GET /health/ready
    healthResource->>availability: Demande l'état des opérations
    availability->>ollamaAdapter: Moteur joignable, cloud désactivé ?
    ollamaAdapter->>ollama: GET /api/status
    availability->>modelKeeper: Demande la disponibilité du résumé
    modelKeeper->>ollamaAdapter: Vérifie le modèle
    ollamaAdapter->>ollama: GET /api/tags et /api/version pour un profil, POST /api/show
    alt Échauffement réussi, runtime présent et cloud désactivé
        ollama-->>ollamaAdapter: Description du runtime
        healthResource-->>exploitant: 200, état des opérations
    else Échauffement non réussi, runtime absent ou non qualifié, cloud actif ou moteur arrêté
        healthResource-->>exploitant: 503, état des opérations
    end
```

Le statut ne porte que sur le résumé. `Availability` lit aussi l'état des vecteurs et de la génération, sans inférence, en 3 s au plus pour le relevé entier ([activité](../diagrams/service-observability.md#activité--état-des-opérations)).

Une panne du chargement ou de l'échauffement est journalisée quand l'état change, sans contenu. Le chargement et l'échauffement occupent la place active : une demande arrivée pendant ce temps attend dans la file de son application. Ils ne comptent dans aucun quota.

Après l'échauffement, un modèle évincé ne revient qu'avec une demande : le service reste prêt sans lui. Quand le maintien trouve le moteur injoignable, il oublie l'échauffement, et le service redevient prêt après un nouveau.

À l'arrêt du service, `ModelKeeper` interrompt son travail et en attend la fin 2 s au plus : un moteur bloqué ne retient pas l'arrêt. Au-delà, il journalise un avertissement sans contenu.

### Charger le modèle d'une demande

**Contexte** : la demande est admise et son modèle n'est pas en mémoire. **Bonne fin** : cette demande, ou la suivante, est servie. **Point de non-retour** : le chargement lancé, qui va à son terme ou à son échéance de 5 min.

**Type** : `sequenceDiagram` · **Portée** : les trois opérations, une fois la place active obtenue

```mermaid
sequenceDiagram
    autonumber
    participant app as Application
    participant useCase as Cas d'usage
    participant admission as Admission
    participant modelLoads as ModelLoads
    participant ollama as Ollama

    app->>useCase: Demande admise, contrôles passés
    useCase->>admission: Attend le modèle, dans l'échéance de la demande
    admission->>ollama: GET /api/ps
    alt Modèle en mémoire
        useCase->>ollama: Inférence
        useCase-->>app: 200
    else Chargement plus court que l'échéance
        admission->>modelLoads: Lance le chargement
        modelLoads->>ollama: Appel sans texte, 5 min au plus
        ollama-->>modelLoads: Modèle chargé
        useCase->>ollama: Inférence
        useCase-->>app: 200
    else Échéance ou départ du client pendant le chargement
        admission->>modelLoads: Lance le chargement
        modelLoads->>ollama: Appel sans texte, 5 min au plus
        useCase-->>app: 504 TIMEOUT, sauf si le client est parti
        ollama-->>modelLoads: Modèle chargé
        modelLoads-->>admission: Fin du chargement
        admission->>admission: Rend la place active
    else Chargement en échec
        admission->>modelLoads: Lance le chargement
        modelLoads->>ollama: Appel sans texte, 5 min au plus
        ollama--xmodelLoads: Échec
        admission->>admission: Rend la place active
        useCase-->>app: 503 UNAVAILABLE
    end
```

Tant que le chargement tient la place, les autres demandes attendent 10 s au plus, puis reçoivent 429 `BUSY`. La passerelle ne rejoue pas la demande. Un flux reçoit son refus avant le premier fragment. Chaque chargement laisse une ligne de journal : opération, issue et durée.

## 6.5 Abandon du client

En file, la demande est retirée ; elle reste comptée dans le quota de son application. Pendant le chargement de son modèle, la place reste prise jusqu'à la fin du chargement. Pendant l'inférence, la passerelle interrompt le transport vers Ollama et rend le permis à la fin locale du traitement. Une déconnexion ne prouve pas l'arrêt du calcul dans le moteur.

## 6.6 Calculer des vecteurs

**Déclencheur** : une application envoie un lot de textes. **Effet** : un vecteur par texte et la signature de leur espace, ou aucun vecteur. **Reprise** : aucune répétition. **État** : `EmbedUseCase` enchaîne ces étapes ; un jeton inconnu reçoit 401, un client sans le droit `vectors` 403, puis, sans politique vectorielle configurée, la réponse est 503 `UNAVAILABLE` sans appel au moteur. Quand la politique nomme un manifeste, le modèle doit avoir le condensé et le moteur la version minimale que ce manifeste déclare ([ARCH-013](../adr/ARCH-013-profil-de-vecteurs.md)). Contrat : [OpenAPI](../../api/heimdall.yaml). Composition de la signature : [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé.

**Type** : `sequenceDiagram` · **Portée** : lot accepté, [essayé sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md)

```mermaid
sequenceDiagram
    autonumber
    participant minos as MINOS
    participant heimdall as HEIMDALL
    participant ollama as Ollama

    minos->>heimdall: POST /v1/vectors, lot de textes
    heimdall->>ollama: GET /api/tags et GET /api/version
    opt Politique tirée d'un profil, condensé ou version hors du profil
        heimdall-->>minos: 503 UNAVAILABLE, fin sans inférence
    end
    heimdall->>ollama: POST /api/embed, truncate=false
    alt Un texte dépasse le contexte
        ollama-->>heimdall: Erreur sans position
        heimdall->>ollama: Soumet les textes un à un, dans l'ordre
        alt Texte trop long trouvé
            heimdall-->>minos: 422 CONTEXT_LIMIT et position
        else Échéance atteinte pendant la recherche
            heimdall-->>minos: 504 TIMEOUT, sans position
        end
    else Vecteurs rendus
        ollama-->>heimdall: Vecteurs
        heimdall->>ollama: Relit /api/tags et /api/version
        heimdall->>heimdall: Contrôle condensé, version, nombre, dimension, finitude et norme
        alt Contrôles réussis
            heimdall-->>minos: 200 avec vectors et signature
            minos->>minos: Compare signature.id à celui de son index
        else Modèle ou moteur remplacé
            heimdall-->>minos: 503 UNAVAILABLE
        else Résultat incomplet ou autre dimension que celle du profil
            heimdall-->>minos: 502 BAD_RESPONSE
        end
    end
```

Le lot entier, recherche de position comprise, occupe une place d'admission, rendue avec la réponse. La recherche recalcule jusqu'à un lot entier : sur processeur seul, l'échéance peut tomber avant la position ([mesure](../../benchmarks/m2/essai-reel-vecteurs.md#vec-04-dépassement-du-contexte)), et le 504 n'en désigne aucune (VEC-06). L'application refuse toute lecture et toute écriture quand `signature.id` diffère de celui de son index. Un modèle imposé par le client est refusé par 400 sans appel au moteur. Le journal ne porte ni texte, ni vecteur, ni champ de signature.

## 6.7 Borner la lecture d'une demande

**Détection** : longueur annoncée, puis temps écoulé depuis la fin des en-têtes. **Effet** : 413 ou connexion fermée, sans place d'admission ni appel au moteur. **Reprise** : décision du client.

**Type** : `sequenceDiagram` · **Portée** : de la connexion à la ressource, pour toute opération

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant bodyDeadline as BodyDeadline
    participant oversizedBody as OversizedBody
    participant summaryResource as SummaryResource

    argos->>bodyDeadline: En-têtes de la demande
    bodyDeadline->>bodyDeadline: Arme le délai de lecture, 10 s
    bodyDeadline->>oversizedBody: Transmet
    alt Longueur annoncée au-delà de 262 144 octets
        oversizedBody-->>argos: 413 TOO_LARGE, jeton non lu
        opt Plus de 4 Mio envoyés malgré le refus
            oversizedBody--xargos: Ferme la connexion
        end
    else Corps reçu en entier dans le délai
        argos->>summaryResource: Corps complet
        bodyDeadline->>bodyDeadline: Désarme le délai
        summaryResource->>summaryResource: Reçoit la demande (6.1)
    else Délai écoulé, corps incomplet
        bodyDeadline--xargos: Ferme la connexion
    end
```

Le délai s'arrête avec le corps : la durée de l'inférence n'y compte pas. Une connexion sans aucun trafic, en-têtes incomplets compris, est fermée après 5 min ; ce second délai court aussi pendant l'inférence et reste donc au-dessus de l'échéance commune et du plafond d'échéance des usages : sinon, la passerelle ne démarre pas. Une fermeture par `BodyDeadline` ou `OversizedBody` écrit une ligne de journal, avec sa seule raison. Valeurs et mesure : [rapport H-25](../../benchmarks/h25/rapport.md).

## 6.8 Deux applications, dont une sature

**Déclencheur** : ARGOS envoie plus de demandes que le moteur n'en traite, MINOS en envoie une. **Effet** : MINOS passe au tour suivant ; les refus d'ARGOS ne la touchent pas. **Reprise** : décision de chaque client. Décision : [ARCH-008](../adr/ARCH-008-isolation-des-applications.md).

**Type** : `sequenceDiagram` · **Portée** : admission de deux applications, traitement du moteur à une place

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant minos as MINOS
    participant admitter as Admitter
    participant clientQuota as ClientQuota
    participant admissionGate as AdmissionGate
    participant ollama as Ollama

    argos->>admitter: Demande autorisée
    admitter->>clientQuota: Réserve une demande d'ARGOS
    alt Quota épuisé
        admitter-->>argos: 429 QUOTA_EXHAUSTED
    else File d'ARGOS pleine
        admitter->>admissionGate: Entre dans la file d'ARGOS
        admitter->>clientQuota: Rend la demande réservée
        admitter-->>argos: 429 BUSY
    else Attente ou échéance dépassée
        admitter->>admissionGate: Attend son tour
        admitter-->>argos: 429 BUSY ou 504 TIMEOUT
    else Place obtenue
        admitter->>ollama: Inférence d'ARGOS par le cas d'usage
        ollama-->>argos: Résultat, place rendue
    end
    minos->>admitter: Demande autorisée
    admitter->>clientQuota: Réserve une demande de MINOS
    admitter->>admissionGate: Entre dans la file de MINOS
    admissionGate-->>admitter: Tour de MINOS, après le traitement en cours
    admitter->>ollama: Inférence de MINOS par le cas d'usage
    ollama-->>minos: Résultat, place rendue
```

Aucune issue d'ARGOS ne change celle de MINOS, sauf l'attente du traitement en cours. Avec plus de deux applications, l'attente compte un traitement par autre application dont la file n'est pas vide. Mesure sur moteur simulé : [rapport H-11](../../benchmarks/h11/rapport.md).

## 6.9 Générer sur consigne

**Déclencheur** : une application envoie un usage, une consigne, un texte ou une conversation et, au besoin, un schéma. **Effet** : un texte, ou un objet conforme au schéma, produit par le modèle que le serveur associe à cet usage de cette application. **Reprise** : aucune répétition. **État** : réalisé, [mesuré sur moteur simulé et sur Ollama](../../benchmarks/h32/rapport.md). Contrat : [OpenAPI](../../api/heimdall.yaml). Décision : [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md).

**Type** : `sequenceDiagram` · **Portée** : demande servie, refusée ou interrompue ; composants de la vue « Générations » du [chapitre 5](05-vue-blocs.md#générations)

```mermaid
sequenceDiagram
    autonumber
    participant application as Application cliente
    participant resource as GenerationResource
    participant useCase as GenerateUseCase
    participant admitter as Admitter
    participant adapter as OllamaAdapter
    participant ollama as Ollama

    application->>resource: POST /v1/generations
    resource->>useCase: Autorise le jeton
    alt Jeton inconnu ou droit absent
        useCase-->>resource: Refus
        resource-->>application: 401 ou 403, aucune inférence
    else Application autorisée
        resource->>useCase: Exécute usage, consigne, texte ou conversation, schéma
        alt Usage non déclaré pour l'application
            useCase-->>resource: FORBIDDEN
            resource-->>application: 403, aucune inférence
        else Consigne contraire à la stratégie, borne ou contexte dépassés
            useCase-->>resource: INVALID_INPUT ou CONTEXT_LIMIT
            resource-->>application: 400 ou 422, aucune inférence
        else Demande recevable
            useCase->>admitter: Demande une place
            alt Quota épuisé, file pleine ou attente expirée
                admitter-->>useCase: Refus
                resource-->>application: 429 QUOTA_EXHAUSTED ou BUSY
            else Place obtenue
                useCase->>adapter: Demande la sortie pour la route
                adapter->>ollama: GET /api/status
                opt Route vers un profil publié
                    adapter->>ollama: GET /api/tags, puis /api/version si une version minimale est déclarée
                end
                adapter->>ollama: POST /api/show
                adapter->>ollama: POST /api/chat, modèle de l'usage
                alt Sortie complète, dans la longueur de l'usage
                    ollama-->>adapter: Arrêt normal
                    useCase->>admitter: Rend la place
                    resource-->>application: 200, text ou output
                else Sortie coupée, vide, trop longue ou non conforme
                    ollama-->>adapter: Sortie refusée
                    useCase->>admitter: Rend la place
                    resource-->>application: 502 BAD_RESPONSE
                else Panne, modèle absent, runtime non qualifié ou échéance de l'usage
                    ollama--xadapter: Échec
                    useCase->>admitter: Rend la place
                    resource-->>application: 503 ou 504, sans répétition
                end
            end
        end
    end
```

Un runtime différent de celui du profil, ou un moteur trop ancien, reçoit 503 avant `/api/show` et sans inférence (PID-02, PID-03). Tout refus antérieur à la place ne consomme ni quota ni inférence, et toute place prise est rendue, quelle que soit l'issue. L'échéance court depuis la réception, attente comprise ; elle vient de la route de l'usage, ou de la valeur commune de 30 s. L'attente en file, elle, reste de 10 s pour tous : derrière un usage long, la demande d'une autre application reçoit `BUSY`. Une conversation porte tous ses tours à chaque demande, dans `messages` à la place de `text` : des messages `user` et `assistant`, le dernier de rôle `user`. La passerelle n'en garde aucun ; la borne de 12 000 points de code et le contrôle du contexte portent sur la consigne et tous les tours, et rien n'est tronqué. La route `INJECTED` envoie la consigne dans un seul message `system` ; la route `EMBEDDED` n'en envoie aucun et refuse une consigne par 400. Avant chaque appel, `OllamaAdapter` lit dans `/api/show` si le runtime du modèle porte une instruction : un runtime qui contredit la stratégie de la route, ou un modèle absent, rend 503. L'instruction intégrée d'un profil `EMBEDDED` compte dans le contexte, en jetons une fois mesurée par le moteur, en octets avant : un dépassement rend 422 après la place, seul refus de ce code à la suivre. Quand seule la mesure manque, la demande reçoit 503 et lance cette mesure ([détail](../diagrams/prompt-strategy.md#séquence--première-demande-dun-profil-à-longue-instruction)). Une demande qui trouve la place active prise par la mesure attend dans sa file, et reçoit `BUSY` au bout de 10 s. Un usage non déclaré et un usage inexistant reçoivent la même réponse. Le journal porte l'alias, l'usage quand le serveur le déclare pour l'application, l'issue et les durées ; jamais la consigne, le texte ni la sortie.

## 6.10 Générer au fil de l'eau

**Déclencheur** : une application envoie une demande de génération avec l'en-tête `Accept: text/event-stream`. **Effet** : la sortie arrive par fragments, puis un seul événement final dit si elle est complète. **Reprise** : aucune répétition ; un flux sans événement final est une sortie incomplète. **État** : réalisé, [mesuré sur moteur simulé et sur Ollama](../../benchmarks/h34/rapport.md). Contrat : [OpenAPI](../../api/heimdall.yaml). Décision : [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md).

**Type** : `sequenceDiagram` · **Portée** : demande de flux refusée, servie, en erreur ou abandonnée ; composants de la vue « Générations » du [chapitre 5](05-vue-blocs.md#générations)

```mermaid
sequenceDiagram
    autonumber
    participant application as Application cliente
    participant resource as GenerationResource
    participant stream as GenerationStream
    participant useCase as GenerateUseCase
    participant admitter as Admitter
    participant adapter as OllamaAdapter
    participant ollama as Ollama

    application->>resource: POST /v1/generations, Accept text/event-stream
    alt Corps trop grand, jeton inconnu ou droit absent
        resource-->>application: 413, 401 ou 403 en JSON, aucun flux
    else Application autorisée
        resource->>stream: Ouvre un flux
        stream->>useCase: Exécute en flux
        alt Usage non déclaré, demande invalide, schéma joint ou contexte dépassé
            useCase-->>stream: Refus
            resource-->>application: 403, 400 ou 422 en JSON, aucun flux
        else Demande recevable
            useCase->>admitter: Demande une place
            alt Quota épuisé, file pleine ou attente expirée
                admitter-->>useCase: Refus
                resource-->>application: 429 en JSON, aucun flux
            else Place obtenue
                useCase->>adapter: Demande la sortie par fragments
                adapter->>ollama: GET /api/status, POST /api/show
                alt Cloud non désactivé, modèle absent ou runtime contraire à la route
                    ollama-->>adapter: État refusé
                    useCase->>admitter: Rend la place
                    resource-->>application: 503 en JSON, aucun flux
                else Moteur et modèle admis
                    adapter->>ollama: POST /api/chat, stream=true
                    alt Panne, sortie coupée ou échéance avant le premier fragment
                        ollama--xadapter: Échec
                        useCase->>admitter: Rend la place
                        resource-->>application: 502, 503 ou 504 en JSON, aucun flux
                    else Premier fragment reçu
                        ollama-->>adapter: Ligne de sortie
                        adapter->>stream: Pousse le fragment
                        stream-->>application: 200, événement fragment
                        loop Fragments suivants
                            ollama-->>adapter: Ligne de sortie
                            adapter->>stream: Pousse le fragment
                            stream-->>application: Événement fragment
                        end
                        alt Arrêt normal
                            ollama-->>adapter: Fin, motif stop
                            useCase->>admitter: Rend la place
                            stream-->>application: Événement done
                        else Sortie coupée à la borne, panne ou échéance
                            ollama--xadapter: Fin à la longueur ou échec
                            useCase->>admitter: Rend la place
                            stream-->>application: Événement error, code stable
                        else Départ du client
                            application--xstream: Ferme la connexion
                            stream->>useCase: Interrompt
                            adapter--xollama: Ferme l'appel
                            useCase->>admitter: Rend la place
                        end
                    end
                end
            end
        end
    end
```

Le statut 200 part avec le premier fragment : jusque-là, chaque refus et chaque panne gardent la réponse JSON du scénario 6.9, avec son statut et son code. Une fois le flux ouvert, le statut ne peut pas changer : l'issue est l'événement final, `done` avec `requestId`, ou `error` avec `requestId` et `code`. Une sortie coupée à la borne de jetons donne `BAD_RESPONSE` après ses fragments, jamais `done`. Une demande de flux qui porte `responseSchema` est refusée par 400 : un objet ne se valide qu'entier. La place d'admission est tenue jusqu'à la fin du flux, dans l'échéance de l'usage, 30 s à défaut ([ARCH-008](../adr/ARCH-008-isolation-des-applications.md)) ; le départ du client interrompt la génération, ferme l'appel au moteur et rend la place, avec une ligne `CANCELLED` au journal. Le journal d'un flux porte l'alias, l'usage, l'issue, les durées et le nombre de fragments ; jamais un message ni un fragment. Le départ du client se lit à la fin de sa demande, comme pour une réponse entière : l'annulation du flux d'événements n'en est pas le signal. Une génération qui échoue hors des codes du contrat après le premier fragment clôt le flux par `error` et `UNAVAILABLE`. La longueur d'une sortie, bornée par usage et à 4 000 points de code à défaut, se compte sans ses blancs de bord, en flux comme en réponse entière. Un corps de plus de 64 Kio, un jeton inconnu et un droit absent sont refusés avant `GenerationStream`, par la réception commune.

## 6.11 Appel direct d'une application au moteur

**Type** : `sequenceDiagram` (UML) · **Portée** : profil Docker Compose · **Exigences** : MOT-08-S1, MOT-08-S2 · [ARCH-016](../adr/ARCH-016-moteur-hors-de-portee-des-applications.md)

```mermaid
sequenceDiagram
    autonumber
    participant app as Application en conteneur
    participant relais as Relais
    participant passerelle as Passerelle
    participant ollama as Ollama

    app-xollama: Appel direct, sans réponse
    app->>relais: Demande avec jeton
    relais->>passerelle: Mêmes octets
    alt Demande admise
        passerelle->>ollama: Inférence
        ollama-->>passerelle: Résultat
        passerelle-->>app: 200, par le relais
    else Droit absent, file pleine ou quota épuisé
        passerelle-->>app: 403 ou 429, aucune inférence
    else Moteur arrêté
        passerelle--xollama: Connexion refusée
        passerelle-->>app: 503 UNAVAILABLE
    end
```

Le relais ne lit ni ne choisit rien. Un client qui ferme sa connexion la ferme jusqu'à la passerelle, qui annule comme au scénario 6.5 ([essai](../../benchmarks/h53/rapport.md#condition-darch-016)).

### Traçabilité

| Élément | Preuve |
| --- | --- |
| Ordre des contrôles | `SummaryResource.java`, `SummarizeUseCase.java`, `OllamaAdapter.java` |
| Vecteurs : ordre des contrôles | `VectorResource.java`, `EmbedUseCase.java`, `OllamaEmbeddings.java`, `VectorBatch.java` (dans `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`) |
| Vecteurs : refus, signature, dépassement du contexte | [`VectorContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorContractTest.java), [`EmbedUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbedUseCaseTest.java), [`VectorBatchTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorBatchTest.java), [`VectorSignatureTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorSignatureTest.java), moteur simulé. Dépassement réel du contexte et durée d'un lot maximal : [essai sur Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) |
| Générations : ordre des contrôles | `GenerationResource.java`, `GenerateUseCase.java`, `GenerationRoutes.java`, `GenerationRoute.java`, `OllamaAdapter.java` (dans `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`) |
| Générations : refus, route, instruction unique, pannes | [`GenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationContractTest.java), [`GenerateUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateUseCaseTest.java), [`GenerationRouteTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationRouteTest.java), moteur simulé ; [rapport H-32](../../benchmarks/h32/rapport.md) sur moteur simulé et sur Ollama |
| Générations : échéance et longueur par usage | `GenerationRoute.java`, `Deadline.java`, [`UsageBoundsContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/UsageBoundsContractTest.java), moteur simulé ; [rapport H-39](../../benchmarks/h39/rapport.md) |
| Générations : conversation | `GenerationRequest.java`, `GenerationRoute.java`, [`ConversationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ConversationTest.java), [`InteractiveGenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InteractiveGenerationContractTest.java) |
| Générations : flux, issue finale, place tenue, départ du client | `GenerationStream.java`, `EngineLines.java`, `OutputCheck.java`, `Cancellation.java`, [`GenerationStreamTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationStreamTest.java), [`GenerateStreamUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateStreamUseCaseTest.java), [`InteractiveGenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InteractiveGenerationContractTest.java), [`StreamDepartureTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/StreamDepartureTest.java), moteur simulé ; [rapport H-34](../../benchmarks/h34/rapport.md) sur moteur simulé et sur Ollama |
| Lecture bornée | `BodyDeadline.java`, `OversizedBody.java`, [`BodyLimitTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/BodyLimitTest.java), [`SlowClientTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SlowClientTest.java), [rapport H-25](../../benchmarks/h25/rapport.md) |
| Isolation des applications | [`ClientIsolationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java), [`ClientIsolationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationTest.java), [`AdmissionGateTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AdmissionGateTest.java), [rapport H-11](../../benchmarks/h11/rapport.md) |
| Refus et pannes | `SummaryContractTest`, `EnginePolicyTest`, [contrôles M0](../../benchmarks/m0/controls.json), [mesures M1](../../benchmarks/m1/mesures-passerelle.md) |
| Chargement d'une demande | `ModelLoads.java`, `Admission.java`, [`ModelLoadsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelLoadsTest.java), [`ModelLoadingContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelLoadingContractTest.java), moteur simulé ; [rapport H-44](../../benchmarks/h44/rapport.md) sur Ollama |
| Chargement, disponibilité et arrêt | `ModelKeeper.java`, [`ModelKeeperTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelKeeperTest.java), [mesures M1](../../benchmarks/m1/mesures-passerelle.md#disponibilité) |
| Collecte poursuivie par ARGOS | [Recette avec ARGOS](../../benchmarks/m1/recette-argos.md) : passerelle arrêtée, une ARGOS d'essai collecte, crée les impacts et l'alerte, sans appeler un autre moteur ; l'installation du porteur n'est pas essayée |

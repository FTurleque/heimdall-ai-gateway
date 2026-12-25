# Design

**Profil** : complet

## Context

[Existant vérifié] Une opération se compose d'un cas d'usage dans `application` et d'une ressource dans `rest` (ARCH-007, accepté). `SummaryResource` et `VectorResource` partagent `RequestIntake` ; `SummarizeUseCase` et `EmbedUseCase` partagent `Admitter` et `ClientPolicy` (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`).

[Existant vérifié] `InferencePort.summarize` porte l'instruction du serveur et le gabarit du résumé ; `OllamaAdapter` appelle `POST /api/chat` et ne tient une réponse pour complète que si le moteur annonce un arrêt normal. `ModelProfile` et `PromptStrategy` portent la stratégie `EMBEDDED` ou `INJECTED` (ARCH-005, accepté).

[Existant vérifié] ARGOS règle un modèle et une borne de sortie par tâche ; JARVIS route chaque demande vers un profil par défaut ou un profil de raisonnement (`docs/etude/integration.md`).

[Existant vérifié] Les usages à servir sont relevés dans `docs/etude/integration.md` : quatre tâches d'ARGOS avec schéma de sortie, et la génération « Approfondir » de JARVIS en texte libre.

## Goals / Non-Goals

**Goals:** une troisième opération étroite, qui laisse la consigne à l'application et le modèle au serveur.

**Non-Goals:** reproduire `POST /api/chat` ou `POST /api/generate` ; servir un flux continu ; juger le contenu d'une consigne.

## Composants et contrats

| Bloc | Emplacement | Responsabilité |
| --- | --- | --- |
| `GenerationResource` | `rest` | Reçoit `POST /v1/generations` par `RequestIntake`, traduit refus et issue |
| `GenerateUseCase` | `application` | Autorise, contrôle la consigne face à la route, admet, appelle le port |
| `GenerationRoute` | `domain` | Modèle, stratégie de prompt, contexte et borne de sortie d'un usage d'une application |
| `GenerationPort` | `domain` | Demande une sortie au moteur pour une route |
| `OllamaAdapter` | `ollama` | Réalise `GenerationPort` par `POST /api/chat`, sans flux |

Contrat : `docs/api/heimdall.yaml` gagne `GenerationInput` (`usage`, `instruction`, `text`, `responseSchema`), `GenerationResult` (`requestId`, puis `text` ou `output`) et reprend `ResponseSchema`, `Failure` et `ErrorCode` sans code nouveau.

Configuration, dans le fichier des clients : `heimdall.clients.<alias>.operations` accepte `generation`. Chaque usage a sa route : `heimdall.clients.<alias>.generation.<usage>.model`, `.profile-manifest`, `.context-tokens` et `.output-tokens`. Un modèle de base donne une route `INJECTED` ; un manifeste de Watchtower donne la stratégie qu'il déclare. Le nom d'un usage est un identifiant court, en minuscules, chiffres et tirets ; sa forme exacte se fixe dans le contrat (tâche 2.1).

Exemple, valeurs fictives :

```properties
heimdall.clients.argos.generation.fiche-reglementaire.model=<modèle de base>
heimdall.clients.argos.generation.fiche-reglementaire.output-tokens=400
heimdall.clients.jarvis.generation.approfondir.profile-manifest=<chemin du manifeste>
heimdall.clients.jarvis.generation.raisonnement.model=<autre modèle>
```

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs l'opération ajoute-t-elle ? | Réception HTTP ; Génération ; Identité et admission ; Moteur et disponibilité | GNR-01, GNR-04, GNR-08 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Comment une génération est-elle servie, refusée ou interrompue ? | Réception HTTP ; Génération ; Moteur et disponibilité | GNR-01, GNR-04 à GNR-09 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Quels types portent la route et la règle d'instruction ? | Génération ; Profils et instruction | GNR-02, GNR-03, GNR-05 | `docs/architecture/diagrams/local-generation.md` |
| États | UML | Non applicable : la place d'admission garde le cycle de vie décrit en arc42 §6.2 ; aucun objet nouveau n'a d'état | — | — | — |
| Activité | flowchart, adaptation UML | Quelle demande atteint le moteur ? | Génération ; Profils et instruction | GNR-01, GNR-04, GNR-05, GNR-06 | `docs/architecture/diagrams/local-generation.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun paquet ne s'ajoute et aucune dépendance entre paquets ne change ; `ArchitectureTest` garde la direction d'ARCH-007 | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Qui peut demander une génération ? | Génération | GNR-04 | `docs/architecture/diagrams/local-generation.md` |
| Déploiement | C4 | Non applicable : aucun processus, port ni secret ne s'ajoute ; le déploiement du moteur unique est décrit par `moteur-unique` | — | — | — |
| Contexte | C4 | Non applicable : ARGOS et JARVIS figurent dans la vue d'arc42 §3 ; leur relation y est mise à jour par `moteur-unique` | — | — | — |
| Stockage | entité-relation | Non applicable : la passerelle ne stocke rien ; la consigne ne survit pas à la demande | — | — | — |

### Quels blocs l'opération ajoute-t-elle ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : GNR-01, GNR-04, GNR-08

```mermaid
C4Component
    title Passerelle — opération de génération

    System_Ext(application, "Application cliente", "ARGOS ou JARVIS")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Container_Boundary(passerelle, "Passerelle") {
        Component(resource, "GenerationResource", "Jakarta REST", "Cible : reçoit POST /v1/generations")
        Component(intake, "RequestIntake", "Java", "Existant : borne et lit le corps")
        Component(useCase, "GenerateUseCase", "Java", "Cible : autorise, contrôle la consigne, admet")
        Component(policy, "ClientPolicy", "Java", "Existant : déduit l'application et ses droits")
        Component(admitter, "Admitter", "Java", "Existant : file et quota par application")
        Component(port, "«interface» GenerationPort", "Java", "Cible : demande une sortie pour une route")
        Component(adapter, "«adapter» OllamaAdapter", "Java", "Existant : appelle le moteur, étendu")
    }

    Rel(application, resource, "Demande une génération", "HTTP/JSON, jeton porteur")
    Rel(resource, intake, "Fait lire le corps")
    Rel(resource, useCase, "Exécute")
    Rel(useCase, policy, "Vérifie le droit generation")
    Rel(useCase, admitter, "Prend et rend une place")
    Rel(useCase, port, "Demande la sortie")
    Rel(adapter, port, "Implémente")
    Rel(adapter, ollama, "POST /api/chat", "HTTP/JSON, boucle locale")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

La génération réutilise la réception, l'identité et l'admission : seuls la ressource, le cas d'usage et le port sont nouveaux.

### Comment une génération est-elle servie, refusée ou interrompue ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : GNR-01, GNR-04 à GNR-09

```mermaid
sequenceDiagram
    autonumber
    participant client as Application cliente
    participant resource as GenerationResource
    participant useCase as GenerateUseCase
    participant admitter as Admitter
    participant ollama as Ollama

    client->>resource: POST /v1/generations
    resource->>useCase: Autorise le jeton
    alt Jeton inconnu ou droit absent
        useCase-->>resource: Refus
        resource-->>client: 401 ou 403, aucune inférence
    else Application autorisée
        resource->>useCase: Exécute usage, consigne, texte, schéma
        alt Usage non déclaré pour l'application
            useCase-->>resource: FORBIDDEN
            resource-->>client: 403, aucune inférence
        else Consigne contraire à la stratégie, borne ou contexte dépassés
            useCase-->>resource: INVALID_INPUT ou CONTEXT_LIMIT
            resource-->>client: 400 ou 422, aucune inférence
        else Demande recevable
            useCase->>admitter: Prend une place
            alt Quota épuisé ou attente expirée
                admitter-->>useCase: Refus
                resource-->>client: 429 QUOTA_EXHAUSTED ou BUSY
            else Place obtenue
                useCase->>ollama: POST /api/chat, modèle de l'usage
                alt Sortie complète
                    ollama-->>useCase: Arrêt normal
                    useCase->>admitter: Rend la place
                    resource-->>client: 200, text ou output
                else Sortie coupée ou non conforme
                    ollama-->>useCase: Arrêt à la longueur
                    useCase->>admitter: Rend la place
                    resource-->>client: 502 BAD_RESPONSE
                else Panne ou échéance
                    ollama--xuseCase: Échec
                    useCase->>admitter: Rend la place
                    resource-->>client: 503 ou 504, sans répétition
                end
            end
        end
    end
```

Tout refus antérieur à la place ne consomme ni quota ni inférence. Toute place prise est rendue, quelle que soit l'issue.

### Quels types portent la route et la règle d'instruction ?

**Type** : `classDiagram` (UML) · **Portée** : existant et cible, noms ajoutés proposés · **Exigences** : GNR-02, GNR-03, GNR-05

```mermaid
classDiagram
    class GenerateUseCase {
        +authorize(token) Client
        +execute(client, request, receivedAtNanos) Generation
    }
    class GenerationRequest {
        <<record>>
        usage
        instruction
        text
        schema
    }
    class GenerationRoute {
        <<record>>
        model
        strategy
        contextTokens
        outputTokens
        +accept(request) void
    }
    class GenerationPort {
        <<interface>>
        +generate(route, request, remaining) Answer
    }
    class OllamaAdapter {
        <<adapter>>
    }
    class PromptStrategy {
        <<enumeration>>
        EMBEDDED
        INJECTED
    }
    class OutputSchema
    class Answer
    GenerateUseCase --> GenerationRoute : lit la route de l'usage
    GenerateUseCase --> GenerationPort : demande
    GenerationRoute --> PromptStrategy : applique
    GenerationRoute ..> GenerationRequest : contrôle
    GenerationRequest --> OutputSchema : porte, facultatif
    GenerationPort <|.. OllamaAdapter : implémente
    GenerationPort ..> Answer : renvoie
```

`GenerationRoute.accept` porte dans le domaine la règle d'ARCH-005 et les bornes : la ressource n'en décide aucune. `OutputSchema`, `Answer` et `PromptStrategy` sont les types existants.

### Quelle demande atteint le moteur ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : GNR-01, GNR-04, GNR-05, GNR-06

```mermaid
flowchart TD
    debut(["Demande autorisée"]) --> route{"Usage déclaré pour l'application ?"}
    route -->|Non| interdit["403 FORBIDDEN"]
    route -->|Oui| borne{"Consigne et texte dans 12 000 points de code ?"}
    borne -->|Non| invalide["400 INVALID_INPUT"]
    borne -->|Oui| strategie{"Stratégie de la route ?"}
    strategie -->|INJECTED| injectee{"Consigne présente ?"}
    strategie -->|EMBEDDED| integree{"Consigne absente ?"}
    injectee -->|Non| invalide
    integree -->|Non| invalide
    injectee -->|Oui| contexte{"Tient dans le contexte ?"}
    integree -->|Oui| contexte
    contexte -->|Non| limite["422 CONTEXT_LIMIT"]
    contexte -->|Oui| admission(["Admission, puis moteur"])
```

Les quatre refus précèdent l'admission : aucun ne prend de place ni de quota.

### Qui peut demander une génération ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : cible · **Exigences** : GNR-04

```mermaid
flowchart LR
    argos["ARGOS"]
    jarvis["JARVIS"]
    minos["MINOS"]
    subgraph heimdall["HEIMDALL"]
        generer(["Demander une génération"])
        resumer(["Demander un résumé"])
        vecteurs(["Demander des vecteurs"])
        droit(["Vérifier le droit de l'opération"])
    end
    argos --- generer
    argos --- resumer
    jarvis --- generer
    jarvis --- vecteurs
    minos --- vecteurs
    generer -.->|inclut| droit
    resumer -.->|inclut| droit
    vecteurs -.->|inclut| droit
```

MINOS n'a aucun usage de génération : son client ne porte pas ce droit. Une application déclare autant d'usages qu'elle a de réglages distincts : une tâche d'ARGOS, ou le profil par défaut et le profil de raisonnement de JARVIS.

## Decisions

- **D1 — La consigne vient de l'application** (ARCH-009, accepté). Écarté : des tâches nommées dont HEIMDALL porterait la consigne, seconde source de vérité pour une règle métier.
- **D8 — Un usage nommé, déclaré par le serveur, plutôt qu'un modèle par application.** L'application dit ce qu'elle fait ; le serveur en déduit le modèle et ses réglages. Un usage non déclaré pour elle reçoit 403, comme une opération sans droit, avec la même réponse qu'un usage inexistant (ARCH-008, accepté : un refus ne révèle rien d'une autre application). Écarté : un champ `model`, que le contrat refuse (ARCH-002, accepté) ; une seule route par application, qui retire à ARGOS son réglage par tâche et à JARVIS son second profil. La règle Archgate `contract-exposes-no-routing-choice` interdit `model`, `url`, `host`, `endpoint`, `provider`, `client`, `clientId` et `options` ; `usage` n'en est pas, et le schéma `GenerationInput` entre dans sa liste de schémas contrôlés.
- **D2 — Un port `GenerationPort` distinct d'`InferencePort`.** `InferencePort.summarize` porte l'instruction et le gabarit du serveur ; la génération porte une route par application. Le port a un adaptateur réel et une doublure de test, ce qu'exige ARCH-007 (accepté). Ports examinés : `InferencePort`, `EmbeddingPort`. Écarté : un paramètre de plus sur `summarize`, qui nommerait d'après le résumé un type que deux opérations utilisent.
- **D3 — Une borne commune à la consigne et au texte** : les 12 000 points de code et les 65 536 octets du résumé. Aucun seuil nouveau n'entre dans le contrat. Écarté : une borne propre à la consigne, sans source.
- **D4 — `text` ou `output`, jamais les deux.** Sans schéma, la sortie est un texte ; avec schéma, un objet. Le sous-ensemble de schéma est celui du résumé, que les quatre tâches d'ARGOS respectent : objets, tableaux d'entiers, chaînes et format `date`.
- **D5 — Une sortie coupée est un refus** (GNR-07). ARGOS rejette déjà une sortie arrêtée à la borne ; la passerelle ne rend ni compteur de jetons ni motif d'arrêt.
- **D6 — Aucun code d'erreur nouveau.** Les codes en vigueur couvrent chaque refus.
- **D7 — `POST /api/chat` pour les deux stratégies.** Mécanisme cherché dans le code existant : `OllamaAdapter` l'emploie déjà, avec le contrôle du cloud et de l'arrêt. Écarté : `POST /api/generate`, second chemin à durcir.

## Sécurité et confidentialité

La consigne est une entrée non fiable de plus. Elle reste bornée, ne choisit ni modèle ni route, et n'entre dans aucun journal (GNR-10). Deux tâches d'ARGOS envoient des noms internes de projets et de domaines : ils restent sur le poste, le moteur étant en boucle locale (SEC-001, accepté). Les tests emploient des consignes synthétiques.

La passerelle ne protège pas une application contre sa propre consigne : la séparation entre consigne et donnée, prouvée pour le résumé, reste ici à la charge de l'application.

## Concurrence et admission

La génération prend la place unique du moteur, dans la file et le quota de son application (ARCH-008, accepté). Une génération interactive de JARVIS attend au plus 10 s derrière le traitement en cours, puis reçoit `BUSY`.

Deux usages peuvent désigner deux modèles : le moteur charge alors un modèle à la demande. Plus une application déclare d'usages à modèles distincts, plus ces chargements sont fréquents ; l'exploitant peut faire pointer plusieurs usages vers le même modèle. [Question] Cette durée entre-t-elle dans l'échéance de 30 s ? Elle se mesure dans `moteur-unique` (H-33).

## Observabilité

Une ligne par demande : application, opération `generation`, usage, issue, attente et durée du moteur. Ni consigne, ni texte, ni sortie, ni nom de modèle choisi par le client, puisqu'il n'en choisit pas.

## Vérification

| Exigence | Preuve |
| --- | --- |
| GNR-01 à GNR-06, GNR-08, GNR-10 | Tests de contrat sur moteur simulé, sur le modèle de `SummaryContractTest` et de `ClientIsolationContractTest` |
| GNR-05 | Test qui lit le corps envoyé au moteur simulé, sur le modèle des tests de `prompt-strategy` |
| GNR-07, GNR-09 | Moteur simulé qui coupe, échoue ou tarde ; un moteur réel ne provoque pas ces issues à la demande |
| GNR-01, GNR-02 sur moteur réel | Essai du banc sur Ollama, corpus synthétique ; qualité des sorties : indéterminée tant que l'essai n'est pas exécuté |

## Migration Plan

L'opération est inerte tant qu'aucun client ne porte le droit `generation` et un usage déclaré : sans eux, elle répond 403. Activation : déclarer le droit et les usages dans le fichier des clients, puis recréer la passerelle. Retour au fournisseur direct : retirer le droit ; l'application rétablit son fournisseur par sa propre configuration (T10). La passerelle ne garde aucun état.

## Risks / Trade-offs

- [Contrat élargi d'un champ libre] → borne commune, refus des propriétés inconnues, modèle choisi par le serveur.
- [Qualité différente de celle du moteur de l'application] → le modèle de la route se règle par application ; chaque application rejoue ses sorties de référence avant de basculer.
- [Sortie coupée plus fréquente qu'en direct] → la borne de sortie se règle par route ; ARGOS emploie 400 jetons, le profil Alfred 512.
- [Chargement d'un second modèle] → mesuré par H-33 ; un usage peut reprendre le modèle des résumés.
- [Liste d'usages qui grandit] → chaque usage est une ligne de configuration du serveur, pas un champ du contrat ; un usage sans application qui l'appelle se retire sans code.

## Open Questions

- [Question] Une route `EMBEDDED` lit-elle `num_ctx` et `num_predict` dans le manifeste, comme le résumé, ou dans la configuration du client ? Sans effet sur les exigences.
- [Question] JARVIS envoie sa consigne dans son texte et le profil Alfred impose la sienne : les deux formats de citation divergent. L'arbitrage appartient à JARVIS et à Watchtower.

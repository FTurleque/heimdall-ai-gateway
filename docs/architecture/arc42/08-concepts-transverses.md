# 8. Concepts transverses

> **Version** : 1.27.0  
> **LastUpdate** : 2026-12-30  
> **But** : Documenter les mécanismes qui traversent tous les blocs.

Chemins relatifs à `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`. **Réalisé** : présent dans la passerelle. **Réalisé sur moteur simulé** : présent dans la passerelle, sans preuve sur un Ollama réel. L'opération vectorielle est [essayée sur un Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md). L'essai du 18 décembre 2026 qualifie le profil avec GPU, pas le processeur seul. **Cible** : proposé, sans code.

Vues associées : [états d'une place d'admission](../diagrams/local-summary.md#états--place-dadmission), [ordre des refus](../diagrams/request-intake.md#activité--ordre-des-refus), [états de la disponibilité](../diagrams/local-summary.md#états--disponibilité).

## 8.1 Identité et accès

- **Réalisé** : un jeton porteur par application, et un second pendant son remplacement. `domain/ClientPolicy.java` compare l'empreinte SHA-256 du jeton reçu à chacune des empreintes déclarées, en temps constant, et vérifie l'opération permise. Les deux jetons désignent la même application : mêmes droits, même file, même quota. Un jeton ne désigne jamais deux applications : répété, vide ou irrésolu, il arrête le démarrage. Un jeton de moins de 32 caractères aussi (JET-05) : la longueur n'est qu'un indice, un jeton long mais prévisible n'est pas détecté. Un jeton ne porte que des caractères ASCII visibles, de `!` à `~` (JET-06) : un en-tête HTTP les transporte tels quels, et aucun ne se cache dans la configuration. Procédure : [remplacer un jeton](../../etude/exploitation.md#remplacer-le-jeton-dune-application).
- **Réalisé** : une opération que la passerelle n'offre pas arrête le démarrage, et une application sans opération déclarée n'a aucun droit (`domain/Operations.java`, `rest/ClientSettings.java`, CFG-02).
- **Réalisé** : le droit `generation` s'accorde comme `summary` et `vectors`. Un client qui le porte déclare ses usages ; `domain/GenerationRoutes.java` refuse par 403 un usage qu'il n'a pas, sans dire s'il existe pour un autre.
- **Réalisé** : le droit `metrics` ouvre la seule lecture des compteurs. Il s'accorde comme un droit d'opération et n'en donne aucun autre ; une application sans lui reçoit 403.
- **Limite** : les jetons se lisent au démarrage. Ajouter ou retirer un jeton demande un redémarrage ; ni expiration, ni révocation à chaud.
- **Décision** : [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md), [ARCH-010](../adr/ARCH-010-exploitation-de-la-passerelle-partagee.md).

## 8.2 Sécurité

- **Réalisé** : écoute sur la boucle locale, noms d'hôte acceptés limités à la boucle locale et à `host.docker.internal` hors conteneur ([détail](../../benchmarks/h24/rapport.md#hôtes-acceptés)), client HTTP sans proxy ni redirection, propriétés inconnues refusées. `ollama/EngineAddress.java` n'accepte qu'une destination en boucle locale ou un hôte nommé par l'exploitant, et aucun modèle cloud. Aucun texte ne part vers un moteur qui ne déclare pas son cloud désactivé, ou dont l'état ne se lit pas (`ollama/EngineModels.java`, LOC-03).
- **Réalisé** : ce qu'un processus fait lire avant d'être reconnu est borné. Une longueur annoncée au-delà de 262 144 octets, la plus grande borne du contrat, reçoit 413 sans lecture du jeton, et au plus 4 Mio de ce corps sont lus, sans être conservés, avant la fermeture de la connexion (`rest/OversizedBody.java`) ; un corps incomplet après 10 s ferme la connexion (`rest/BodyDeadline.java`). La borne propre à chaque opération est une constante de `rest`, comparée au contrat par `ContractBoundsTest`.
- **Réalisé** : le texte d'un résumé part entre les balises `<article>` et `</article>`, neutralisées dans le texte reçu ; un gabarit qui ne le place pas entre elles, ou qui laisse un chevron ouvert contre lui, arrête le démarrage (`domain/SummaryPrompt.java`, INJ-02, INJ-05). Règle : [activité](../diagrams/local-summary.md#activité--gabarit-refusé-au-démarrage).
- **Réalisé** : le schéma de réponse est une entrée non fiable, limitée à une liste fermée de mots-clés, 4 096 octets et 5 niveaux (`domain/OutputSchema.java`, taille en octets dans `rest/HttpSupport.java`, pour les résumés et les générations). Le texte est balisé, ses balises sont neutralisées, et le modèle n'a accès à aucun outil.
- **Cible** : une route associe client, tâche, catégorie de données, modèle et budget. Une politique absente ou illisible refuse.
- **Réalisé** : chaque appel porte une seule instruction système, dont le propriétaire est déclaré ([ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md)). Sans manifeste, le résumé appelle un modèle de base (`INJECTED`) : son instruction part dans un message `system`, et un runtime qui porte déjà une instruction rend le service non prêt. Avec un manifeste de JARVIS Watchtower (`heimdall.engine.profile-manifest`, [ARCH-006](../adr/ARCH-006-lecture-des-manifestes-de-watchtower.md)), un profil `EMBEDDED` reçoit le seul texte, sans option de génération, borné par `num_ctx` et `num_predict` du manifeste et par la longueur de l'instruction intégrée, mesurée par `/api/show` sans être conservée. Une stratégie absente ou inconnue, ou une instruction configurée pour un profil `EMBEDDED`, arrête le démarrage. Code : `domain/ModelProfile.java`, `domain/RuntimeRule.java`, `watchtower/ManifestReader.java`, `ollama/OllamaAdapter.java`.
- **Réalisé** : un profil publié ne se sert que dans le runtime qualifié ([ARCH-011](../adr/ARCH-011-identite-du-profil-servi.md)). Au démarrage, son statut doit être admis par le serveur et son manifeste déclarer un condensé. Avant chaque inférence, au chargement et à chaque sonde, le condensé que liste le moteur (`/api/tags`) est comparé à celui du manifeste, et la version du moteur à la version minimale déclarée ; un écart donne 503 sans inférence. Ces lectures prennent leur temps sur l'échéance de la demande ou de la sonde. Un modèle de base n'a rien à comparer. Les vecteurs suivent les mêmes règles quand leur politique nomme un manifeste de type `embedding` ([ARCH-013](../adr/ARCH-013-profil-de-vecteurs.md)) : la comparaison précède chaque lot et chaque sonde. Code : `domain/ModelProfile.java`, `domain/VectorProfile.java`, `domain/EngineVersion.java`, `ollama/RuntimeCheck.java`, `application/EmbedUseCase.java`. Preuve : `ProfileIdentityTest`, `GenerationContractTest`, `EmbeddedProfileContractTest`, `RuntimeDeadlineTest`, `VectorProfileContractTest`, essais réels d'un [profil de texte](../../benchmarks/h35/rapport.md) et d'une [politique vectorielle](../../benchmarks/h36/rapport.md).
- **Limite** : Ollama appelle un modèle par son nom, pas par son condensé. Un runtime remplacé entre la vérification et l'inférence qui la suit n'est vu qu'à la demande suivante. Un condensé déclaré par ses douze premiers caractères écarte un remplacement accidentel, pas un remplacement voulu.
- **Réalisé** : une génération porte la consigne de l'application, pas celle de la passerelle ([ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md)). La consigne est un contenu métier : elle ne choisit ni modèle ni réglage, n'est ni conservée ni journalisée, et reste soumise à la règle d'une seule instruction système. Sur une route `INJECTED`, elle est obligatoire et part dans l'unique message `system` ; sur une route `EMBEDDED`, le runtime porte l'instruction et une consigne reçue est refusée par 400. Consigne et texte tiennent ensemble dans 12 000 points de code et dans le contexte de la route. Le texte part tel quel dans le message `user`, sans balisage : la séparation entre consigne et données est celle des rôles. Code : `domain/GenerationRoute.java`, `ollama/OllamaAdapter.java`. Preuve : `GenerationRouteTest`, `GenerationContractTest`.
- **Réalisé** : sur `/api/chat` d'Ollama 0.40.22, un message `system` de l'appelant remplace le `SYSTEM` intégré au runtime ; il ne s'y ajoute pas ([essai sur moteur réel](../../benchmarks/h20/rapport.md)). Une instruction envoyée à un profil `EMBEDDED` effacerait donc le comportement qualifié : la passerelle n'en envoie pas, et refuse un runtime `INJECTED` qui porte une instruction.
- **Limites** : ni le débit des demandes ni les échecs d'authentification ne sont limités ([R-14](../risks/register.md#r-14)). Le modèle peut suivre une consigne parasite ([R-08](../risks/register.md#r-08)). Le cloud désactivé est la déclaration du moteur, pas une barrière réseau.
- **Décision** : [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) ; son engagement pour M3 reste proposé.

## 8.3 Données

- **Réalisé** : aucun texte, jeton ou résumé n'est conservé. Les tests et les mesures utilisent un corpus synthétique.
- **Réalisé** : chaque réponse vectorielle porte une signature versionnée, calculée par `domain/VectorSignature.java` ; la version de référence du moteur en fait partie (`domain/VectorPolicy.java`) : deux versions d'Ollama peuvent produire des espaces différents pour les mêmes poids ([mesure](../../benchmarks/m2/signature-vectorielle.md)). Preuve : `VectorSignatureTest`, `T08_twoManifestsOfTheSameDimensionGiveTwoSignatures` de `VectorContractTest`, [essai](../../benchmarks/m2/essai-reel-vecteurs.md) sur deux modèles.
- **Cible M2** : chaque index d'une application porte cette signature, comparée avant toute lecture et toute écriture ; l'index appartient à l'application cliente. Zéro écriture dans un index incompatible (T08) : `Non déterminé`, à prouver chez l'application. Décision : [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé.
- **Réalisé sur moteur simulé** : un vecteur est traité comme le texte dont il vient ; il n'entre ni dans un journal ni dans un rapport. Preuve : `logsNeitherTextNorVectorNorTokenNorSignatureFields` de `VectorContractTest`.

## 8.4 Interfaces et versionnement

- **Réalisé** : contrat [OpenAPI](../../api/heimdall.yaml), version dans le chemin `/v1`. La réponse porte `summary`, ou `output` quand la demande porte `responseSchema`.
- **Réalisé** : `POST /v1/vectors`, décrite dans le même contrat et exposée par `rest/VectorResource.java`. Ses schémas portent le préfixe `Vector` ; les codes d'erreur sont communs à toutes les opérations. Un jeton inconnu reçoit 401, un client sans l'opération `vectors` 403, puis un lot valide 503 `UNAVAILABLE` tant qu'aucune politique vectorielle n'est réglée (`heimdall.vectors.reference-version`, avec `heimdall.vectors.model` ou `heimdall.vectors.profile-manifest`) ; Compose et le déploiement ne les configurent pas.
- **Réalisé** : `POST /v1/generations`, décrite dans le même contrat et exposée par `rest/GenerationResource.java`. La demande porte `usage`, `instruction`, `text` ou `messages`, et `responseSchema`, sans autre propriété : ni modèle, ni réglage, ni fournisseur. `messages` porte une conversation entière, de rôles `user` et `assistant`, que la passerelle ne conserve pas. La réponse porte `text`, ou `output` quand la demande porte `responseSchema`. Avec l'en-tête `Accept: text/event-stream`, la réponse est un flux d'événements `fragment`, clos par un seul événement `done` ou `error` (`rest/GenerationStream.java`) ; le format du flux se choisit par cet en-tête, jamais par une propriété de la demande. Un nom d'usage suit `^[a-z0-9]+(-[a-z0-9]+)*$`, sur 64 caractères au plus. Pour un client sans le droit `generation` ou sans l'usage nommé, elle répond 403 ; Compose et le déploiement n'en configurent pas.
- **Réalisé** : `GET /v1/metrics` rend les compteurs, dans un schéma fermé. `GET /health/ready` garde ses deux statuts, qui ne portent que sur le résumé, et son corps donne l'état de chaque opération.
- **Réalisé** : l'en-tête `Heimdall-Profile` nomme, `identifiant@version`, le profil publié qui a servi une réponse 200, flux compris (PID-05). Il est absent pour un modèle de base, sur tout refus et sur toute réponse vectorielle, dont la signature porte déjà le condensé du modèle ; les corps de réponse ne changent pas.
- **Réalisé** : le contrat, la passerelle et le client de référence portent la même version ; `verify --only=versions` échoue quand l'une diffère ([règle](../../developer/versions.md#règle-de-version), [ARCH-012](../adr/ARCH-012-version-et-client-de-reference.md)).
- **Réalisé, publication réelle `Non déterminé`** : une version se publie par une étiquette du propriétaire, depuis un commit de `main` dont chaque contrôle obligatoire a réussi ; un contrôle absent ou illisible vaut refus ([règles](../../developer/controles.md#publication-dune-version), [ARCH-014](../adr/ARCH-014-publication-des-artefacts.md)). Une application désigne le binaire par son empreinte.
- **Réalisé** : la version d'un profil est celle que son manifeste écrit, avec ou sans guillemets : `1.10` reste `1.10` dans l'en-tête et le journal. Elle ne porte que lettres, chiffres et `._:/-` : `+1.0` et `1e+3` arrêtent le démarrage (`watchtower/ManifestReader.java`, PID-06).
- **Limite** : règle de dépréciation `Non déterminé`. Aucune compatibilité n'est promise tant que le contrat est en `0.x`.

## 8.5 Erreurs

- **Réalisé** : corps `{requestId, code}`, onze codes publiés, portés par `domain/GatewayFailure.java` pour toute opération, statuts traduits dans `rest/FailureResponses.java` ; codes, statuts et conditions : [contrat](../../api/heimdall.yaml). Le statut 429 porte `QUOTA_EXHAUSTED` quand l'application a épuisé son quota, `BUSY` quand sa file est pleine ou son attente dépassée. Aucun refus ne dit l'état d'une autre application. Aucun message brut du moteur.
- **Réalisé** : un refus `QUOTA_EXHAUSTED` porte `Retry-After`, les secondes qui restent dans l'heure ouverte de l'application, arrondies au supérieur (`domain/ClientQuota.java`, `rest/FailureResponses.java`). Un refus `BUSY` ne le porte pas : la durée d'une saturation n'est pas connue.
- **Réalisé** : mêmes codes pour les vecteurs ; `CONTEXT_LIMIT` ajoute `textIndex`, la position du texte trop long, cherchée en soumettant les textes un à un après l'erreur du lot (`application/EmbedUseCase.java`). Une échéance atteinte pendant cette recherche donne 504 sans `textIndex` (VEC-06). Un modèle imposé par le client donne 400 sans appel au moteur.
- **Réalisé** : un lot d'une autre dimension que celle du profil de la politique vectorielle donne 502 `BAD_RESPONSE` ; un condensé ou une version du moteur hors de ce profil donne 503 `UNAVAILABLE`, sans inférence (VEC-10, VEC-12, [essai](../../benchmarks/h36/rapport.md)).
- **Réalisé sur moteur simulé** : un résultat vectoriel incomplet donne 502 `BAD_RESPONSE` ; non provoqué à l'essai sur Ollama réel : `Non déterminé` ([essai](../../benchmarks/m2/essai-reel-vecteurs.md)).
- **Réalisé** : mêmes codes pour les générations. Une sortie coupée à la borne de jetons, vide, plus longue que la longueur de l'usage (4 000 points de code à défaut) ou non conforme au schéma donne 502 `BAD_RESPONSE`, jamais une sortie partielle ; un modèle absent du moteur, un runtime différent de celui du profil ou un moteur trop ancien pour lui donne 503 `UNAVAILABLE`. Sur Ollama, une génération structurée sur douze reçoit ce 502 ([mesure](../../benchmarks/h32/rapport.md#ollama-lancé-par-le-banc)).
- **Réalisé** : une sortie structurée qui porte un nombre trop grand pour être représenté, comme `1e400`, donne 502 `BAD_RESPONSE`, même dans une propriété que le schéma ne décrit pas (`domain/OutputSchema.java`, SCH-06).
- **Réalisé sur moteur simulé** : un état du cloud illisible, trop grand ou absent donne 503 `UNAVAILABLE` : aucune inférence n'a eu lieu. Les autres lectures du moteur (`/api/show`, `/api/tags`, `/api/version`, `/api/ps`) donnent 502 quand elles sont illisibles.
- **Réalisé** : un flux de génération garde ces codes. Avant le premier fragment, un refus ou une panne est la réponse JSON ordinaire, avec son statut. Après, le statut 200 est parti : l'événement `error` porte `requestId` et le code, `BAD_RESPONSE` pour une sortie coupée, `UNAVAILABLE` ou `TIMEOUT` pour une panne ou l'échéance, et aucun fragment. Un flux clos sans événement final est une sortie incomplète.
- **Limite** : un envoi fragmenté de plus de 262 144 octets reçoit 413 sans corps, et la coupure peut faire perdre cette réponse ([D-06](../risks/register.md#d-06)).
- **Limite** : une erreur imprévue reçoit un 500 écrit par le serveur HTTP, sans `requestId` ni code : `details` donne l'identifiant de l'erreur dans le journal, `stack` est vide. Seul le mode développement ou test de Quarkus y met l'exception et sa trace. Champs contrôlés par `UnexpectedErrorContractTest`, en mode test ; `stack` vide relevé le 29 décembre 2026 sur le paquet lancé en mode normal, sans test automatique.

## 8.6 Résilience

- **Réalisé** : connexion au moteur 2 s, attente 10 s, durée totale 30 s, qu'un usage de génération remplace par la sienne. Aucune répétition ni disjoncteur. Une issue inconnue n'est pas rejouée. 
- **Réalisé** : le chargement d'un modèle a sa propre échéance de 5 min, que ni la fin ni l'abandon de la demande n'interrompt (`application/ModelLoads.java`, présence et contexte lus dans `/api/ps`, [ARCH-015](../adr/ARCH-015-chargement-des-modeles.md)). Avant l'échauffement, un échec se retente toutes les 30 s ; après, seul le maintien d'un modèle en mémoire se prolonge.
- **Réalisé** : corps d'une demande reçu en 10 s au plus (`heimdall.admission.body-timeout`), avec une fermeture journalisée ; le délai de Quarkus entre deux octets, qui ferme sans journal, est de 15 s (`quarkus.http.read-timeout`) ; connexion sans trafic fermée après 5 min (`quarkus.http.idle-timeout`). Ce second délai court pendant l'inférence : la passerelle ne démarre pas si `heimdall.admission.max-total` ou `heimdall.generation.max-total-ceiling` l'atteint, ni si le délai du corps atteint celui de Quarkus (`rest/Lifecycle.java`, [mesure](../../benchmarks/h25/rapport.md)).
- **Limite** : aucun délai de grâce à l'arrêt (`quarkus.shutdown.timeout` n'est pas réglé). Un arrêt de la passerelle coupe la demande en cours ; un usage long y est exposé plus longtemps.
- **Réalisé** : le client de référence envoie chaque demande une fois et distingue un refus, dont l'effet est connu, d'une issue inconnue ; il empêche aussi le `HttpClient` du JDK de renvoyer seul une demande (`SingleSend`, dans `prototypes/java-client/`). Il attend l'échéance de la passerelle, plus une marge.

## 8.7 Configuration

- **Réalisé** : `application.properties`, surchargé par des variables `HEIMDALL_*`, lues au démarrage : moteur, hôtes permis, modèle, instruction, gabarit du message, contexte, maintien, attentes. Les clients et leurs jetons viennent d'une source protégée hors du dépôt, fichier ou environnement, jamais de Git. La file et le quota ont une valeur commune (`heimdall.admission.queued`, `heimdall.admission.hourly-quota`), qu'une application remplace par `heimdall.clients.<alias>.queued` et `heimdall.clients.<alias>.hourly-quota` ; une valeur sans sens arrête le démarrage.
- **Réalisé** : une application déclare ses usages de génération sous `heimdall.clients.<alias>.generation.<usage>` : `model` pour un modèle de base, ou `profile-manifest` pour un profil de JARVIS Watchtower, l'un ou l'autre ; `context-tokens` et `output-tokens` bornent un modèle de base, et valent à défaut ceux du moteur. Un manifeste porte ses propres bornes en jetons. `max-total` et `max-output-length` règlent l'échéance et la longueur de sortie de l'usage, sous les plafonds `heimdall.generation.max-total-ceiling` et `heimdall.generation.max-output-length-ceiling` : par défaut ces plafonds égalent les valeurs communes, et relever une borne demande de relever son plafond. Une demande ne peut en porter aucune (BRN-01 à BRN-04). Une route incomplète ou contradictoire arrête le démarrage (`rest/UsageSettings.java`). Référence : [exploitation](../../etude/exploitation.md#usages-de-génération).
- **Réalisé** : `heimdall.profiles.admitted-statuses` liste les statuts des profils servis. Sans elle, une route ou une politique vectorielle vers un manifeste arrête le démarrage ; `design` et `retired` n'y sont jamais admis (`domain/ProfileStatus.java`, `rest/ProfileSettings.java`). Référence : [exploitation](../../etude/exploitation.md#servir-un-profil-publié).
- **Réalisé** : une durée nulle ou négative arrête le démarrage, comme une durée au-dessus de sa borne haute (CFG-01) : `heimdall.engine.refresh-period`, `heimdall.engine.load-timeout`, `heimdall.admission.max-wait`, `heimdall.admission.max-total`, `heimdall.admission.body-timeout` et la durée totale d'un usage. Le délai du corps vaut une milliseconde au moins, l'unité de son minuteur ; les autres gardent leur précision. Aucune valeur fausse n'est remplacée par une valeur par défaut.
- **Limite** : aucun rechargement à chaud.

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, contrôles du démarrage · **Exigences** : CFG-01, CFG-02, JET-05, JET-06, PID-06

```mermaid
flowchart TD
    debut(["Démarrage"]) --> resume{"Profil des résumés<br/>lisible et admis ?"}
    resume -->|Non| refus(["Arrêt, clé nommée"])
    resume -->|Oui| droits{"Opérations offertes ?"}
    droits -->|Non| refus
    droits -->|Oui| jetons{"Jetons en ASCII visible,<br/>de 32 caractères au moins, distincts ?"}
    jetons -->|Non| refus
    jetons -->|Oui| vecteurs{"Politique vectorielle<br/>lisible et admise ?"}
    vecteurs -->|Non| refus
    vecteurs -->|Oui| usages{"Durée totale positive,<br/>usages complets et sous leurs plafonds ?"}
    usages -->|Non| refus
    usages -->|Oui| durees{"Autres durées positives, attente comprise,<br/>et sous leur borne haute ?"}
    durees -->|Non| refus
    durees -->|Oui| pret(["Passerelle démarrée"])
```

Pour chaque jeton, les caractères se contrôlent avant la longueur : allonger un jeton ne corrige pas un caractère refusé. L'ordre dit seulement quel message paraît en premier : une configuration refusée n'accepte aucune demande.

## 8.8 Observabilité

- **Réalisé** : une ligne de journal par demande, avec alias, rang du jeton (`token=current` ou `token=next`), issue et durées ; un jeton inconnu y laisse `client=unknown` sans rang ; en-tête `Server-Timing` sur la réponse 200 entière d'un résumé, d'un lot ou d'une génération, et sur aucune autre, avec les seules durées d'attente et de moteur (`PublishedAnswersContractTest`) ; une ligne quand le chargement du modèle change d'état ; une ligne `connection closed reason=…` quand une borne de lecture ferme une connexion, sans rien de ce que le client a envoyé (`rest/RequestCut.java`).
- **Réalisé** : un runtime refusé pour un profil s'écrit une fois, au changement d'état, avec le profil et la cause, sans condensé ni nom de modèle ; son rétablissement aussi (`domain/RuntimeStates.java`, appelé par `ollama/RuntimeCheck.java` et `application/EmbedUseCase.java`). La ligne d'un lot de vecteurs servi par un profil porte `profile=` et `version=`.
- **Réalisé** : chaque chargement demandé par une demande s'écrit une fois, avec l'opération, l'issue et la durée, sans nom de modèle (`application/ModelLoads.java`).
- **Réalisé** : un refus de quota ou de file se compte dans le journal, par alias et par issue.
- **Réalisé** : la ligne d'une génération porte l'usage, quand le serveur le déclare pour l'application, et `usage=-` sinon : un nom choisi par le client n'atteint pas le journal. Quand un profil publié sert l'usage, elle porte aussi `profile=` et `version=`. La ligne d'un flux ajoute la durée jusqu'au premier fragment et le nombre de fragments, et l'issue `CANCELLED` quand le client part ; ni message ni fragment n'y figurent.
- **Réalisé** : compteurs par application, opération et issue, et sommes des attentes et des temps de moteur par application et opération, lus par `GET /v1/metrics` (`application/RequestMetrics.java`, `rest/MetricsResource.java`). `rest/RequestIntake.java` écrit la ligne et le compteur ensemble : ils concordent pour un succès, un refus, un départ et la fin d'un flux. Une demande refusée par 403 compte sous son application ; un jeton inconnu compte sous `unknown`. Les durées se cumulent à la fin de la demande (`application/Admission.java`), quelle que soit l'issue ; la suite d'un chargement qui lui survit n'entre dans aucun compteur, seulement dans la ligne `model load` du journal ; une attente finie sans place n'y entre pas. Les compteurs se lisent l'un après l'autre : `admitted` peut devancer `requests` de quelques demandes. Ni texte, ni jeton, ni identifiant de demande, ni nom d'usage. Vues : [mesures](../diagrams/service-observability.md).
- **Réalisé** : état de chaque opération dans `/health/ready`, sans inférence (`application/Availability.java`). `vectors` lit la présence du modèle dans le moteur, `generation` la présence d'un usage et un moteur joignable : ni l'un ni l'autre ne dit que le modèle est en mémoire. Un seul relevé du moteur court à la fois, partagé par les sondes simultanées, sans conservation au-delà ; il dure 3 s au plus, sous les 5 s qu'attend le banc, même si le moteur cesse de répondre en route. Une opération non décrite à temps est `unavailable`.
- **Limite** : une demande refusée avant `RequestIntake` n'a ni ligne ni compteur : type de média inattendu (415), longueur annoncée au-delà de 262 144 octets (413). Un corps trop lent n'a que la ligne de fermeture de sa connexion. Une erreur imprévue (500) n'a pas de compteur.
- **Limite** : compteurs et durées vivent en mémoire et repartent de zéro au redémarrage ; `since` date leur début. Ils ne donnent que des moyennes : ni centile, ni usage, ni modèle.
- **Décision** : [ARCH-010](../adr/ARCH-010-exploitation-de-la-passerelle-partagee.md).

## 8.9 Persistance

`Non applicable` : la passerelle n'a ni base ni fichier de données. En M3, les budgets exigeront une réservation atomique avant envoi et une régularisation unique ; le stockage reste à choisir.

## 8.10 Messagerie

`Non applicable` : les échanges sont synchrones. Les files d'attente, les compteurs de quota et les mesures vivent en mémoire et disparaissent avec le processus.

## 8.11 Performance

- **Réalisé** : un lot de vecteurs compte au plus 32 textes de 12 000 points de code et 262 144 octets de corps, atteints avant 32 textes de longueur maximale. Le profil qualifié a un GPU, où un lot maximal dure au plus 6,6 s une fois le modèle chargé ; la première demande d'un moteur neuf peut dépasser l'échéance ; le processeur seul n'est pas qualifié ([décision du 18 décembre 2026](../../benchmarks/m2/essai-reel-vecteurs.md#décisions-du-propriétaire)).
- **Réalisé** : entrée limitée à 12 000 points de code et 64 Kio, contexte à 16 384 jetons, sortie à 400, réponse du moteur à 1 Mio. Au-delà de 4 000 points de code, la longueur de sortie d'un usage élargit cette dernière borne de 256 octets par point de code : un flux écrit une ligne JSON par fragment (`ollama/OllamaAdapter.java`). Les lignes sans point de code compté, comme une réflexion du modèle ou les blancs de bord, peuvent atteindre cette borne avant la longueur : l'issue est la même, `BAD_RESPONSE`. Un texte de plus de 12 000 points de code est refusé par 400, un texte dont la borne haute dépasse le contexte par 422 ; pour un profil `EMBEDDED`, 503 tant que seul le compte de son instruction manque ([règle](../diagrams/prompt-strategy.md#activité--demande-acceptée-refusée-ou-différée)) ; rien n'est tronqué en silence. Le modèle reste chargé tant que la passerelle tourne ([R-10](../risks/register.md#r-10)).
- Mesures : [mesures M1](../../benchmarks/m1/mesures-passerelle.md), [rapport M0](../../benchmarks/m0/rapport-m0.md). Aucun cache.

## 8.12 Concurrence

- **Réalisé** : `domain/AdmissionGate.java` admet une demande active pour le moteur et une file par application, de quatre demandes au plus, servie dans l'ordre d'arrivée. La place libre va à la file non vide dont l'application est servie depuis le plus longtemps : ce tour de rôle n'a pas de poids. Le total en attente est borné par la somme des files.
- **Réalisé** : `domain/ClientQuota.java` compte 600 demandes admises par heure et par application, toutes opérations confondues. L'heure s'ouvre à la première demande admise. Le quota se réserve avant l'attente et se rend si la file est pleine ; une demande admise puis abandonnée ou expirée reste comptée. Le compteur repart de zéro au redémarrage.
- **Réalisé** : `application/Admitter.java` enchaîne échéance, quota, file et attente, communs à toutes les opérations ; l'échéance d'une génération est celle de son usage. Chaque demande occupe un thread virtuel, interrompu si le client part, ou dès le début du traitement s'il est déjà parti (`rest/Cancellation.java`). `application/ModelKeeper.java` tient un thread virtuel distinct ; son échauffement prend la place active à son tour, hors des files des applications et de tout quota, et sa prolongation seulement si la place est libre. Chaque chargement demandé par une demande tient aussi son fil virtuel, et la place jusqu'à sa fin.
- **Limite** : un chargement peut tenir la place active 5 min ; les autres applications reçoivent alors `BUSY`.
- **Réalisé** : `application/RequestMetrics.java` compte sans verrou commun aux demandes ; une lecture copie les compteurs et n'arrête aucune demande.
- **Limite** : une demande simultanée peut recevoir `QUOTA_EXHAUSTED` pendant que la dernière demande du quota est réservée, puis rendue pour file pleine.
- **Limite** : les valeurs 4 et 600 sont provisoires ; la charge de MINOS et de JARVIS est `Non déterminé` ([relevé](../../benchmarks/m2/releve-partage.md)).
- **Limite** : un usage long tient la place active jusqu'à son échéance. Une autre application attend 10 s, puis reçoit `BUSY` ([mesure](../../benchmarks/h39/rapport.md#coût-pour-une-application-voisine)) ; le plafond d'échéance borne cette occupation.
- **Décision** : [ARCH-008](../adr/ARCH-008-isolation-des-applications.md).

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `Admitter`, `ClientQuota` et `AdmissionGate` · **Exigences** : ISO-01, ISO-02, ISO-03

```mermaid
flowchart TD
    debut(["Demande autorisée"]) --> quota{"Quota restant ?"}
    quota -->|Non| epuise["429 QUOTA_EXHAUSTED"]
    quota -->|Oui| reserve["Réserve une demande"]
    reserve --> file{"File de l'application pleine ?"}
    file -->|Oui| rend["Rend la demande réservée"]
    rend --> occupe["429 BUSY"]
    file -->|Non| attente["En attente dans sa file"]
    attente --> tour{"Place libre et tour<br/>de l'application ?"}
    tour -->|"Non, 10 s écoulées"| occupe
    tour -->|"Non, échéance atteinte"| delai["504 TIMEOUT"]
    tour -->|Oui| moteur(["Moteur"])
```

Le quota se vérifie avant l'attente : une demande refusée n'occupe jamais une place.

## 8.13 Tests

- **Réalisé** : tests unitaires, de contrat sur faux moteur, ArchUnit, JaCoCo, SpotBugs et PIT. Détail : [contrôles](../../developer/controles.md).
- **Réalisé** : PIT modifie toutes les classes de la passerelle, hors exclusions nommées avec leur raison, et tout le client de référence ([périmètre](../../developer/controles.md#périmètre-de-la-mutation)).
- **Limite** : PIT n'exécute que les tests sans Quarkus. Ce que seul un test de contrat éprouve n'est pas mesuré par la mutation.

## 8.14 Déploiement et retour arrière

Voir le [chapitre 7](07-vue-deploiement.md).

## 8.15 Non-sortie sous Compose

**Réalisé** : les réseaux de la passerelle et du moteur sont internes et leurs ponts n'ont pas d'adresse ; seul le relais publie le port ([ARCH-016](../adr/ARCH-016-moteur-hors-de-portee-des-applications.md)). Un essai tente la sortie depuis les réseaux de la passerelle puis du moteur et ne vaut que si un témoin est joint d'un réseau ordinaire (EGR-01, EGR-03, [rapport H-54](../../benchmarks/h54/rapport.md)). Sous Windows, la preuve n'est pas faite ([D-05](../risks/register.md#d-05)).

**Type** : `C4Deployment` · **Portée** : profil Compose, essai de sortie · **Exigences** : EGR-01

```mermaid
C4Deployment
    title Essai de sortie — profil Compose

    Deployment_Node(poste, "Poste de référence", "Windows, Docker Desktop") {
        Container(temoin, "Témoins", "Node.js", "Comptent les connexions sur le poste")
        Deployment_Node(machine, "Machine Docker", "Réseau host") {
            Container(temoinMachine, "Témoins de la machine", "Node.js", "TCP et DNS local")
        }
        Deployment_Node(ordinaire, "Réseau ordinaire", "Docker, pont par défaut") {
            Container(sondeOrdinaire, "Sonde de contrôle", "Node.js", "Doit joindre les témoins")
        }
        Deployment_Node(projet, "Projet Compose", "Réseaux clients et inference") {
            Container(sonde, "Sondes", "Node.js", "Ne doivent joindre aucun témoin")
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Sert les trois opérations")
            Container(moteur, "Moteur", "Ollama", "Sert les modèles")
        }
    }

    Rel(passerelle, moteur, "Appelle", "HTTP")
    Rel(sondeOrdinaire, temoin, "Se connecte", "TCP")
    Rel(sondeOrdinaire, temoinMachine, "Se connecte et demande un nom", "TCP, DNS")
    Rel(sonde, temoin, "Échoue à se connecter", "TCP")
    Rel(sonde, temoinMachine, "Échoue à se connecter", "TCP, DNS")
```

### Traçabilité

| Élément | Preuve |
| --- | --- |
| Limites et délais | `prototypes/quarkus-gateway/src/main/resources/application.properties`, `domain/InputText.java`, `BodyLimitTest`, `SlowClientTest`, `ContractBoundsTest`, [rapport H-25](../../benchmarks/h25/rapport.md) |
| Isolation des applications | `ClientIsolationContractTest`, `ClientIsolationTest`, `ClientQuotaTest`, `AdmissionGateTest`, `ClientSettingsTest`, `ModelKeeperTest`, sur moteur simulé ; [rapport H-11](../../benchmarks/h11/rapport.md) ; moteur réel : `Non déterminé` |
| Remplacement d'un jeton | `ClientPolicyTest`, `ClientSettingsTest`, `ClientIsolationContractTest`, `TokenRotationContractTest`, `RequestLogTest`, sur moteur simulé ; [procédure rejouée](../../benchmarks/h40/rapport.md) |
| Mesures et état par opération | `RequestMetricsTest`, `QueueCancellationTest`, `RequestIntakeTest`, `RequestLogTest`, `MetricsContractTest`, `AvailabilityTest`, `SummaryContractTest`, `ClientQuotaTest`, `benchmarks/tests/mesures.test.mjs`, sur moteur simulé ; [rapport H-37](../../benchmarks/h37/rapport.md) |
| Identité d'un profil | `ProfileIdentityTest`, `ManifestReaderTest`, `ManifestContractTest`, `ProfileStatusStartupTest`, `GenerationSettingsTest`, `GenerationContractTest`, `InteractiveGenerationContractTest`, `EmbeddedProfileContractTest`, `PromptStrategyTest`, `RuntimeDeadlineTest`, `benchmarks/tests/observation.test.mjs`, sur moteur simulé ; [rapport H-35](../../benchmarks/h35/rapport.md) sur Ollama |
| Refus d'une configuration au démarrage | `LifecycleTest`, `ClientSettingsTest`, `GenerationSettingsTest`, `ClientPolicyTest`, `ShortTokenStartupTest`, `ZeroDelayStartupTest`, `ManifestReaderTest` |
| Non-sortie sous Compose | `benchmarks/tests/sortie.test.mjs`, `benchmarks/tests/essai-sortie.test.mjs` ; [rapport H-54](../../benchmarks/h54/rapport.md) sur le profil livré |
| Destination et schéma | `EnginePolicyTest`, `OutputSchemaTest`, `SummaryContractTest` |
| État du cloud illisible, nombre non fini | `SummaryContractTest`, `VectorContractTest`, `GenerationContractTest`, `OllamaAdapterTest`, `OutputSchemaTest`, sur moteur simulé ; moteur réel : `Non déterminé` |
| Vecteurs | `VectorContractTest`, `EmbedUseCaseTest`, `VectorBatchTest`, `VectorSignatureTest`, `EmbeddingEnginePolicyTest`, `benchmarks/tests/simulator.test.mjs`, sur moteur simulé ; [essai sur Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md) |
| Politique vectorielle tirée d'un profil | `VectorProfileContractTest`, `VectorProfileStartupTest`, `VectorSettingsTest`, `ManifestReaderTest`, `EmbedUseCaseTest`, `VectorBatchTest`, `AvailabilityTest`, `benchmarks/tests/vecteurs.test.mjs`, sur moteur simulé ; [rapport H-36](../../benchmarks/h36/rapport.md) sur Ollama |
| Bornes par usage | `UsageBoundsContractTest`, `UsageBoundsStartupTest`, `CeilingStartupTest`, `EngineBytesTest`, `benchmarks/tests/bornes.test.mjs`, sur moteur simulé ; [rapport H-39](../../benchmarks/h39/rapport.md) |
| Générations | `GenerationContractTest`, `GenerateUseCaseTest`, `GenerationRouteTest`, `GenerationSettingsTest`, `ContractBoundsTest`, `ConversationTest`, `GenerateStreamUseCaseTest`, `InteractiveGenerationContractTest`, `StreamDepartureTest`, `benchmarks/tests/generation.test.mjs`, `benchmarks/tests/flux.test.mjs`, sur moteur simulé ; [rapport H-32](../../benchmarks/h32/rapport.md) et [rapport H-34](../../benchmarks/h34/rapport.md) sur moteur simulé et sur Ollama ; qualité des sorties : `Non déterminé` |
| Client de référence et version | `ContractExamplesTest`, `SingleRequestTest`, `StreamTest`, `VectorSpaceTest`, `RequestTest` de `prototypes/java-client/`, `scripts/foundation/tests/negative.test.mjs` ; [essai contre la passerelle](../../benchmarks/essai-application.md), moteur simulé |
| Publication d'une version | `scripts/publication/tests/rules.test.mjs`, `scripts/publication/tests/workflow.test.mjs`, réponses synthétiques de l'API ; [répétition locale](../../benchmarks/h42/rapport.md) ; publication réelle : `Non déterminé` |
| Absence de contenu journalisé | `SummaryContractTest`, `GenerationContractTest`, [mesures M1](../../benchmarks/m1/mesures-passerelle.md), [contrôles M0](../../benchmarks/m0/controls.json) |

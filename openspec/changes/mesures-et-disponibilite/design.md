# Design

**Profil** : complet

## Context

[Existant vérifié] `RequestIntake` journalise l'issue de chaque demande, refus compris, et chaque ressource journalise un succès avec ses durées d'attente et de moteur (`RequestIntake.java`, `SummaryResource.java`, `VectorResource.java`, `GenerationResource.java`). Le point où compter existe donc déjà, une fois par demande.

[Existant vérifié] `ClientQuota` garde, par application, l'instant d'ouverture de l'heure en cours et rend `QUOTA_EXHAUSTED` sans dire ce qu'il reste (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/domain/ClientQuota.java`). `GatewayFailure` porte un code et, pour un lot, la position d'un texte.

[Existant vérifié] `HealthResource.ready` rend un statut sans corps, d'après `ModelKeeper.ready`. `EmbedUseCase` sait si une politique vectorielle existe.

[Existant vérifié] Le `pom.xml` ne déclare aucune bibliothèque de mesures : `quarkus-rest-jackson` et `jackson-dataformat-yaml` sont ses seules dépendances d'exécution.

Exigences : `openspec/changes/mesures-et-disponibilite/specs/service-observability/spec.md`.

## Goals / Non-Goals

**Goals:**

- donner le relevé de charge qu'attendent R-07 et ARCH-008 (accepté), sans lire les journaux à la main ;
- dire à une application quand réessayer après un refus de quota ;
- dire quelle opération est servie.

**Non-Goals:**

- conserver les mesures après un redémarrage ;
- mesurer le moteur ou la mémoire graphique ;
- précharger le modèle des vecteurs ou celui d'un usage (R-15, R-16) ;
- empêcher l'éviction d'un modèle (R-17) : l'état par opération la rend visible, il ne la corrige pas.

## Composants et contrats

| Bloc | Paquet | Responsabilité | Change |
| --- | --- | --- | --- |
| `RequestMetrics` | `application` | Compteurs par application, opération et issue ; durées cumulées par application et opération | Nouveau |
| `Admission` | `application` | Place tenue par une demande admise : mesure son attente et son temps de moteur, et les cumule quand elle se ferme, quelle que soit l'issue. Une attente finie sans place n'en crée pas | Nouveau |
| `RequestIntake` | `rest` | Écrit la ligne de journal et le compteur d'une demande dans la même méthode, pour les refus, les succès et les fins de flux | Modifié |
| `MetricsResource` | `rest` | Route des mesures, droit `metrics` | Nouveau |
| `ClientQuota`, `GatewayFailure` | `domain` | Le refus de quota porte les secondes qui restent | Étendu |
| `FailureResponses` | `rest` | Écrit `Retry-After` pour `QUOTA_EXHAUSTED` | Modifié |
| `Availability` | `application` | État de chaque opération, sans inférence | Nouveau |
| `HealthResource` | `rest` | Ajoute le corps d'état par opération | Modifié |
| `InferencePort` | `domain` | Dit si le moteur est joignable, cloud désactivé | Étendu |
| `Operations` | `domain` | Gagne `metrics` | Étendu |

Contrat proposé, à écrire dans `docs/api/heimdall.yaml` : `GET /v1/metrics`, réponse JSON fermée ; en-tête `Retry-After` sur 429 ; corps de `/health/ready`, objet dont chaque clé est une opération.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Où les mesures sont-elles prises et lues ? | Réception HTTP ; Identité et admission ; Moteur et disponibilité | OBS-01 à OBS-05 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Quand une demande est-elle comptée, et que dit un refus de quota ? | Réception HTTP ; Identité et admission | OBS-01, OBS-02, OBS-05 | `docs/architecture/diagrams/service-observability.md` |
| Classes | UML | Quels types portent les compteurs et le délai ? | Identité et admission | OBS-01, OBS-02, OBS-05 | `docs/architecture/diagrams/service-observability.md` |
| États | UML | Non applicable : un compteur n'a pas de cycle de vie, et celui d'une place d'admission ne change pas | — | — | — |
| Activité | flowchart, adaptation UML | Sous quelle issue une demande est-elle comptée ? | Réception HTTP | OBS-01, OBS-02 | `docs/architecture/diagrams/service-observability.md` |
| Paquets | flowchart, adaptation UML | Non applicable : `RequestMetrics` vit dans `application` et ne dépend que du JDK et de `domain` ; aucune dépendance ne s'ajoute (ARCH-007) | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Qui lit quoi ? | Identité et admission | OBS-03, OBS-04, OBS-05 | `docs/architecture/diagrams/service-observability.md` |
| Déploiement | C4 | Non applicable : la route des mesures passe par le port existant, publié sur la boucle locale ; aucun processus ni port ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute ; l'exploitant figure déjà dans arc42 §3 | — | — | — |
| Stockage | entité-relation | Non applicable : les compteurs vivent en mémoire et repartent de zéro au redémarrage | — | — | — |

### Où les mesures sont-elles prises et lues ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : OBS-01 à OBS-05

```mermaid
C4Component
    title Mesures et disponibilité — blocs touchés

    Person_Ext(exploitant, "Exploitant", "Lit les mesures avec un jeton doté du droit metrics")
    System_Ext(app, "Application", "ARGOS, MINOS ou JARVIS")

    Container_Boundary(passerelle, "Passerelle") {
        Component(intake, "RequestIntake", "Java, paquet rest", "Modifié : signale chaque issue")
        Component(metrics, "RequestMetrics", "Java, paquet application", "Cible : compteurs et durées en mémoire")
        Component(metricsResource, "MetricsResource", "Jakarta REST", "Cible : route GET /v1/metrics")
        Component(quota, "ClientQuota", "Java, paquet domain", "Étendu : secondes restantes d'un refus")
        Component(failures, "FailureResponses", "Java, paquet rest", "Modifié : en-tête Retry-After")
        Component(admission, "Admission", "Java, paquet application", "Cible : attente et temps de moteur d'une demande admise")
        Component(availability, "Availability", "Java, paquet application", "Cible : état de chaque opération")
        Component(health, "HealthResource", "Jakarta REST", "Modifié : état par opération")
    }

    Rel(app, intake, "Demande", "HTTP/JSON")
    Rel(intake, metrics, "Signale application, opération, issue")
    Rel(admission, metrics, "Cumule attente et moteur")
    Rel(exploitant, metricsResource, "Lit", "HTTP/JSON, jeton porteur")
    Rel(metricsResource, metrics, "Copie les compteurs")
    Rel(quota, failures, "Refus avec délai")
    Rel(app, health, "Lit l'état des opérations", "HTTP")
    Rel(health, availability, "Demande l'état")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Le comptage se fait à l'endroit où l'issue est journalisée : aucune opération n'a de second point de sortie à tenir. Une demande que le serveur refuse avant `RequestIntake` (415 pour le type de média, 413 pour la longueur annoncée, corps trop lent) n'a ni ligne de journal ni compteur, et une erreur imprévue (500) non plus : OBS-01 porte sur les demandes que la réception traite.

### Quand une demande est-elle comptée, et que dit un refus de quota ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : OBS-01, OBS-02, OBS-05

```mermaid
sequenceDiagram
    autonumber
    participant app as Application
    participant intake as RequestIntake
    participant useCase as Cas d'usage
    participant quota as ClientQuota
    participant metrics as RequestMetrics
    participant ollama as Ollama

    app->>intake: Demande
    intake->>useCase: Autorise, valide
    useCase->>quota: Réserve une demande de l'heure
    alt Quota épuisé
        quota-->>useCase: QUOTA_EXHAUSTED et secondes restantes
        intake->>metrics: Compte QUOTA_EXHAUSTED
        intake-->>app: 429 et Retry-After
    else File pleine ou attente dépassée
        useCase-->>intake: BUSY
        intake->>metrics: Compte BUSY
        intake-->>app: 429, sans Retry-After
    else Demande admise
        useCase->>ollama: Inférence
        alt Réponse complète
            ollama-->>useCase: Résultat
            useCase->>metrics: Cumule attente et moteur
            intake->>metrics: Compte OK
            intake-->>app: 200
        else Panne ou échéance
            ollama--xuseCase: Échec
            useCase->>metrics: Cumule attente et moteur
            intake->>metrics: Compte le code
            intake-->>app: 502, 503 ou 504, sans répétition
        end
    end
```

Une demande n'est comptée qu'une fois, sur la branche qui la termine. Pour un flux de génération, `GenerationStream` signale l'issue à la fin du flux, par `RequestIntake` : le statut 200 de l'ouverture n'en est pas une.

### Quels types portent les compteurs et le délai ?

**Type** : `classDiagram` (UML) · **Portée** : existant et cible · **Exigences** : OBS-01, OBS-02, OBS-05

```mermaid
classDiagram
    class RequestMetrics {
        +record(alias, operation, outcome)
        +recordAdmitted(alias, operation, queued, engine)
        +snapshot() Snapshot
    }
    class Snapshot {
        <<record>>
        since
        requests
        admitted
    }
    class Measure {
        <<record>>
        client
        operation
        outcome
        count
    }
    class Load {
        <<record>>
        client
        operation
        count
        queued
        engine
    }
    class Admission {
        +queued() Duration
        +engine() Duration
        +close() void
    }
    class ClientQuota {
        +reserve(client) Reservation
    }
    class GatewayFailure {
        code
        textIndex
        retryAfterSeconds
    }
    class FailureResponses {
        +of(failure, requestId) Response
    }
    RequestMetrics ..> Snapshot : rend
    Snapshot *-- Measure : issues
    Snapshot *-- Load : durées
    Admission --> RequestMetrics : cumule à la fermeture
    ClientQuota ..> GatewayFailure : lève avec le délai
    FailureResponses ..> GatewayFailure : lit code et délai
```

Aucun port ne s'ajoute : `RequestMetrics` est une classe du paquet `application`, sans adaptateur. `Admission` tient la place active : ses durées sont celles de `Server-Timing`.

### Sous quelle issue une demande est-elle comptée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : OBS-01, OBS-02

```mermaid
flowchart TD
    debut(["Demande terminée"]) --> connue{"Application reconnue ?"}
    connue -->|Non| anonyme["Application anonyme"]
    connue -->|Oui| alias["Alias de l'application"]
    anonyme --> issue{"Comment s'est-elle terminée ?"}
    alias --> issue
    issue -->|200| ok["Issue OK"]
    issue -->|Refus ou panne| code["Issue : code d'erreur rendu"]
    issue -->|Client parti| abandon["Issue d'abandon"]
    ok --> admise{"Place obtenue ?"}
    code --> admise
    abandon --> admise
    admise -->|Oui| durees["Cumule attente et moteur"]
    admise -->|Non| fin(["Compteur seul"])
    durees --> fin
```

Les durées ne se cumulent que pour une demande qui a obtenu une place : l'attente d'un `BUSY`, d'un `TIMEOUT` ou d'un départ en file n'y entre pas.

### Qui lit quoi ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : cible · **Exigences** : OBS-03, OBS-04, OBS-05

```mermaid
flowchart LR
    exploitant["Exploitant, droit metrics"]
    app["Application cliente"]
    sonde["Sonde, sans jeton"]
    subgraph heimdall["HEIMDALL"]
        mesures(["Lire les mesures de toutes les applications"])
        delai(["Recevoir le délai de son propre refus de quota"])
        etat(["Lire l'état des opérations"])
    end
    exploitant --- mesures
    app --- delai
    app --- etat
    sonde --- etat
    app -. "refusée, 403" .- mesures
```

Une application ne lit jamais les compteurs d'une autre : seul le droit `metrics` les ouvre.

## Decisions

- **D1 — Compteurs écrits sans dépendance nouvelle.** Cherché : `quarkus-micrometer` et `quarkus-micrometer-registry-prometheus`, absents du `pom.xml` (Quarkus 3.40.2.1) ; le JDK offre `LongAdder` et `ConcurrentHashMap`. Le besoin est une vingtaine de compteurs lus à la main ou par le banc. Écarté pour l'instant : Micrometer, qui ajoute une dépendance et un format à exploiter ; l'ajout serait l'arbitrage du propriétaire, par ADR.
- **D2 — Un droit `metrics` plutôt qu'une route ouverte.** Sous Compose, le réseau `clients` atteint le port de la passerelle : une route ouverte montrerait à une application l'usage de ses voisines, contre ARCH-008 (accepté).
- **D3 — `Retry-After` pour le quota seulement.** La fin de l'heure est connue à la seconde. La durée d'une saturation ne l'est pas : annoncer un nombre pour `BUSY` serait une valeur sans source.
- **D4 — Le statut de `/health/ready` ne change pas.** Il reste celui du résumé : le banc et la recette en dépendent. Le contrôle de santé du Compose lit `/health/live`, pas cette route. Le corps s'ajoute.
- **D7 — Une issue par application et opération, sans l'usage.** Réponse à la première question ouverte. L'usage figure déjà au journal ; le compter multiplierait les clés et publierait des noms d'usage. À rouvrir si R-07 demande la charge d'un usage.
- **D8 — Une somme et un nombre, sans histogramme.** Réponse à la seconde question ouverte. La moyenne suffit au relevé de charge ; aucune source ne donne de bornes de classes. Le banc et le journal donnent les centiles.
- **D9 — État des vecteurs lu dans le moteur.** `vectors` est prêt si la politique existe et si le moteur tient son modèle, lu par `/api/tags` sans calcul. Un moteur injoignable n'est interrogé qu'une fois.
- **D11 — Un relevé du moteur à la fois, borné à 3 s.** Les sondes simultanées partagent le relevé en cours ; il n'est pas conservé, donc aucun état périmé. Le cloud désactivé se vérifie une fois par relevé, et les questions suivantes se partagent le temps restant. Écarté : un cache daté, qui rendrait un état périmé. Conséquence : un moteur qui met plus de 3 s à décrire son état rend la sonde 503.
- **D12 — Alias `unknown` réservé.** Une application de ce nom se confondrait avec les jetons inconnus : elle arrête le démarrage.
- **D10 — Lecture des mesures comptée.** Elle passe par `RequestIntake` comme toute demande, sous l'opération `metrics` ; elle apparaît à la lecture suivante.
- **D6 — État de la génération limité au moteur.** `/health/ready` ne demande pas de jeton : elle ne peut nommer ni application ni usage. Pour la génération, elle dit si des usages sont déclarés et si le moteur est joignable, cloud désactivé ; le modèle d'un usage ne se charge qu'à sa première demande (R-16).
- **D5 — Une issue d'abandon distincte.** Un client parti n'est ni un succès ni une échéance ; le compter ailleurs fausserait le taux d'erreur.

## Sécurité et confidentialité

Les mesures portent des alias, des noms d'opération, des codes et des durées. Un jeton inconnu est compté sous une application anonyme : son contenu n'entre dans aucune clé. Le nombre de clés est borné par le nombre d'applications déclarées, d'opérations et de codes : une demande ne peut pas en créer. Le droit `metrics` se donne à un jeton réservé à l'exploitant.

## Concurrence et admission

Le comptage ne prend aucun verrou partagé avec l'admission. La lecture des mesures ne passe ni par la file ni par le quota, et n'appelle pas le moteur. `/health/ready` ne déclenche aucune inférence (OBS-04-S3).

## Observabilité

C'est l'objet du changement. Les lignes de journal existantes restent inchangées : les compteurs doivent s'accorder avec elles.

## Vérification

| Exigence | Preuve |
| --- | --- |
| OBS-01, OBS-02 | Tests de `RequestMetrics` sans moteur, puis test de contrat qui compare compteurs et issues, de même nature que `RequestLogTest` |
| OBS-03 | Test de contrat des droits ; sentinelles, comme T06 |
| OBS-04 | `SummaryContractTest` étendu ; moteur simulé qui compte ses appels |
| OBS-05 | `ClientQuotaTest` sur horloge injectée, puis `ClientIsolationContractTest` |

Non prouvable sur moteur simulé : la justesse des durées sous charge réelle. Le banc compare ses propres mesures aux compteurs.

## Migration Plan

Activation : accorder `metrics` à un jeton de l'exploitant. Sans ce jeton, la route refuse tout le monde et le reste du service est inchangé. Retour au fournisseur direct : sans objet, aucune route d'inférence ne change.

## Risks / Trade-offs

- [Compteurs remis à zéro au redémarrage] → acceptable pour un relevé de charge ; le rapport note l'instant du démarrage.
- [Un adaptateur ignore `Retry-After`] → il garde son comportement actuel ; `docs/etude/integration.md` décrit l'usage attendu.
- [Corps ajouté à `/health/ready`] → une sonde qui ne lit que le statut n'est pas touchée.

## Open Questions

Aucune. Compter par usage de génération : non (D7). Histogramme des durées : non, une somme et un nombre (D8).

# Vues — mesures et disponibilité

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-27  
> **But** : Détailler, en UML, les compteurs d'usage, l'état par opération et le délai d'un refus de quota.

Capacité : `service-observability` (OBS-01 à OBS-05), dans le changement [mesures-et-disponibilite](../../../openspec/changes/archive/2026-12-25-mesures-et-disponibilite/specs/service-observability/spec.md). Parties : Mesures, Moteur et disponibilité, Identité et admission. Code : `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, mesures](../arc42/05-vue-blocs.md#mesures) |
| Séquence | [Séquence : compter une demande](#séquence--compter-une-demande) |
| Classes | [Classes des mesures](#classes-des-mesures) |
| États | Non applicable : un compteur n'a pas de cycle de vie |
| Activité | [Issue d'une demande](#activité--issue-dune-demande), [état des opérations](#activité--état-des-opérations) |
| Cas d'utilisation | [Cas d'utilisation](#cas-dutilisation) |
| Paquets | [Chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) |
| Contexte, déploiement | [Chapitre 3](../arc42/03-contexte-perimetre.md), [chapitre 7](../arc42/07-vue-deploiement.md) : ni système, ni processus, ni port propre aux mesures |
| Stockage | Non applicable : les compteurs vivent en mémoire et repartent de zéro au redémarrage |

## Cas d'utilisation

**Question** : Qui lit quoi ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : existant · **Exigences** : OBS-03, OBS-04, OBS-05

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

## Séquence : compter une demande

**Question** : Quand une demande est-elle comptée, et que dit un refus de quota ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant · **Exigences** : OBS-01, OBS-02, OBS-05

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

Le cas d'usage cumule les durées par `Admission`, à la fin de la demande, même si un chargement garde la place ensuite : une demande qui a obtenu une place y entre, quelle que soit son issue. Une demande qui quitte la file sans place, sur `BUSY`, `TIMEOUT` ou `CANCELLED`, n'y entre pas, son attente non plus. Pour un flux de génération, `GenerationStream` signale l'issue à `RequestIntake` à la fin du flux : le statut 200 de l'ouverture n'en est pas une.

## Activité : issue d'une demande

**Question** : Sous quelle issue une demande est-elle comptée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant · **Exigences** : OBS-01, OBS-02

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

L'application anonyme se nomme `unknown` et l'abandon `CANCELLED`, comme dans le journal. Une application connue mais sans droit garde son alias. Une demande refusée avant `RequestIntake` (415, 413 sur la longueur annoncée, corps trop lent) ou arrêtée par une erreur imprévue (500) n'entre pas dans ce parcours : ni ligne ni compteur. `admitted` est cumulé avant que l'issue soit comptée : une lecture peut l'y voir en avance de quelques demandes.

## Activité : état des opérations

**Question** : Comment `/health/ready` établit-elle l'état de chaque opération ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `Availability` · **Exigences** : OBS-04

```mermaid
flowchart TD
    debut(["GET /health/ready"]) --> moteur{"Moteur joignable,<br/>cloud désactivé ?"}
    moteur -->|Non| aucune["Trois opérations unavailable"]
    moteur -->|Oui| resume{"Résumé : échauffé<br/>et runtime présent ?"}
    resume --> vecteurs{"Vecteurs : politique déclarée<br/>et modèle présent ?"}
    vecteurs --> generation{"Génération : au moins<br/>un usage déclaré ?"}
    generation --> statut{"Résumé prêt ?"}
    aucune --> indisponible(["503 et les trois états"])
    statut -->|Oui| pret(["200 et les trois états"])
    statut -->|Non| indisponible
```

Chaque réponse donne `ready` ou `unavailable` à son opération. Le statut HTTP ne suit que le résumé. Aucune lecture ne déclenche d'inférence, et un moteur injoignable n'est interrogé qu'une fois. Un seul relevé court à la fois, borné à 3 s en tout ; les sondes simultanées le partagent, et la suivante en ouvre un neuf. Une opération que le moteur n'a pas décrite à temps est `unavailable`.

## Classes des mesures

**Question** : Quels types portent les compteurs, l'état et le délai ?

**Type** : `classDiagram` (UML) · **Portée** : existant, paquets `application`, `domain` et `rest` · **Exigences** : OBS-01, OBS-02, OBS-04, OBS-05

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
    class RequestIntake {
        +ended(recognised, written, outcome, figures) void
    }
    class MetricsResource {
        <<resource>>
        +read(authorization, routing) Response
    }
    class HealthResource {
        <<resource>>
    }
    class Availability {
        +states() States
    }
    class States {
        <<record>>
        summary
        vectors
        generation
    }
    class ClientQuota {
        +reserve(client) Reservation
    }
    class GatewayFailure {
        +code() Code
        +retryAfterSeconds() OptionalLong
    }
    class FailureResponses {
        +of(failure, requestId) Response
    }
    RequestMetrics ..> Snapshot : rend
    Snapshot *-- Measure : issues
    Snapshot *-- Load : durées
    Admission --> RequestMetrics : cumule à la fermeture
    RequestIntake --> RequestMetrics : compte avec la ligne
    MetricsResource --> RequestIntake : confie la réception
    MetricsResource --> RequestMetrics : copie les compteurs
    HealthResource --> Availability : demande les états
    Availability ..> States : rend
    ClientQuota ..> GatewayFailure : lève avec le délai
    FailureResponses ..> GatewayFailure : lit code et délai
```

`RequestMetrics` ne dépend que du JDK. Ses clés viennent d'alias déclarés, de noms d'opération et de codes : une demande ne peut pas en créer.

## Preuves

[`RequestMetricsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestMetricsTest.java), [`RequestIntakeTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/RequestIntakeTest.java), [`RequestLogTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestLogTest.java), [`MetricsContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MetricsContractTest.java), [`AvailabilityTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AvailabilityTest.java), [`QueueCancellationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/QueueCancellationTest.java), [`ClientQuotaTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientQuotaTest.java), [rapport H-37](../../benchmarks/h37/rapport.md).

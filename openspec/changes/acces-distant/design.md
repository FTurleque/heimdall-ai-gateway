# Design

**Profil** : complet

## Context

Règle de destination : SEC-001, dont la partie M3 est proposée. [Existant vérifié] Le prototype ne stocke rien ; un budget en argent impose une mémoire durable. Les exigences en vigueur interdisent tout envoi distant (`openspec/specs/local-summary/spec.md`, Confidentialité).

## Goals / Non-Goals

**Goals:** aucune donnée ni aucune dépense sans décision préalable.

**Non-Goals:** choisir un fournisseur.

## Composants et contrats

| Bloc | Responsabilité |
| --- | --- |
| Politique de destination | Quatre éléments exigés, refus par défaut |
| Registre de budget | Réserver, régulariser, libérer, conserver |
| Fournisseur simulé | Coût connu, réponse perdue, livraison répétée |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs décident d'un envoi distant ? | Identité et admission, Assemblage et configuration | DST-01, DST-02, BUD-01 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Comment une demande distante est-elle servie ou refusée ? | Résumé, Identité et admission | DST-01, DST-02, BUD-01, BUD-02, BUD-03 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Quels types portent la décision et le budget ? | Identité et admission | DST-01, BUD-01, BUD-02, BUD-04 | `docs/architecture/arc42/05-vue-blocs.md` |
| États | UML | Que devient l'argent réservé ? | Identité et admission | BUD-01, BUD-02, BUD-03 | `docs/architecture/diagrams/budget-reservation.md` |
| Activité | flowchart, adaptation UML | Une donnée peut-elle quitter le poste ? | Identité et admission | DST-01, DST-02, DST-03, BUD-01 | `docs/architecture/diagrams/remote-authorization.md` |
| Paquets | flowchart, adaptation UML | Où se place l'adaptateur de stockage ? | Assemblage et configuration | BUD-04 | `docs/architecture/arc42/05-vue-blocs.md` |
| Cas d'utilisation | flowchart, adaptation UML | Qui autorise, qui dépense, qui rapproche ? | Identité et admission | DST-01, BUD-03 | `docs/architecture/diagrams/remote-authorization.md` |
| Déploiement | C4 | Non applicable : se dessine avec l'ADR de stockage (tâche 1.3) : ni processus, ni fichier, ni port n'est choisi | — | — | — |
| Contexte | C4 | Non applicable : le fournisseur distant figure déjà dans la vue d'arc42 §3 ; ici, il est simulé | — | — | — |
| Stockage | entité-relation | Que doit retrouver le service après un arrêt ? | Déploiement | BUD-01, BUD-02, BUD-04 | `docs/architecture/diagrams/budget-reservation.md` |

Les noms de types et de blocs marqués « cible » sont des propositions.

### Quels blocs décident d'un envoi distant ?

**Type** : `C4Component` · **Portée** : cible, sauf mention « existant » · **Exigences** : DST-01, DST-02, BUD-01

```mermaid
C4Component
    title Accès distant — parties touchées

    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")

    Container_Boundary(passerelle, "Passerelle") {
        Component(summarizeUseCase, "SummarizeUseCase", "Java", "Modifié : fixe la route avant tout appel")
        Component(admitter, "Admitter", "Java", "Existant : donne la place et le temps restant")
        Component(routePolicy, "RoutePolicy", "Java", "Cible : exige quatre éléments, refuse par défaut")
        Component(budgetLedger, "«interface» BudgetLedger", "Java", "Cible : réserve, régularise, libère")
        Component(ledgerStore, "«adapter» Registre", "Non déterminé", "Cible : conserve les réservations")
        Component(inferencePort, "«interface» InferencePort", "Java", "Existant : contrat d'inférence du domaine")
        Component(ollamaAdapter, "«adapter» OllamaAdapter", "Client HTTP du JDK", "Existant : moteur local")
        Component(simulatedProvider, "«adapter» Fournisseur simulé", "Doublure de test", "Cible : coût connu, pannes provoquées")
    }

    Rel(argos, summarizeUseCase, "Demande un résumé", "HTTP/JSON")
    Rel(summarizeUseCase, routePolicy, "Demande la route")
    Rel(summarizeUseCase, budgetLedger, "Réserve si la route est distante")
    Rel(summarizeUseCase, admitter, "Demande une place")
    Rel(summarizeUseCase, inferencePort, "Demande un résumé sur la route fixée")
    Rel(ledgerStore, budgetLedger, "Implémente")
    Rel(ollamaAdapter, inferencePort, "Implémente")
    Rel(simulatedProvider, inferencePort, "Implémente")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

La politique et le registre sont dans le domaine, avant l'adaptateur : aucun adaptateur ne peut décider seul d'un envoi. `BudgetLedger` est un port parce qu'il a un stockage durable et une doublure de test (ARCH-007, accepté).

### Comment une demande distante est-elle servie ou refusée ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible, fournisseur simulé · **Exigences** : DST-01, DST-02, BUD-01, BUD-02, BUD-03

```mermaid
sequenceDiagram
    autonumber
    participant argos as ARGOS
    participant useCase as SummarizeUseCase
    participant routePolicy as RoutePolicy
    participant ledger as BudgetLedger
    participant provider as Fournisseur simulé

    argos->>useCase: Demande autorisée
    useCase->>routePolicy: Route de la tâche ?
    alt Politique absente ou illisible
        routePolicy-->>useCase: Route locale seulement, aucune connexion externe
    else Règle incomplète
        routePolicy-->>argos: 403, aucune connexion externe
    else Route distante autorisée
        useCase->>ledger: Réserve le coût maximal
        alt Budget insuffisant ou registre indisponible
            ledger-->>argos: Refus, aucun appel
        else Réservé
            useCase->>provider: Envoie une fois
            alt Résultat reçu
                provider-->>useCase: Réponse et consommation
                useCase->>ledger: Régularise au coût réel
                useCase-->>argos: 200
            else Échec certain avant envoi
                useCase->>ledger: Libère
                useCase-->>argos: 503 UNAVAILABLE
            else Issue inconnue
                provider--xuseCase: Réponse perdue
                useCase->>ledger: Marque à rapprocher
                useCase-->>argos: 504 TIMEOUT, aucun second appel
            end
        end
    end
```

La séquence laisse de côté l'admission : son ordre avec la réservation est une question ouverte. Chaque refus précède la connexion externe. La demande de route locale n'entre jamais dans la branche distante, même quand Ollama est arrêté (DST-03).

### Une donnée peut-elle quitter le poste ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : DST-01, DST-02, DST-03, BUD-01

```mermaid
flowchart TD
    debut(["Demande autorisée"]) --> lisible{"Politique lisible ?"}
    lisible -->|Non| localeSeule["Route locale seulement"]
    lisible -->|Oui| route{"Route de la tâche ?"}
    route -->|Locale| localeSeule
    localeSeule --> moteur{"Moteur local disponible ?"}
    moteur -->|Non| panne["503 UNAVAILABLE<br/>aucun repli distant"]
    moteur -->|Oui| traite(["Traitement local"])
    route -->|Distante| quatre{"Application, tâche, catégorie<br/>et fournisseur autorisés ?"}
    quatre -->|Non| refus["403, rien envoyé"]
    quatre -->|Oui| budget{"Coût maximal réservable ?"}
    budget -->|Non| sansBudget["Refus de budget, rien envoyé"]
    budget -->|Oui| envoi(["Un seul envoi distant"])
```

Aucune flèche ne va de la panne locale vers l'envoi distant : l'absence de repli se lit dans le graphe et se prouve par un test.

### Que devient l'argent réservé ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : BUD-01, BUD-02, BUD-03

```mermaid
stateDiagram-v2
    state "Réservée" as Reservee
    state "Régularisée" as Regularisee
    state "Libérée" as Liberee
    state "À rapprocher" as ARapprocher
    [*] --> Reservee: budget suffisant
    Reservee --> Regularisee: résultat reçu, coût réel
    Reservee --> Liberee: échec certain avant envoi
    Reservee --> ARapprocher: issue inconnue ou arrêt brutal
    ARapprocher --> Regularisee: coût confirmé
    ARapprocher --> Liberee: absence de coût confirmée
    Regularisee --> Regularisee: résultat livré de nouveau, sans débit
    Regularisee --> [*]
    Liberee --> [*]
```

Un doute garde l'argent réservé : un refus de trop vaut mieux qu'une dépense de trop.

### Quels types portent la décision et le budget ?

**Type** : `classDiagram` (UML) · **Portée** : cible · **Exigences** : DST-01, BUD-01, BUD-02, BUD-04

```mermaid
classDiagram
    class RoutePolicy {
        +route(client, task) Route
    }
    class RemoteRule {
        <<record>>
        client
        task
        dataCategory
        provider
    }
    class Route {
        <<sealed>>
    }
    class BudgetLedger {
        <<interface>>
        +reserve(client, provider, maximumCost) Reservation
        +settle(reservation, actualCost) void
        +release(reservation) void
        +markUncertain(reservation) void
    }
    class Reservation {
        <<record>>
        id
        maximumCost
        state
    }
    class ReservationState {
        <<enumeration>>
        RESERVED
        SETTLED
        RELEASED
        TO_RECONCILE
    }
    RoutePolicy --> RemoteRule : applique
    RoutePolicy --> Route : décide
    BudgetLedger --> Reservation : délivre
    Reservation --> ReservationState : porte
```

La catégorie de données est un champ de la règle du serveur, jamais de la demande.

### Où se place l'adaptateur de stockage ?

**Type** : `flowchart`, adaptation du diagramme de paquets UML · **Portée** : existant en trait plein, cible en pointillé · **Exigences** : BUD-04

```mermaid
flowchart TD
    subgraph gateway["io.heimdall.gateway"]
        rest["rest"]
        application["application"]
        domain["domain"]
        ollama["ollama"]
        watchtower["watchtower"]
        registre["registre de budget (cible)"]
    end
    rest --> application
    rest --> domain
    rest --> ollama
    rest --> watchtower
    application --> domain
    ollama --> domain
    watchtower --> domain
    registre -.->|implémente BudgetLedger| domain
    rest -.->|assemble| registre
```

`domain` ne dépend toujours que du JDK. `ArchitectureTest` reçoit le nouveau paquet dans la même tâche que son code.

### Qui autorise, qui dépense, qui rapproche ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : cible · **Exigences** : DST-01, BUD-03

```mermaid
flowchart LR
    application["Application cliente"]
    proprietaire["Propriétaire"]
    subgraph heimdall["HEIMDALL"]
        demander(["Demander une opération"])
        autoriser(["Vérifier l'autorisation distante"])
        reserver(["Réserver le budget"])
        regler(["Écrire les règles et les budgets"])
        rapprocher(["Trancher une issue inconnue"])
    end
    application --- demander
    proprietaire --- regler
    proprietaire --- rapprocher
    demander -.->|inclut, route distante| autoriser
    autoriser -.->|inclut| reserver
```

L'application demande une opération, pas une destination : elle ne voit ni la règle ni le fournisseur.

### Que doit retrouver le service après un arrêt ?

**Type** : `erDiagram` · **Portée** : cible, modèle logique ; le moteur de stockage se décide par ADR · **Exigences** : BUD-01, BUD-02, BUD-04

```mermaid
erDiagram
    BUDGET ||--o{ RESERVATION : "est entamé par"
    BUDGET {
        string application
        string fournisseur
        string periode "à décider"
        decimal plafond
    }
    RESERVATION {
        string id
        string etat
        decimal cout_maximal
        decimal cout_reel "absent avant régularisation"
        datetime creee_le
    }
```

Aucune colonne ne porte de texte, de résumé ni de jeton. Un coût réel absent reste absent : il ne vaut pas zéro.

## Decisions

- **D1 — Refus par défaut**, sans règle implicite (SEC-001, partie M3 proposée).
- **D2 — Réserver le coût maximal**, puis corriger. Écarté : compter après coup, qui laisse deux demandes simultanées dépasser le budget.
- **D3 — Route fixée avant l'appel au moteur.** Une panne ne la change pas : le repli distant n'a pas de chemin dans le code.
- **D4 — Stockage du registre par ADR**, déjà annoncé dans `docs/architecture/arc42/09-decisions.md`.
- **D5 — Politique illisible : route locale seulement.** Les demandes locales continuent ; aucune demande ne part au loin (DST-02).

## Sécurité et confidentialité

La catégorie de données vient de la politique du serveur : une application ne peut pas déclarer elle-même ses données non confidentielles. Aucune clé de fournisseur n'existe dans ce changement.

## Concurrence et admission

Réservation atomique : deux demandes simultanées ne voient jamais le même solde. Vérification par test concurrent répété.

## Observabilité

Budget consommé, réservé et à rapprocher, par application et fournisseur. Aucun contenu.

## Vérification

| Exigence | Preuve |
| --- | --- |
| DST-01 à DST-03 | Tests de contrat, fournisseur simulé, connexions externes observées |
| BUD-01, BUD-02 | Test concurrent, mutation ciblée sur la réservation |
| BUD-03, BUD-04 | Réponse perdue et arrêt brutal simulés |

## Migration Plan

Livrer avec toutes les routes distantes désactivées. Retour : désactiver les routes ; le traitement local et les fournisseurs directs ne dépendent pas du registre.

## Risks / Trade-offs

- [Registre indisponible] → refuser le distant, garder le local.
- [Réservations oubliées] → liste à rapprocher, jamais libérée par simple délai.

## Open Questions

- [Question] Une demande distante prend-elle une place d'admission, qui protège le moteur local ? Si oui, un refus `BUSY` ou `TIMEOUT` avant envoi doit libérer la réservation.
- [Question] Quel stockage ? Objet d'un ADR. Le code existant et les dépendances déclarées n'en offrent aucun ; un ajout est l'arbitrage du propriétaire.
- [Question] Quel code pour un budget insuffisant, et `FORBIDDEN` suffit-il pour une règle incomplète ?
- [Question] Un modèle distant peut-il servir des vecteurs ? Son espace diffère toujours de celui d'un index local (DATA-001, proposé).
- [Question] Budget par jour, par mois, ou les deux ? Décision du propriétaire.

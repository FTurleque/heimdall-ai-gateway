# Design

**Profil** : complet

## Context

[Existant vérifié] `ModelKeeper.refresh` appelle `InferencePort.load()` à chaque période, puis échauffe le modèle une fois. Seul l'échauffement prend la place active. `OllamaAdapter.load` envoie `POST /api/generate` sans texte, avec `num_ctx` et `keep_alive`, sous `heimdall.engine.load-timeout`.

[Existant vérifié] `SummarizeUseCase`, `EmbedUseCase` et `GenerateUseCase` appellent le moteur dans l'échéance de la demande. Aucun ne regarde si le modèle est en mémoire.

[Existant vérifié] `OllamaAdapter.ready` lit `/api/ps` et exige le modèle des résumés.

[Existant vérifié] Le moteur abandonne un chargement quand l'appel est coupé : `aborting load` dans son journal (`docs/benchmarks/h33/rapport.md`).

Exigences : `openspec/changes/chargement-des-modeles/specs/`.

## Goals / Non-Goals

**Goals:**

- qu'une demande finisse par être servie sans intervention de l'exploitant ;
- qu'aucun modèle ne soit évincé sans demande.

**Non-Goals:**

- réduire le coût d'un changement de modèle ;
- tenir la charge continue des trois applications.

## Composants et contrats

| Bloc | Paquet | Responsabilité | Change |
| --- | --- | --- | --- |
| `ModelLoads` | `application` | Conduit le chargement d'une demande et garde sa place jusqu'à la fin | Nouveau |
| `ModelLoad` | `domain` | Dit si un modèle est en mémoire, et le charge | Nouveau |
| `ModelLoading` | `domain` | Moment où un adaptateur demande le modèle, une fois ses contrôles passés | Nouveau |
| `EngineLoad` | `ollama` | Réalise `ModelLoad` par `/api/ps`, `/api/generate` et `/api/embed` | Nouveau |
| `ModelKeeper` | `application` | Charge et échauffe au démarrage, puis prolonge sans recharger | Modifié |
| `Admission` | `application` | Attend le modèle, et garde sa place à un chargement qui dure plus que la demande | Modifié |
| `SummarizeUseCase`, `EmbedUseCase`, `GenerateUseCase` | `application` | S'assurent du modèle avant l'inférence | Modifiés |
| `InferencePort` | `domain` | `ready` dit que le runtime qualifié est présent ; `load` devient un `ModelLoad` | Modifié |

Aucune clé nouvelle : `heimdall.engine.load-timeout` borne chaque chargement, `heimdall.engine.refresh-period` rythme la prolongation.

Ports existants examinés : `InferencePort.load` ne vise que le modèle des résumés ; `EmbeddingPort` et `GenerationPort` n'ont pas de chargement. `ModelLoad` a une doublure de test, comme ARCH-007 le demande.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Qui charge un modèle ? | Moteur et disponibilité ; Identité et admission | CHM-01, CHM-03 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Que devient une demande dont le modèle n'est pas en mémoire ? | Moteur et disponibilité ; Identité et admission | CHM-01, CHM-02 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Quels types portent le chargement ? | Moteur et disponibilité | CHM-01 | `docs/architecture/arc42/05-vue-blocs.md` |
| États | UML | Quand le service est-il prêt ? | Moteur et disponibilité | Disponibilité, OBS-04 | `docs/architecture/diagrams/local-summary.md` |
| Activité | flowchart, adaptation UML | Faut-il prolonger le modèle des résumés ? | Moteur et disponibilité | CHM-03 | `docs/architecture/diagrams/local-summary.md` |
| Paquets | flowchart, adaptation UML | Non applicable : `ModelLoad` suit les dépendances existantes, `application` et `ollama` vers `domain` | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : la passerelle ne stocke rien | — | — | — |

### Qui charge un modèle ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : CHM-01, CHM-03

```mermaid
C4Component
    title Chargement des modèles — blocs touchés

    System_Ext(ollama, "Ollama", "Garde les modèles en mémoire")

    Container_Boundary(passerelle, "Passerelle") {
        Component(useCases, "Cas d'usage", "Java, paquet application", "Modifiés : résumé, vecteurs, génération")
        Component(modelLoads, "ModelLoads", "Java, paquet application", "Nouveau : conduit le chargement d'une demande")
        Component(modelKeeper, "ModelKeeper", "Java, paquet application", "Modifié : échauffe, puis prolonge sans recharger")
        Component(admissionGate, "AdmissionGate", "Java, paquet domain", "Existant : une place active")
        Component(modelLoad, "ModelLoad", "Java, paquet domain", "Nouveau : modèle en mémoire, chargement")
        Component(engineLoad, "EngineLoad", "Java, paquet ollama", "Nouveau : appelle le moteur")
    }

    Rel(useCases, admissionGate, "Prennent la place active")
    Rel(useCases, modelLoads, "Confient leur place le temps du chargement")
    Rel(modelKeeper, admissionGate, "Prend la place hors quota")
    Rel(modelKeeper, modelLoad, "Charge, puis prolonge")
    Rel(modelLoads, modelLoad, "Vérifie et charge")
    Rel(engineLoad, modelLoad, "Réalise")
    Rel(engineLoad, ollama, "Lit et charge", "HTTP/JSON, boucle locale")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Tout chargement passe par la place active : deux chargements ne se suivent que si deux demandes l'exigent.

### Que devient une demande dont le modèle n'est pas en mémoire ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : CHM-01, CHM-02

```mermaid
sequenceDiagram
    autonumber
    participant app as Application
    participant useCase as Cas d'usage
    participant loads as ModelLoads
    participant ollama as Ollama

    app->>useCase: Demande autorisée et valide
    useCase->>useCase: Prend la place active, ou refuse par 429
    useCase->>loads: S'assure du modèle, dans l'échéance de la demande
    loads->>ollama: GET /api/ps
    alt Modèle en mémoire
        useCase->>ollama: Inférence
        useCase-->>app: 200
    else Chargement plus court que l'échéance
        loads->>ollama: Charge, 5 min au plus
        ollama-->>loads: Modèle chargé
        useCase->>ollama: Inférence
        useCase-->>app: 200
    else Chargement plus long que l'échéance
        loads->>ollama: Charge, 5 min au plus
        useCase-->>app: 504 TIMEOUT
        ollama-->>loads: Modèle chargé
        loads->>loads: Rend la place active
    else Chargement en échec
        loads->>ollama: Charge, 5 min au plus
        ollama--xloads: Échec
        loads->>loads: Rend la place active
        useCase-->>app: 503 UNAVAILABLE
    end
```

Après un 504, une nouvelle demande reçoit 429 `BUSY` tant que le chargement dure, puis 200. Le départ du client suit la même branche que l'échéance : le chargement continue.

### Quels types portent le chargement ?

**Type** : `classDiagram` (UML) · **Portée** : cible · **Exigences** : CHM-01

```mermaid
classDiagram
    class ModelLoads {
        +start(load, operation) CompletableFuture
        +close() void
    }
    class ModelLoad {
        <<interface>>
        +done(remaining) boolean
        +run(limit) void
    }
    class ModelLoading {
        <<interface>>
        +await(load) void
    }
    class Admission {
        +remaining() Duration
        +await(load) void
        +close() void
    }
    class ModelKeeper {
        +start() void
        +ready(remaining) boolean
    }
    class EngineLoad
    Admission ..|> ModelLoading : par référence de méthode
    Admission --> ModelLoads : lance, puis garde la place
    ModelLoads --> ModelLoad : exécute
    ModelKeeper --> ModelLoad : charge et prolonge
    EngineLoad ..|> ModelLoad
```

`EngineLoad` n'envoie pas de contexte quand le runtime fixe le sien, comme pour un profil `EMBEDDED`.

### Quand le service est-il prêt ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : Disponibilité, OBS-04

```mermaid
stateDiagram-v2
    state "Chargement (503)" as chargement
    state "Échauffement (503)" as echauffement
    state "Prêt, modèle en mémoire (200)" as pret
    state "Prêt, modèle évincé (200)" as evince
    state "Moteur ou runtime absent (503)" as absent
    [*] --> chargement: démarrage
    chargement --> chargement: échec, reprise à la période suivante
    chargement --> echauffement: modèle chargé
    echauffement --> chargement: échec, reprise à la période suivante
    echauffement --> pret: inférence réussie
    pret --> evince: autre modèle chargé par une demande
    evince --> pret: résumé demandé
    pret --> absent: moteur arrêté ou runtime retiré
    evince --> absent: moteur arrêté ou runtime retiré
    absent --> chargement: moteur de retour
    pret --> [*]: arrêt, 2 s au plus
```

Un modèle évincé reste servable : le recharger prend de 5,2 à 12,3 s dans les mesures de H-33, sous l'échéance de 30 s.

### Faut-il prolonger le modèle des résumés ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : CHM-03

```mermaid
flowchart TD
    debut(["Période écoulée"]) --> echauffe{"Échauffement acquis ?"}
    echauffe -->|Non| charger(["Prendre la place, charger, échauffer"])
    echauffe -->|Oui| libre{"Place active libre ?"}
    libre -->|Non| rien(["Ne rien faire"])
    libre -->|Oui| joignable{"Moteur joignable ?"}
    joignable -->|Non| oublier(["Oublier l'échauffement"])
    joignable -->|Oui| memoire{"Modèle en mémoire ?"}
    memoire -->|Non| rien
    memoire -->|Oui| prolonger(["Prolonger, sous la place active"])
```

La place prise pendant la prolongation empêche qu'une demande évince le modèle entre la lecture et l'appel.

## Decisions

- **D1 — La passerelle charge, puis infère** (ARCH-015, accepté). Écarté : laisser l'inférence charger le modèle, car sa coupure annule le chargement.
- **D2 — Place gardée pendant le chargement.** Le moteur ne traite qu'une demande à la fois ; rendre la place laisserait une autre demande évincer le modèle en cours de chargement. Écarté : une file propre aux chargements, sans gain mesuré.
- **D3 — 504 puis 429, sans code nouveau.** Le contrat garde ses codes et la passerelle ne répète rien. Écarté : un code « chargement en cours », qui imposerait une PR chez chaque client.
- **D4 — Prolonger sans recharger.** Écarté : supprimer la prolongation, car le premier résumé après 5 min sans demande attendrait un chargement.
- **D5 — Disponibilité sans exiger la mémoire.** Écarté : garder la règle actuelle, qui rend 503 dès qu'une génération évince le modèle.
- **D6 — Mécanisme.** Cherché dans le JDK 21 : `Thread.ofVirtual` et `CompletableFuture`, déjà employés par `ModelKeeper` et `Availability`, suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Un chargement n'envoie aucun texte de client. Le contrôle du cloud désactivé et celui du runtime qualifié précèdent chaque chargement, comme chaque inférence, et celui du contexte aussi : une demande refusée n'évince aucun modèle. Le journal nomme l'opération, l'issue et la durée, jamais le contenu.

## Concurrence et admission

La demande qui déclenche un chargement a déjà pris sa place et son quota. À son échéance, elle confie sa place au chargement, qui la rend à la fin, réussie ou non, une seule fois. À l'arrêt du service, le chargement est interrompu comme `ModelKeeper`, 2 s au plus.

Une application peut donc attendre un chargement de 5 min au plus demandé par une autre. ISO-02 reste vraie : elle est servie au tour suivant, si elle attend encore.

## Observabilité

Une ligne de journal par chargement : opération, issue, durée. Les compteurs d'OBS-01 et OBS-02 ne changent pas : le temps de chargement compte dans le temps de moteur de la demande, jusqu'à son échéance.

## Vérification

| Exigence | Preuve |
| --- | --- |
| CHM-01, CHM-02 | Tests de `ModelLoads` sur doublure, puis tests de contrat des trois opérations sur un faux moteur au chargement retenu |
| CHM-03 | `ModelKeeperTest` : appels reçus par la doublure, modèle présent, évincé, place occupée |
| Disponibilité, OBS-04 | `ModelKeeperTest`, `AvailabilityTest`, `SummaryContractTest` |
| Effet réel | `node benchmarks/h33.mjs reel` rejoué : premier accès, changements de modèle, charge commune, sonde |

## Migration Plan

Activation : déployer la version ; aucune clé ne change. Retour : redéployer la version antérieure et charger les modèles hors de la passerelle après un démarrage. Retour au fournisseur direct : chaque application rétablit son fournisseur, sans lien avec ce changement.

## Risks / Trade-offs

- [Modèle qui ne se charge jamais] → la place est prise jusqu'à 5 min à chaque demande de ce modèle. Un échec rapide, comme un modèle absent, rend la place aussitôt. Le journal nomme l'opération.
- [Même modèle demandé avec deux contextes] → le contexte que donne `/api/ps` se compare à celui de l'appel : un écart vaut un chargement, protégé comme les autres, et le maintien s'abstient. Chaque alternance coûte de 4 à 7 s (`docs/benchmarks/h33/rapport.md`). Déclarer le même contexte aux usages d'un modèle.
- [Moteur redémarré entre deux périodes] → l'échauffement semble encore acquis : la première demande charge le modèle, et peut recevoir 504 une fois.
- [Contexte que le moteur borne sous celui de l'appel] → les deux valeurs diffèrent toujours : un chargement sans effet précède chaque demande, et le maintien s'abstient. Non mesuré.
- [Première inférence longue après un chargement] → le moteur prépare son calcul à ce moment. La tâche 5.1 le mesure pour Alfred et pour les vecteurs.

## Open Questions

- [Existant vérifié] `POST /api/embed` avec une liste vide charge un modèle de vecteurs sous Ollama 0.40.26 (`docs/benchmarks/h44/rapport.md`). Les autres versions restent indéterminées.

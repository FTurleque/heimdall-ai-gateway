# 5. Vue des blocs de construction

> **Version** : 1.5.0  
> **LastUpdate** : 2026-12-17  
> **But** : Décrire la structure statique du système, de ses conteneurs à ses composants critiques.

Les vues décrivent la passerelle de `prototypes/quarkus-gateway/`, construite jusqu'à M1 selon [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md).

## 5.1 Niveau 1 — Conteneurs

**Type** : `C4Container` · **Portée** : HEIMDALL

```mermaid
C4Container
    title Diagramme de conteneurs — HEIMDALL

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")
    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")

    Container_Boundary(heimdall, "HEIMDALL") {
        Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
    }

    Boundary(moteur, "Moteur local", "Processus voisin") {
        System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    }

    Rel(argos, passerelle, "Demande un résumé", "HTTP/JSON")
    Rel(exploitant, passerelle, "Interroge les sondes", "HTTP")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP/JSON")

    UpdateRelStyle(exploitant, passerelle, $offsetX="-60", $offsetY="-25")
    UpdateRelStyle(passerelle, ollama, $offsetY="-15")
    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

### Passerelle

| | |
| --- | --- |
| **Responsabilité** | Décider si une application peut utiliser le moteur, et quand |
| **Interfaces exposées** | `POST /v1/summaries`, `GET /health/live`, `GET /health/ready` |
| **Interfaces consommées** | Ollama : `POST /api/chat`, `POST /api/generate`, `GET /api/ps`, `GET /api/status` |
| **Dépendances** | Configuration locale ; aucune base |
| **Code source** | `prototypes/quarkus-gateway/` |

## 5.2 Niveau 2 — Composants

**Type** : `C4Component` · **Portée** : conteneur Passerelle

```mermaid
C4Component
    title Diagramme de composants — Passerelle

    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")
    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")

    Container_Boundary(passerelle, "Passerelle") {
        Component(summaryResource, "SummaryResource", "Jakarta REST", "Lit la demande et traduit les erreurs")
        Component(healthResource, "HealthResource", "Jakarta REST", "Expose vivacité et disponibilité")
        Component(ollamaAdapter, "«adapter» OllamaAdapter", "Client HTTP du JDK", "Traduit vers le protocole Ollama")
        Component(admissionGate, "AdmissionGate", "Java", "Borne les demandes actives et en attente")
        Component(summarizeUseCase, "SummarizeUseCase", "Java", "Enchaîne droit, validation, admission et appel")
        Component(inferencePort, "«interface» InferencePort", "Java", "Contrat d'inférence du domaine")
        Component(clientPolicy, "ClientPolicy", "Java", "Reconnaît le client et son droit")
        Component(outputSchema, "OutputSchema", "Java", "Borne le schéma de réponse et vérifie la sortie")
        Component(modelKeeper, "ModelKeeper", "Java", "Charge, échauffe et garde le modèle")
        Component(modelProfile, "ModelProfile", "Java", "Désigne le modèle appelé et le propriétaire de son instruction")
        Component(manifestReader, "«adapter» ManifestReader", "Jackson YAML", "Lit le manifeste d'un profil de Watchtower")
    }

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(argos, summaryResource, "Demande un résumé", "HTTP/JSON")
    Rel(exploitant, healthResource, "Interroge", "HTTP")
    Rel(summaryResource, summarizeUseCase, "Autorise puis exécute")
    Rel(summarizeUseCase, clientPolicy, "Vérifie le droit")
    Rel(summarizeUseCase, admissionGate, "Demande une place")
    Rel(summarizeUseCase, inferencePort, "Demande un résumé")
    Rel(healthResource, modelKeeper, "Demande la disponibilité")
    Rel(summaryResource, outputSchema, "Construit le schéma")
    Rel(ollamaAdapter, outputSchema, "Vérifie la sortie")
    Rel(modelKeeper, inferencePort, "Charge, échauffe et vérifie")
    Rel(modelKeeper, admissionGate, "Occupe la place active")
    Rel(ollamaAdapter, inferencePort, "Implémente")
    Rel(ollamaAdapter, ollama, "Appelle", "HTTP/JSON")
    Rel(ollamaAdapter, modelProfile, "Construit les messages selon la stratégie")
    Rel(manifestReader, modelProfile, "Produit")
    Rel(summaryResource, modelProfile, "Journalise profil, version et stratégie")

    UpdateRelStyle(summarizeUseCase, admissionGate, $offsetX="-50", $offsetY="45")
    UpdateRelStyle(summarizeUseCase, inferencePort, $offsetX="-50", $offsetY="45")
    UpdateRelStyle(ollamaAdapter, ollama, $offsetY="-20")
    UpdateRelStyle(exploitant, healthResource, $offsetY="-20")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

| Composant | Dépendances | Code source (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`) |
| --- | --- | --- |
| SummaryResource | SummarizeUseCase, OutputSchema | `rest/SummaryResource.java`, erreurs dans `rest/FailureResponses.java`, refus d'un corps trop grand dans `rest/OversizedBody.java` |
| HealthResource | ModelKeeper | `rest/HealthResource.java` |
| SummarizeUseCase | ClientPolicy, AdmissionGate, InferencePort | `application/SummarizeUseCase.java` |
| ClientPolicy | JDK | `domain/ClientPolicy.java` |
| AdmissionGate | JDK | `domain/AdmissionGate.java` |
| InferencePort | JDK | `domain/InferencePort.java`, réponse typée dans `domain/Answer.java` |
| OutputSchema | JDK | `domain/OutputSchema.java` |
| ModelKeeper | InferencePort, AdmissionGate | `application/ModelKeeper.java` |
| OllamaAdapter | InferencePort, ModelProfile, Ollama | `ollama/OllamaAdapter.java`, destination dans `ollama/EngineAddress.java`, borne de réponse dans `ollama/BoundedBody.java` |
| ModelProfile | JDK | `domain/ModelProfile.java`, stratégie dans `domain/PromptStrategy.java`, messages dans `domain/ChatMessage.java` |
| ManifestReader | ModelProfile, Jackson YAML, SnakeYAML | `watchtower/ManifestReader.java` |

`rest/GatewayFactory.java` assemble ces objets à partir de `rest/GatewayConfig.java`, avec le profil lu par `ManifestReader` ou le modèle de base ; `rest/Lifecycle.java` les demande au démarrage, ce qui refuse une destination interdite avant la première demande, et lance `ModelKeeper`.

Les compteurs par client, opération et issue viennent après H-08 ; le journal par demande en tient lieu.

## 5.3 Niveau 3 — Code

**Type** : UML `classDiagram` · **Portée** : admission, schéma de réponse, port d'inférence et stratégie de prompt

```mermaid
classDiagram
    class SummarizeUseCase {
        +authorize(token) Client
        +execute(text, schema, receivedAtNanos) Summary
    }
    class ClientPolicy {
        +authorize(token, operation) Client
    }
    class AdmissionGate {
        +acquire(maxWait) Permit
        +active() int
        +queued() int
    }
    class Permit {
        +close() void
    }
    class InferencePort {
        <<interface>>
        +summarize(text, schema, remaining) Answer
        +ready() boolean
        +load() void
    }
    class Answer {
        <<interface>>
    }
    class OutputSchema {
        +of(definition) OutputSchema
        +accepts(value) boolean
    }
    class ModelKeeper {
        +start() void
        +ready() boolean
        +close() void
    }
    class OllamaAdapter {
        <<adapter>>
    }
    class ModelProfile {
        +messages(instruction, user) List~ChatMessage~
        +sendsOptions() boolean
        +acceptsRuntime(carriesInstruction) boolean
        +requireInstructionOwner(operation, instructionSet)
    }
    class PromptStrategy {
        <<enumeration>>
        EMBEDDED
        INJECTED
    }
    SummarizeUseCase --> ClientPolicy : vérifie le droit
    SummarizeUseCase --> AdmissionGate : demande une place
    SummarizeUseCase --> InferencePort : demande un résumé
    AdmissionGate --> Permit : délivre
    InferencePort <|.. OllamaAdapter : implémente
    InferencePort --> Answer : renvoie
    InferencePort --> OutputSchema : reçoit
    ModelKeeper --> InferencePort : charge le modèle
    OllamaAdapter --> ModelProfile : construit les messages
    ModelProfile --> PromptStrategy : déclare
```

| Paquet | Dépendances permises, contrôlées par `ArchitectureTest` |
| --- | --- |
| `domain` | JDK seulement |
| `application` | `domain` |
| `rest` | `application`, `domain`, `ollama` et `watchtower` pour l'assemblage |
| `ollama` | `domain` |
| `watchtower` | `domain`, Jackson, SnakeYAML |

Le banc de mesure n'est pas un bloc de HEIMDALL : voir [sa documentation](../../benchmarks/README.md).

### Traçabilité

| Élément | Preuve | Question ouverte |
| --- | --- | --- |
| Composants | Fichiers cités ci-dessus | — |
| Compteurs | Aucun code, après H-08 | — |

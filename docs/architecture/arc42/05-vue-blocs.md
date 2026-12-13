# 5. Vue des blocs de construction

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-13  
> **But** : Décrire la structure statique du système, de ses conteneurs à ses composants critiques.

Les vues décrivent le prototype M0, seul code existant. Elles valent comme cible M1 seulement si [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md) retient Quarkus.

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
| **Interfaces consommées** | Ollama : `POST /api/chat`, `GET /api/tags` |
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
    }

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(argos, summaryResource, "Demande un résumé", "HTTP/JSON")
    Rel(exploitant, healthResource, "Interroge", "HTTP")
    Rel(summaryResource, summarizeUseCase, "Autorise puis exécute")
    Rel(summarizeUseCase, clientPolicy, "Vérifie le droit")
    Rel(summarizeUseCase, admissionGate, "Demande une place")
    Rel(summarizeUseCase, inferencePort, "Demande un résumé")
    Rel(healthResource, inferencePort, "Vérifie le modèle")
    Rel(ollamaAdapter, inferencePort, "Implémente")
    Rel(ollamaAdapter, ollama, "Appelle", "HTTP/JSON")

    UpdateRelStyle(summarizeUseCase, admissionGate, $offsetX="-50", $offsetY="45")
    UpdateRelStyle(summarizeUseCase, inferencePort, $offsetX="-50", $offsetY="45")
    UpdateRelStyle(ollamaAdapter, ollama, $offsetY="-20")
    UpdateRelStyle(exploitant, healthResource, $offsetY="-20")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

| Composant | Dépendances | Code source (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`) |
| --- | --- | --- |
| SummaryResource | SummarizeUseCase | `rest/SummaryResource.java`, erreurs dans `rest/FailureResponses.java` |
| HealthResource | InferencePort | `rest/HealthResource.java` |
| SummarizeUseCase | ClientPolicy, AdmissionGate, InferencePort | `application/SummarizeUseCase.java` |
| ClientPolicy | JDK | `domain/ClientPolicy.java` |
| AdmissionGate | JDK | `domain/AdmissionGate.java` |
| InferencePort | JDK | `domain/InferencePort.java` |
| OllamaAdapter | InferencePort, Ollama | `ollama/OllamaAdapter.java` |

`rest/GatewayFactory.java` assemble ces objets à partir de `rest/GatewayConfig.java`.

Cible M1 sans code : compteurs bornés par client, opération et issue (H-06).

## 5.3 Niveau 3 — Code

**Type** : UML `classDiagram` · **Portée** : admission et port d'inférence

```mermaid
classDiagram
    class SummarizeUseCase {
        +authorize(token) Client
        +execute(text, receivedAtNanos) Summary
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
        +summarize(text, remaining) String
        +ready() boolean
    }
    class OllamaAdapter {
        <<adapter>>
    }
    SummarizeUseCase --> ClientPolicy : vérifie le droit
    SummarizeUseCase --> AdmissionGate : demande une place
    SummarizeUseCase --> InferencePort : demande un résumé
    AdmissionGate --> Permit : délivre
    InferencePort <|.. OllamaAdapter : implémente
```

| Paquet | Dépendances permises, contrôlées par `ArchitectureTest` |
| --- | --- |
| `domain` | JDK seulement |
| `application` | `domain` |
| `rest` | `application`, `domain` |
| `ollama` | `domain` |

Le banc de mesure n'est pas un bloc de HEIMDALL : voir [sa documentation](../../benchmarks/README.md).

### Traçabilité

| Élément | Preuve | Question ouverte |
| --- | --- | --- |
| Composants | Fichiers cités ci-dessus | — |
| Compteurs | Aucun code | Lesquels conserver en M1 ? |

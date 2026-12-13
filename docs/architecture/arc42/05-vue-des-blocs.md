# 5. Vue des blocs

## C4 — conteneurs et composants

Cible proposée pour M1.

```mermaid
flowchart TD
    A["Adaptateur ARGOS"] -->|JSON et jeton| G
    subgraph H["HEIMDALL · processus unique"]
        G["API REST"] --> I["Identité et validation"]
        I --> P["Politique de traitement"]
        P --> Q["Admission et échéance"]
        Q --> F["Adaptateur fournisseur"]
        I --> T["Compteurs bornés"]
        Q --> T
        F --> T
    end
    K["Configuration locale protégée"] --> I
    K --> P
    F -->|HTTP interne| O["Serveur Ollama"]
    O --> V[("Poids locaux")]
```

## UML — dépendances du prototype Java

Expérience M0, code dans `prototypes/quarkus-gateway/`.

```mermaid
classDiagram
    class SummaryResource {
      +summarize(authorization, body) Response
    }
    class SummarizeUseCase {
      +authorize(token) Client
      +execute(text, receivedAt) Summary
    }
    class ClientPolicy {
      +authorize(token, operation) Client
    }
    class AdmissionGate {
      +acquire(maxWait) Permit
    }
    class InferencePort {
      <<interface>>
      +summarize(text, remaining) String
      +ready() boolean
    }
    class OllamaAdapter
    SummaryResource --> SummarizeUseCase
    SummarizeUseCase --> ClientPolicy
    SummarizeUseCase --> AdmissionGate
    SummarizeUseCase --> InferencePort
    InferencePort <|.. OllamaAdapter
```

| Paquet | Responsabilité | Dépendances permises |
| --- | --- | --- |
| `domain` | Politique, admission, port, erreurs | JDK seulement |
| `application` | Cas d'usage | `domain` |
| `rest` | Contrat HTTP, traduction des erreurs | `application`, `domain` |
| `ollama` | Protocole du moteur | `domain` |

Les DTO Ollama restent dans l'adaptateur. Le port exprime une opération bornée. `ArchitectureTest` refuse toute dépendance du domaine vers REST, Quarkus ou l'adaptateur.

## Banc de mesure

Expérience M0. Les composants et leurs emplacements sont décrits dans la [documentation du banc](../../benchmarks/README.md).

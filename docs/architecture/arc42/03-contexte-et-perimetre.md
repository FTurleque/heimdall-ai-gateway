# 3. Contexte et périmètre

## Contexte métier — C4, niveau système

Cible proposée. Les traits pointillés désignent des jalons ultérieurs.

```mermaid
flowchart TD
    U["Utilisateur"] --> A["ARGOS"]
    D["Exploitant"] -->|Politique locale| H["HEIMDALL"]
    A -->|Résumé| H
    B["MINOS et JARVIS"] -.->|Vecteurs M2| H
    H -->|Inférence locale| O["Ollama"]
    H -.->|Autorisation M3| C["Fournisseur distant"]
    H -->|Mesures agrégées| D
```

## Interfaces techniques

| Voisin | Interface actuelle | Interface envisagée | Jalon |
| --- | --- | --- | --- |
| ARGOS | `POST /api/chat` vers Ollama | `POST /v1/summaries` | M1 |
| MINOS | `POST /api/embed` vers Ollama | contrat vectoriel à spécifier | M2 |
| JARVIS | `POST /api/embed` et `POST /api/generate` | deux activations indépendantes | M2 |
| NEXUS | `POST /api/embed` vers Ollama, recherche sémantique facultative | compression facultative du contexte | M3 |
| MORPHEUS | aucune | aide à la rédaction sur demande | M3 |
| Ollama | API HTTP locale sans authentification | moteur privé derrière la passerelle | M1 |

Les contrats observés dans le code sont détaillés dans l'[étude d'intégration](../../etude/integration.md).

## Responsabilités

| HEIMDALL | Application cliente |
| --- | --- |
| Identité de l'application, politique de destination, admission, erreurs stables, compteurs | Droits des utilisateurs, quotas par espace, documents, index, pertinence, mode dégradé |

HEIMDALL ne possède ni documents, ni index vectoriels, ni règles métier.

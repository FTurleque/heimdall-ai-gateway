# Relevé d'usage d'Ollama

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-14  
> **But** : Établir quelles applications du poste appellent quel moteur.

Relevé du 14 décembre 2026, en lecture seule : conteneurs et leurs réseaux (`docker ps`), variables `*OLLAMA*` des conteneurs applicatifs, comptage des demandes d'inférence (`POST` sur `/api/chat`, `/api/generate`, `/api/embed`, `/api/embeddings` et `/v1/`) dans les journaux conservés.

| Moteur | Applications qui le désignent | Demandes d'inférence | Constat |
| --- | --- | --- | --- |
| `argos-v2-ollama-1` (0.40.21) | ARGOS | 284 | Seul moteur utilisé |
| `minos-mcp-prod-minos-ollama-1` (0.40.13) | MINOS | 0 | Démarré, sans demande |
| `jarvis-user-prod-synology-ollama` | JARVIS | 0 | `core` et `worker` arrêtés |
| Ollama natif, `127.0.0.1:11434` | aucune application conteneurisée | 0 | Aucune inférence |

Chaque moteur conteneurisé est rattaché au seul réseau de sa pile. **Aucun moteur ne sert deux applications.**

NEXUS déclare `NEXUS_SEMANTIC_PROVIDER=ollama` avec `http://127.0.0.1:11434`. Dans un conteneur en réseau `bridge`, cette adresse désigne le conteneur lui-même : déduction, l'appel n'est pas essayé.

**Limites** : le relevé ne voit ni un autre poste, ni une configuration non déployée, ni l'usage à venir. Les journaux disent quel moteur répond, pas quelle application appelle.

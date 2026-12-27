# Moteurs du poste (H-33)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-27  
> **But** : Établir quels moteurs Ollama tournent sur le poste, avec quels modèles, sur quel port et pour quelle application.

Relevé du 27 décembre 2026, en lecture seule, sans inférence. Point de départ de la [bascule vers un seul moteur](../../../openspec/changes/moteur-unique/tasks.md).

| Moteur | Version | Modèles listés | Port publié | Application appelante |
| --- | --- | --- | --- | --- |
| Ollama natif Windows | 0.40.26 | `nomic-embed-text:latest`, `granite4:7b-a1b-h`, `jarvis-alfred` 0.1.1 à 0.1.4, `jarvis-brainiac:0.1.0`, `gemma3:12b`, `qwen3:8b`, `qwen3:1.7b`, `deepseek-r1:8b`, `bge-m3`, `embeddinggemma`, `qwen3-embedding:0.6b` | `127.0.0.1:11434` | Non déterminé |
| Conteneur `argos-v2-ollama-1` | 0.40.21 | `qwen2.5:1.5b` | aucun | ARGOS, par son projet Compose |
| Conteneur `minos-mcp-prod-minos-ollama-1` | 0.40.13 | `nomic-embed-text:latest` | aucun | MINOS, par son projet Compose |
| Conteneur `jarvis-user-prod-synology-ollama` | 0.31.2, image sans étiquette de version | `nomic-embed-text:latest`, `qwen3-vl:4b`, `qwen3-vl:4b-instruct`, `granite3.2-vision` | `127.0.0.1:21435` | JARVIS, par son projet Compose |

- **Quatre moteurs**, aucun modèle chargé au moment du relevé.
- **Cloud** : le moteur natif déclare `cloud.disabled=false`. La passerelle lui refuserait toute demande.
- **`nomic-embed-text:latest`** : même condensé `0a109f422b47` sur les trois moteurs qui le portent.
- **`jarvis-alfred:0.1.3`** : condensé `3d1c5b9fdd76`, sur le moteur natif seulement.
- **Dossier de modèles** : la variable `OLLAMA_MODELS` du terminal désigne un autre dossier que celui du moteur natif. Seul celui du moteur natif réunit les trois modèles du [profil de référence](rapport.md).

## Méthode

- **Moteur natif** : `GET /api/version`, `/api/status`, `/api/tags` et `/api/ps` ; liste des processus `ollama.exe`.
- **Conteneurs** : `docker ps`, `docker inspect --format` limité à l'image et aux ports, `ollama --version`, `ollama list` et `ollama ps` dans chaque conteneur.

## Limites

- **Application appelante** : déduite du projet Compose et du port, pas d'un appel observé. Aucun compteur n'est lu.
- **Moteur arrêté ou situé sur un autre poste** : non relevé.

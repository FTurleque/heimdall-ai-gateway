# Licences relevées

Relevé du 13 décembre 2026, à partir des paquets installés et des métadonnées Ollama. Ce n'est pas un avis juridique. HEIMDALL est sous « tous droits réservés » : [LICENSE](../../../LICENSE).

## Candidats

| Composant | Version | Licence du code | Dépendances à signaler | Fonctions hors de l'édition testée |
| --- | --- | --- | --- | --- |
| [Ollama](https://github.com/ollama/ollama/blob/main/LICENSE) | 0.40.22 | MIT | — | Modèles cloud, désactivés |
| [LiteLLM Proxy](https://github.com/BerriAI/litellm/blob/main/LICENSE) | 1.108.26 | MIT hors `enterprise/` | `litellm-enterprise`, **propriétaire**, installé par l'extra `proxy` ; `psycopg` en LGPL-3.0 | Fonctions Enterprise ; clés virtuelles et budgets, qui exigent une base |
| [Portkey Gateway](https://github.com/Portkey-AI/gateway/blob/main/LICENSE) | 1.15.2 | MIT | Permissives (MIT, Apache-2.0, ISC, BSD) | Clés, quotas et journaux de l'offre hébergée |
| [Quarkus](https://github.com/quarkusio/quarkus/blob/main/LICENSE) | 3.33.5 | Apache-2.0 | Inventaire : `mvn package -Psbom` | — |

Avant de redistribuer LiteLLM, faire vérifier les conditions de `litellm-enterprise`. Le banc n'active aucune de ses fonctions.

## Poids présents sur le poste

Le poste a deux dossiers de modèles : celui désigné par `OLLAMA_MODELS`, lu par le banc et décrit dans le manifeste, et celui de l'instance personnelle. Ce tableau couvre les deux.

| Modèle | Licence déclarée | Usage dans M0 |
| --- | --- | --- |
| `granite4:7b-a1b-h` | Apache-2.0 | Modèle mesuré |
| `qwen3:8b`, `qwen3:1.7b` | Apache-2.0 | Aucun |
| `bge-m3`, `deepseek-r1:8b` | MIT | Aucun |
| `gemma3:12b`, `embeddinggemma` | Conditions d'utilisation Gemma | Aucun |
| `llama3.1:8b`, `qwen3-embedding:0.6b` | Non déclarée dans les métadonnées locales | Aucun |
| `jarvis-alfred:0.1.0`, `jarvis-alfred:0.1.1` | Modèles locaux, licence non relevée | Aucun |

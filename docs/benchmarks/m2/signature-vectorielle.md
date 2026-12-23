# Signature vectorielle : comparaison entre versions d'Ollama

Mesure du 14 décembre 2026 pour la tâche 1.2 du changement `contrat-vectoriel` (H-12). Question posée : à modèle égal, deux versions d'Ollama rendent-elles des vecteurs comparables ? Données : [`signature-vectorielle.json`](signature-vectorielle.json), avec le cosinus et le nombre de jetons de chaque texte.

## Conclusion

- **0.32.0 et 0.40.21** rendent des espaces compatibles pour les quatre modèles : similarité cosinus d'au moins 0,99937 pour chaque texte, un écart du même ordre qu'entre GPU et processeur.
- **0.12.6** produit un autre espace que les deux suivantes pour trois modèles sur quatre, avec des similarités qui descendent à 0,36.
- **Rien ne signale ce changement** dans les identifiants du modèle : condensé des poids, condensé du manifeste, dimension et normalisation sont identiques sur les trois versions. Seule la version du moteur diffère.

Une signature limitée au modèle, à la dimension, à la normalisation et à la préparation déclare donc compatibles deux espaces qui ne le sont pas. La composition retenue est dans la [conception](../../../openspec/changes/archive/2026-12-23-contrat-vectoriel/design.md).

## Protocole

| Élément | Valeur |
| --- | --- |
| Versions | images `ollama/ollama` 0.12.6 (`a61a8fd395db`), 0.32.0 (`57f573b47f1f`), 0.40.21 (`8079c3b9ed3c`), déjà présentes |
| Matériel | Docker sous Windows ; RTX 3060 12 Gio (pilote 610.88), puis processeur Ryzen 7 5700G |
| Corpus | 22 textes synthétiques : les 12 articles du [banc](../README.md) et les 10 cas limites de [`corpus.json`](corpus.json) |
| Isolation | un conteneur éphémère par version, sans réseau ; modèles montés en lecture seule puis copiés dans le conteneur, supprimé ensuite |
| Appel | `POST /api/embed`, `truncate=false` |
| Répétition | par version et par matériel : lot, lot répété, textes un à un, puis lot après redémarrage du moteur |

| Modèle | Manifeste | Dimension | Quantification | Licence dans le manifeste |
| --- | --- | --- | --- | --- |
| `nomic-embed-text:latest` | `0a109f422b47` | 768 | F16 | Apache 2.0 |
| `bge-m3:latest` | `790764642607` | 1 024 | F16 | MIT |
| `embeddinggemma:latest` | `85462619ee72` | 768 | BF16 | Gemma Terms of Use |
| `qwen3-embedding:0.6b` | `ac6da0dfba84` | 1 024 | Q8_0 | absente |

Reproduire, avec Docker, un GPU NVIDIA, les trois images et les quatre modèles déjà présents :

```powershell
node docs/benchmarks/m2/comparer.mjs --work=<dossier vide> --source=<dossier de modèles Ollama> --source=<volume Docker de modèles>
```

Le script ne télécharge rien (`--pull never`, aucun réseau) et n'écrit ni dans les dossiers ni dans les volumes de modèles.

## Résultats

### Entre versions, à matériel égal

Cosinus : le plus bas des 22 textes, GPU et CPU confondus. Voisin changé : nombre de textes dont le premier voisin change quand la requête vient de la seconde version et l'index de la première.

| Modèle | 0.12.6 contre 0.32.0 et 0.40.21 | Voisin changé | 0.32.0 contre 0.40.21 | Voisin changé |
| --- | --- | --- | --- | --- |
| `nomic-embed-text` | 0,5687 | jusqu'à 7 sur 22 | 0,999995 | 0 |
| `bge-m3` | 0,3630 | jusqu'à 4 sur 22 | 0,999983 | 0 |
| `embeddinggemma` | 0,3737 | jusqu'à 15 sur 22 | 0,999781 | 0 |
| `qwen3-embedding:0.6b` | 0,999322 | jusqu'à 2 sur 22 | 0,999379 | jusqu'à 2 sur 22 |

Les textes touchés par la rupture entre 0.12.6 et 0.40.21 :

| Modèle | Textes dont le cosinus passe sous 0,999 |
| --- | --- |
| `nomic-embed-text` | les 8 articles de plus de 500 jetons et le texte en NFD |
| `bge-m3` | les 4 articles les plus longs, environ 1 300 jetons |
| `embeddinggemma` | les 22 textes |
| `qwen3-embedding:0.6b` | aucun |

Sur `nomic-embed-text` et `bge-m3`, des textes courts en NFC donnent un cosinus de 1,000 : un contrôle limité à eux conclurait à tort à la compatibilité. La cause de l'écart n'est pas établie.

### À version égale

| Comparaison | Résultat |
| --- | --- |
| GPU contre CPU | cosinus d'au moins 0,99918 ; aucun vecteur identique bit à bit ; premier voisin changé jusqu'à 3 sur 22 pour `qwen3-embedding` |
| Répétition, redémarrage, lot contre texte seul | identiques bit à bit, sauf `qwen3-embedding` sur 0.32.0 avec GPU : de 18 à 21 vecteurs identiques sur 22, cosinus d'au moins 0,99974 |
| Deux textes identiques dans un lot | même vecteur dans les 24 passages |
| Norme | entre 0,999999 et 1,000001 ; toutes les valeurs finies |

Le premier voisin change entre GPU et CPU à version égale quand deux documents sont presque à égalité : il ne sert pas de critère de compatibilité.

### Longueur et erreurs

| Modèle | Limite appliquée, 0.12.6 | Limite appliquée, 0.32.0 et 0.40.21 |
| --- | --- | --- |
| `nomic-embed-text` | 2 048 jetons | 2 048 jetons |
| `bge-m3` | 4 096 jetons | 2 048 jetons |
| `embeddinggemma` | 2 048 jetons | 2 048 jetons |
| `qwen3-embedding:0.6b` | 4 096 jetons | 4 096 jetons |

- Les trois versions refusent un texte trop long quand `truncate=false`, et le tronquent sans le signaler quand `truncate=true`.
- La réponse ne dit pas quel texte du lot dépasse.
- Le refus n'a pas de forme stable : « input exceeds maximum context length » sur 0.12.6, « the input length exceeds the context length » ensuite ; statut 400, sauf 413 pour `bge-m3` sur 0.40.21 avec un texte de 3 360 jetons.
- La longueur de contexte annoncée par `/api/ps` (8 192 pour `nomic-embed-text` sur 0.12.6, 4 096 pour `bge-m3`) n'est pas la limite appliquée.
- Une chaîne vide rend un vecteur ou une erreur 500 selon le modèle et la version.

### Sensibilité à la préparation du texte

Cosinus entre deux écritures du même texte, sur 0.40.21 :

| Modèle | NFC contre NFD | Avec ou sans espaces autour | LF contre CRLF |
| --- | --- | --- | --- |
| `nomic-embed-text` | 1,00 | 1,00 | 1,00 |
| `bge-m3` | 1,00 | 1,00 | 1,00 |
| `embeddinggemma` | 0,57 | 0,94 | 0,91 |
| `qwen3-embedding:0.6b` | 0,76 | 0,98 | 0,97 |

Une application doit préparer documents et requêtes de la même façon.

## Critère pour des vecteurs témoins

Le bruit observé à version égale reste à 0,99918 ou plus. Les ruptures observées vont de 0,36 à 0,80. Le seuil retenu est un cosinus d'au moins **0,999 pour chaque texte témoin**, à matériel égal, avec des témoins qui comprennent des textes proches de la limite de contexte et un texte en NFD.

## Non déterminé

- Ollama 0.40.22 installé sous Windows : non comparé, ni aux images, ni à lui-même sur un autre matériel.
- Autres GPU, processeurs ARM, NAS.
- Effet sur la pertinence d'une recherche : 22 textes, aucune requête annotée.
- Version du moteur qui a construit les index de MINOS et de JARVIS : leur contenu n'est pas lu.

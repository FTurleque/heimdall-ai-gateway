# Compatibilité des vecteurs entre les moteurs de MINOS, de JARVIS et la version de référence

> **Version** : 0.1.0  
> **LastUpdate** : 2026-12-18  
> **But** : Établir si les versions d'Ollama en service chez MINOS (0.40.13) et chez JARVIS (0.31.2) rendent, pour `nomic-embed-text:latest`, des vecteurs compatibles avec la version de référence de HEIMDALL (0.40.21), c'est-à-dire si l'on peut harmoniser les moteurs sans reconstruire les index.

## Conclusion

**On peut aligner MINOS (0.40.13) et JARVIS (0.31.2) sur 0.40.21 sans reconstruire l'index de `nomic-embed-text`.** Sur les 22 textes du corpus, la similarité cosinus avec la 0.40.21 reste d'au moins 0,999995 sur GPU et d'au moins 0,999999 sur processeur, pour 0.40.13 comme pour 0.31.2, soit un écart plus petit que celui qui sépare le GPU du processeur à version égale (0,999982).

| Couple (version contre référence 0.40.21) | Verdict |
| --- | --- |
| 0.40.13 (MINOS) | compatible, GPU et processeur |
| 0.31.2 (JARVIS) | compatible, GPU et processeur |

Portée : `nomic-embed-text:latest` seul, manifeste `0a109f422b47`, un seul matériel (RTX 3060 et Ryzen 7 5700G), 22 textes synthétiques. Les autres modèles, les index eux-mêmes et la pertinence d'une recherche ne sont pas couverts (section « Non déterminé »). Le critère est celui de la [conception](../../../openspec/changes/archive/2026-12-23-contrat-vectoriel/design.md) (D7) : au moins 0,999 pour chaque texte, à matériel égal. La décision d'aligner et d'inscrire ces versions dans la politique de [DATA-001](../../architecture/adr/DATA-001-compatibilite-vectorielle.md) (proposé) revient au propriétaire.

## Protocole

| Élément | Valeur |
| --- | --- |
| Horodatage | 18 décembre 2026, 21:45 à 21:53 UTC (rapport brut : `2026-12-18T21:53:01Z`) |
| Méthode | celle de la [comparaison du 14 décembre](signature-vectorielle.md), script [`comparer.mjs`](comparer.mjs) : un conteneur éphémère par version, sans réseau, modèles montés en lecture seule puis copiés, `POST /api/embed` avec `truncate=false` |
| Passes | par version et par matériel : lot, lot répété, textes un à un, lot après redémarrage du moteur |
| Corpus | 22 textes synthétiques (12 articles du [banc](../README.md), dont le plus long compte 1 752 jetons, et 10 cas limites de [`corpus.json`](corpus.json), dont un texte en NFD) ; empreinte du corpus `9f988e9c8d71…` |
| Matériel | GPU NVIDIA GeForce RTX 3060 12 Gio (pilote 610.88), puis processeur Ryzen 7 5700G (`CUDA_VISIBLE_DEVICES=-1`) ; un GPU n'est jamais comparé à un processeur |
| Outils | Node v24.18.0 ; Docker, images déjà présentes (`--pull never`) |
| Modèle | `nomic-embed-text:latest`, manifeste `0a109f422b47e3a3…`, poids `sha256-970aa74c0a90…`, F16, 768 dimensions, lu depuis un volume Docker de modèles en lecture seule |
| Écriture | `benchmarks/work/` (ignoré par Git) ; aucun conteneur, volume ni moteur des applications n'a été touché |

| Image | Identifiant | Version lue par `ollama --version` et `/api/version` | Rôle |
| --- | --- | --- | --- |
| `ollama/ollama:0.40.21` | `8079c3b9ed3c` | 0.40.21 | référence de HEIMDALL |
| `ollama/ollama:<none>` | `b2f0122c476b` | 0.40.13 | moteur de MINOS |
| `ollama/ollama:latest` | `509fdf54e23b` | 0.31.2 | moteur de JARVIS |

Les étiquettes ne servent pas de preuve : la version est celle que chaque moteur déclare.

Rejouer, avec Docker, un GPU NVIDIA, les trois images et le volume de modèles déjà présents (`<volume>` : volume Docker contenant `nomic-embed-text:latest`) :

```powershell
node docs/benchmarks/m2/comparer.mjs --work=benchmarks/work/compat-versions --source=<volume> `
  --version=0.40.21 --version=0.40.13 --version=0.31.2 `
  --image=0.40.21=sha256:8079c3b9ed3c128e1eb2f5f59157f5ad895b7050eb8a9fcd4c06f496b282c3fd `
  --image=0.40.13=sha256:b2f0122c476bc9fe7ce679d8bb4bd555351e25e2554eefb156f61cb0a89cf429 `
  --image=0.31.2=sha256:509fdf54e23bd50d87af646cb51c0a7a203d6a83cc4d6695b3b08c5be1c62c0a `
  --model=nomic-embed-text:latest --container=heimdall-compat-run `
  --out=docs/benchmarks/m2/compatibilite-versions-minos-jarvis.json
node docs/benchmarks/m2/conclure-compatibilite.mjs `
  --in=docs/benchmarks/m2/compatibilite-versions-minos-jarvis.json `
  --out=docs/benchmarks/m2/compatibilite-versions-minos-jarvis-statuts.json
```

Données : [`compatibilite-versions-minos-jarvis.json`](compatibilite-versions-minos-jarvis.json) (rapport brut du script : cosinus par texte, empreintes des vecteurs, aucun vecteur) et [`compatibilite-versions-minos-jarvis-statuts.json`](compatibilite-versions-minos-jarvis-statuts.json) (verdict par couple et par matériel, produit par [`conclure-compatibilite.mjs`](conclure-compatibilite.mjs)). Empreinte SHA-256 du rapport brut : `7664dedb3714…`.

## Résultats par couple, à matériel égal

Cosinus de chaque version contre la 0.40.21, sur les 22 textes. Seuil : 0,999.

| Couple | Matériel | Cosinus minimum | Cosinus moyen | Cosinus maximum | Textes sous 0,999 | Vecteurs identiques bit à bit | Écart absolu maximal | Premier voisin changé | Verdict |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0.40.13 contre 0.40.21 | GPU | 0,999995 | 0,999998 | 1,000000 | 0 sur 22 | 0 | 0,000458 | 0 sur 22 | compatible |
| 0.40.13 contre 0.40.21 | processeur | 0,999999 | 1,000000 | 1,000000 | 0 sur 22 | 0 | 0,000166 | 0 sur 22 | compatible |
| 0.31.2 contre 0.40.21 | GPU | 0,999995 | 0,999998 | 1,000000 | 0 sur 22 | 0 | 0,000458 | 0 sur 22 | compatible |
| 0.31.2 contre 0.40.21 | processeur | 0,999999 | 1,000000 | 1,000000 | 0 sur 22 | 0 | 0,000163 | 0 sur 22 | compatible |

Pour mémoire, entre 0.40.13 et 0.31.2 (hors question posée) : cosinus minimum 0,999998 sur GPU (15 vecteurs identiques sur 22) et 1,000000 sur processeur (12 sur 22).

Identité du modèle, relevée sur chacune des trois versions, GPU et processeur : condensé du manifeste, condensé des poids, quantification F16, gabarit, contexte (2 048) et dimension (768) identiques ; normes entre 0,999999 et 1,000001, toutes les valeurs finies. La version déclarée par chaque moteur est celle attendue.

### Contrôles à version égale

| Contrôle | Résultat, les trois versions, GPU et processeur |
| --- | --- |
| Lot contre lot répété | 22 vecteurs identiques sur 22 |
| Lot contre lot après redémarrage | 22 identiques sur 22 |
| Lot contre texte seul | 22 identiques sur 22 |
| Deux textes identiques dans un lot | même vecteur |
| GPU contre processeur | cosinus minimum 0,999982 (0.40.21), 0,999983 (0.40.13), 0,999983 (0.31.2) ; aucun vecteur identique |
| Textes trop longs, chaîne vide | mêmes statuts HTTP sur les trois versions (400 hors contexte avec `truncate=false`, 200 avec troncature, 200 pour la chaîne vide) |

Le bruit entre GPU et processeur (0,999982) est plus grand que l'écart entre versions à matériel égal : les trois versions se comportent comme un même espace vectoriel.

## Écarts et limites

- Aucun échec ni délai dépassé : toutes les requêtes du lot ont reçu une réponse exploitable sur les 12 passes (trois versions, deux matériels, deux séries).
- Les vecteurs ne sont pas identiques bit à bit entre versions : une comparaison d'égalité stricte échouerait, le seuil de 0,999 est le critère de la conception.
- Le modèle est lu depuis un seul volume de modèles ; l'ancienne disposition `registry.ollama.ai` du volume de production de MINOS n'est pas utilisée.

## Non déterminé

- `bge-m3` : absent du volume de modèles utilisé, donc non mesuré. Le [relevé de partage](releve-partage.md) (section 3) ne cite que `nomic-embed-text` pour MINOS et JARVIS.
- Autres modèles, autres GPU, processeurs ARM, NAS : non mesurés.
- Version du moteur qui a construit les index de MINOS et de JARVIS : leur contenu n'est pas lu ([relevé de partage](releve-partage.md), section 4). Si un index a été construit par une version plus ancienne que celles mesurées ici, la présente mesure ne dit rien de lui.
- Effet sur la pertinence d'une recherche : 22 textes, aucune requête annotée ; le premier voisin ne change pour aucun texte.
- Versions du moteur entre 0.31.2 et 0.40.13, ou postérieures à 0.40.21 : non mesurées. L'image de JARVIS n'est pas épinglée : sa version change au prochain téléchargement.
- Comportement de MINOS et de JARVIS eux-mêmes (préparation du texte, découpage, bibliothèque cliente) : seul le moteur est comparé.

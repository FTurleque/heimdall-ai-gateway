# Politique vectorielle tirée d'un manifeste (H-36)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-27  
> **But** : Vérifier que la clé du modèle et un manifeste du même modèle donnent la même signature, et qu'un écart avec le profil est refusé.

Changement [`vecteurs-par-profil`](../../../openspec/changes/archive/2026-12-27-vecteurs-par-profil/proposal.md), décision [ARCH-013](../../architecture/adr/ARCH-013-profil-de-vecteurs.md). Réglage : [exploitation](../../etude/exploitation.md#profil-dembeddings). Données, sans texte ni vecteur : [`vecteurs-reel.json`](vecteurs-reel.json), [`vecteurs-reel-sans-chargement.json`](vecteurs-reel-sans-chargement.json), [`vecteurs-simule.json`](vecteurs-simule.json).

**Conclusion**

- **Même signature** : la clé et le manifeste rendent le même `signature.id` sur Ollama, et des vecteurs identiques.
- **Condensé faux ou moteur trop ancien** : 503, aucune inférence. **Autre dimension** : 502, aucun vecteur.
- **Moteur neuf** : le modèle met 58,7 s à se charger. Sous l'échéance de 30 s, aucune demande n'aboutit tant qu'il n'est pas chargé hors de la passerelle ([mesure](#premier-chargement)).

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h36.mjs
node benchmarks/h36.mjs reel                        # OLLAMA_MODELS : dossier qui contient nomic-embed-text
```

- **Lot** : quatre textes synthétiques, dont deux identiques. Une première demande est publiée sans être jugée, puis trois sont jugées.
- **Passerelles** : une par essai, l'une après l'autre. Seule change la politique vectorielle. L'empreinte du jar est dans les données.
- **Manifeste** : synthétique, `essai-vecteurs@0.0.0`, statut `experimental`, écrit dans `benchmarks/work/`, ignoré par Git. Son condensé est celui que le moteur annonce.
- **Moteur** : Ollama 0.40.26 lancé par le banc sur `127.0.0.1:11500`, cloud désactivé, sans élagage.
- **Modèle** : `nomic-embed-text:latest`, condensé `0a109f422b47…`, celui de l'[essai des vecteurs](../m2/essai-reel-vecteurs.md). 768 dimensions déclarées.
- **Relais** : en boucle locale, il compte les appels à `/api/embed`.
- **Poste** : Windows, GeForce RTX 3060 de 12 Gio, 0,8 Gio pris par d'autres programmes. Durées indicatives.

## Ollama

| Politique | Réponses jugées | Appels à `/api/embed`, première demande comprise | État `vectors` | Cause au journal |
| --- | --- | --- | --- | --- |
| Clé du modèle | 3 × 200 | 4 | `ready` | — |
| Manifeste conforme | 3 × 200 | 4 | `ready` | — |
| Condensé faux | 3 × 503 `UNAVAILABLE` | 0 | `unavailable` | `ANOTHER_DIGEST`, une ligne |
| Version minimale `999.0.0` | 3 × 503 `UNAVAILABLE` | 0 | `unavailable` | `ENGINE_TOO_OLD`, une ligne |
| 769 dimensions déclarées | 3 × 502 `BAD_RESPONSE` | 4 | `ready` | — |

`signature.id` des six réponses 200 jugées : `sha256:7e0e78a299f241431b5b1319a3a4cd61bcfee6f2060ae36c46873a30db45fcd7`. Aucune réponse ne porte `Heimdall-Profile`.

## Premier chargement

| Relevé | Chargement hors de la passerelle | Demandes par la clé | Demandes par le manifeste |
| --- | --- | --- | --- |
| [Sans chargement préalable](vecteurs-reel-sans-chargement.json) | — | 4 × 504 `TIMEOUT` | 4 × 504 `TIMEOUT` |
| [Avec chargement préalable](vecteurs-reel.json) | 58,7 s | 504, puis 200 en 8,2, 2,7 et 1,2 s | 200 en 0,5 à 0,8 s |

- **Cause des 504** : le moteur abandonne le chargement quand la passerelle coupe l'appel à 30 s, et le reprend à zéro à la demande suivante. Son journal le note à chaque demande.
- **504 après le chargement** : la première demande de la passerelle expire encore. Cause `Non déterminé`.
- **Portée** : la clé et le manifeste sont touchés de la même façon. Le risque est suivi par [R-15](../../architecture/risks/register.md#r-15).
- **Durées** : la clé est essayée en premier, sur un moteur à peine chargé. Elles ne comparent pas les deux politiques.

## Moteur simulé

Les cinq essais donnent les mêmes statuts, sans aucun écart. Un sixième remplace le modèle pendant qu'une passerelle tourne :

| État du moteur | Réponse | Appels à `/api/embed` | État `vectors` |
| --- | --- | --- | --- |
| Modèle remplacé sous le même nom | 503 | 0 | `unavailable` |
| Modèle rétabli, sans redémarrage | 200 | 1 | `ready` |

## Limites

- **Manifeste publié par Watchtower** : indéterminé, aucun n'est publié pour ce type ([relevé](../../etude/integration.md#profil-dembeddings)).
- **Ancienne version d'Ollama** : le refus est provoqué par une version minimale fictive, pas par un moteur plus ancien.
- **Modèle remplacé dans un moteur réel** : non essayé. Le condensé faux est dans le manifeste.
- **Qualité des vecteurs et index réel** : non jugés.

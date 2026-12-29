# Compte des jetons d'une instruction par Ollama (H-43)

> **Version** : 1.1.2  
> **LastUpdate** : 2026-12-28  
> **But** : Établir ce que vaut le compte de jetons rapporté par Ollama quand l'instruction est en cache et quand elle dépasse le contexte, puis ce que la passerelle en fait.

Changement [`compte-des-jetons`](../../../openspec/changes/archive/2026-12-26-compte-des-jetons/proposal.md), tâches 1.2 et 4.1. Données : [`comptes.json`](comptes.json) et [`reel.json`](reel.json) (codes, comptes et durées seulement).

**Conclusion** : le compte est entier quand l'instruction est en cache. Il ne l'est pas quand elle dépasse le contexte : Ollama la tronque, répond 200 et rapporte environ la moitié du contexte. Avec `truncate: false`, il refuse par 400 au lieu de tronquer. Par la passerelle, un usage servi par Brainiac dans un contexte de 8 192 accepte jusqu'à 4 917 octets de texte une fois l'instruction comptée.

## Méthode

```powershell
node benchmarks/h43.mjs comptes <manifeste>            # OLLAMA_MODELS : dossier du runtime
node benchmarks/h43.mjs reel <manifeste>               # par la passerelle
```

- **Moteur** : Ollama 0.40.25 lancé par le banc sur `127.0.0.1:11500`, cloud désactivé, sans la passerelle pour `comptes`. L'Ollama du poste sert d'autres demandes pendant l'essai : les durées n'ont pas valeur de mesure.
- **Runtime** : `jarvis-brainiac:0.1.0` du poste, condensé `26c771e715cc`. Ce n'est pas celui que déclare son manifeste (`460cdfccc958`).
- **Demandes** : `/api/chat`, texte fixe de deux octets ou textes synthétiques du corpus, sortie limitée à un jeton sauf dans les demandes « sans option ».
- **Dépassement** : le moteur relève à 2 048 un contexte plus petit, et l'instruction de Brainiac tient dans 2 048 jetons. Un message `system` synthétique la remplace donc.

## Instruction en cache

| Demande | Octets du texte | Jetons rapportés |
| --- | --- | --- |
| Texte fixe, modèle chargé par cette demande | 2 | 1 675 |
| Texte fixe répété, puis après un autre texte | 2 | 1 675 |
| Texte fixe sans aucune option | 2 | 1 675 |
| Premier texte du corpus | 222 | 1 726 |
| Second texte du corpus, puis répété | 186 | 1 720 |

L'instruction de Brainiac fait 8 066 octets : le moteur en compte près de cinq fois moins de jetons.

## Instruction plus longue que le contexte

| Contexte chargé | Jetons réels | Par défaut | Avec `truncate: false` |
| --- | --- | --- | --- |
| 2 048 | 1 017 | 200, 1 017 jetons | 200, 1 017 jetons |
| 2 048 | 3 017 | 200, **1 027 jetons** | 400 |
| 2 048 | 8 017 | 200, **1 027 jetons** | 400 |
| 4 096 | 1 017 | 200, 1 017 jetons | 200, 1 017 jetons |
| 4 096 | 3 017 | 200, 3 017 jetons | 200, 3 017 jetons |
| 4 096 | 8 017 | 200, **2 051 jetons** | 400 |

Les jetons réels viennent du journal du moteur pour les demandes tronquées. La réponse HTTP ne signale pas la troncature. Un compte tronqué paraît laisser la moitié du contexte libre : la passerelle accepterait des demandes sur une instruction coupée.

## Par la passerelle

Manifeste d'essai : contexte de 8 192 et sortie de 1 536 du manifeste publié, statut `experimental` au lieu de `design`, condensé du runtime du poste. L'échéance de 240 s et la longueur de 8 000 points de code ne valent que pour l'essai.

| Relevé | Usage sur le profil des résumés | Usage sur un autre profil du même runtime |
| --- | --- | --- |
| Jetons comptés | 1 675 | 1 675 |
| Réponses 503 avant la mesure | 0 : l'échauffement a déjà fait mesurer | 1 |
| Texte de 222 octets, après la mesure | 200 | 200 |
| Texte de 4 917 octets, borne exacte | 200 | 200 |
| Texte de 4 918 octets | 422 `CONTEXT_LIMIT` | 422 `CONTEXT_LIMIT` |

La borne : 8 192 − 1 536 de sortie − 64 de gabarit − 1 675 d'instruction. Sans compte, les 8 066 octets de l'instruction ne laissent aucune place. La demande qui suit la mesure du second profil l'attend dans sa file. Cette mesure a paru durer environ 10 s, modèle déjà chargé : aucun fichier de données ne porte cette durée, elle est donc **indéterminée**. L'Ollama du poste occupe la carte graphique pendant l'essai : les durées n'ont pas valeur de mesure.

## Indéterminé

- Le runtime que Watchtower a qualifié, absent de ce poste.
- Une instruction intégrée au runtime, et non envoyée en message `system`, qui dépasse le contexte.
- L'effet de `truncate: false` sur une autre version d'Ollama, dont la version minimale 0.31.2 du manifeste.

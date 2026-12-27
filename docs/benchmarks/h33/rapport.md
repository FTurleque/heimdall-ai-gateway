# Profil de référence partagé (H-33)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-27  
> **But** : Mesurer un seul moteur partagé par trois clients : droits, profil commun, charge et changements de modèle.

Changement [`profil-de-reference`](../../../openspec/changes/archive/2026-12-27-profil-de-reference/proposal.md), exigences MOT-02, MOT-06 et MOT-07. Réglage : [exploitation](../../etude/exploitation.md#clients-du-profil-de-référence). Moteurs présents : [relevé](releve-moteurs.md).

**Conclusion**

- **Droits et profil partagé** : conformes. Quatre opérations interdites donnent 403 sans inférence ; deux applications sont servies par le même `alfred@0.1.3`.
- **Charge commune** : le poste ne la tient pas. Avec un modèle chargé au plus, 15 demandes sur 90 sont servies en trois minutes ; avec trois, 26 sur 93.
- **Échéance de 30 s** : dépassée quand les poids ne sont pas dans le cache du disque, et parfois à chaud. Une demande peut alors échouer sans fin.
- **Accès direct** : un conteneur atteint le moteur natif sans jeton ([R-19](../../architecture/risks/register.md#r-19)).
- **Ollama 0.40.26 contre 0.40.21** : le seuil de 0,999 est atteint pour les 22 textes témoins, sur carte et sur processeur. La mesure ne vaut pas déclaration : la décision du propriétaire est dans [R-11](../../architecture/risks/register.md#r-11).

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h33.mjs                             # moteur simulé
node benchmarks/h33.mjs reel <manifeste>            # OLLAMA_MODELS : dossier qui réunit les trois modèles
node benchmarks/h33.mjs versions
```

- **Clients** : `argos` (résumé, génération), `minos` (vecteurs), `jarvis` (vecteurs, génération). Jetons fictifs, textes synthétiques.
- **Modèles** : `granite4:7b-a1b-h` pour les résumés, `nomic-embed-text:latest` pour les vecteurs, `jarvis-alfred:0.1.3` pour la génération, condensé `3d1c5b9fdd76`, conforme à son manifeste.
- **Moteur** : Ollama 0.40.26 lancé par le banc sur `127.0.0.1:11500`, cloud désactivé, sans élagage, une demande à la fois.
- **Deux réglages** : un modèle chargé au plus, celui du [profil documenté](../../etude/exploitation.md#windows-natif--profil-de-référence), puis trois.
- **Poste partagé** : Windows, GeForce RTX 3060 de 12 Gio. Les conteneurs d'ARGOS, de MINOS, de JARVIS et de NEXUS, dont trois Ollama, tournent pendant les mesures. Durées indicatives.

| Relevé | Rôle | Carte occupée avant : un modèle, puis trois |
| --- | --- | --- |
| [`reference-reel-moteur-froid.json`](reference-reel-moteur-froid.json) | Première série : poids lus sur le disque | 803 puis 786 Mio sur 12 288 |
| [`reference-reel.json`](reference-reel.json) | Seconde série : poids déjà lus dans la journée | 786 puis 776 Mio |
| [`reference-simule.json`](reference-simule.json) | Moteur simulé, statuts seulement | — |
| [`vecteurs-versions.json`](vecteurs-versions.json) | Comparaison des deux versions | 770 Mio |

La première série sort en écart, `profil_partage` : jugée sur un profil non chargé, une des deux demandes simultanées reçoit 429. Le banc publie depuis cette paire sans la juger, charge le profil, puis juge une seconde paire. Le critère de la seconde série diffère donc de celui de la première.

## Droits

MOT-02, seconde série ; la première donne les mêmes statuts.

| Client | Opérations permises | Opérations interdites essayées |
| --- | --- | --- |
| `argos` | Résumé 200, génération 200 | Vecteurs 403 |
| `minos` | Vecteurs 200 | Résumé 403, génération 403 |
| `jarvis` | Vecteurs 200, génération 200 | Résumé 403 |

Les 403 portent `FORBIDDEN`. Les compteurs de la passerelle relèvent zéro inférence.

## Profil partagé

MOT-06, seconde série.

- **Profil non chargé, deux demandes en même temps** : `argos` 200 en 24,8 s, `jarvis` 429 `BUSY` après 10 s. Le chargement dure plus que l'attente permise. La première série fait de même, clients inversés.
- **Profil chargé** : `argos` 200 en 1,5 s, `jarvis` 200 en 2,7 s dont 1,5 s d'attente, tous deux par `alfred@0.1.3`.
- **Exemplaires** : le moteur en liste un à la version du manifeste. Trois autres versions d'Alfred sont présentes et ne servent pas.
- **Profil absent** : 503 `UNAVAILABLE`. Les demandes suivantes des trois clients reçoivent 200.

## Premier accès

Un modèle chargé au plus, sans chargement préalable.

| Demande par la passerelle | Première série | Seconde série |
| --- | --- | --- |
| Passerelle prête, échauffement compris | 196 s | 4,8 s |
| Vecteurs | 504, 504, puis 200 en 24,7 s | 200 en 4,0 s |
| Génération | 4 × 504, jamais servie | 200 en 17,2 s |
| Résumé | 200 en 9,9 s | 200 en 10,2 s |

- **Alfred, première série** : 135,9 s hors de la passerelle, dont 85,3 s de chargement. Une fois chargé ainsi, il est servi.
- **Cause** : le moteur abandonne le chargement quand la passerelle coupe à 30 s, et le reprend au début à la demande suivante. Son journal porte `aborting load` à chaque coupure ([R-16](../../architecture/risks/register.md#r-16)).

## Changements de modèle

MOT-07-S2, seconde série. Durée d'une demande directe au moteur ; entre parenthèses, la première série.

| Passage | À froid, un modèle | À froid, trois modèles | À chaud, un modèle |
| --- | --- | --- | --- |
| Résumé → vecteurs | 4,5 s (3,7) | 0,9 s (1,1) | 0,04 s |
| Vecteurs → génération | 19,5 s (14,2) | 9,7 s (11,8) | 0,4 s |
| Génération → résumé | 12,3 s (8,6) | 5,4 s (5,2) | 0,1 s |
| Résumé → génération | 17,1 s (13,9) | 8,4 s (10,9) | 0,5 s |
| Génération → vecteurs | 4,2 s (4,5) | 0,5 s (0,8) | 0,02 s |
| Vecteurs → résumé | 8,8 s (8,8) | 9,5 s (10,5) | 0,1 s |

| Modèle | Mémoire, toute sur la carte | Contexte |
| --- | --- | --- |
| Résumé | 4 350 Mio | 16 384 |
| Vecteurs | 309 Mio | 2 048 |
| Génération | 7 679 Mio | 8 192 |

- **Trois modèles ne tiennent pas ensemble** : même avec trois modèles permis, résumé et génération ne sont jamais chargés en même temps. Le modèle vectoriel reste avec l'un ou l'autre. Occupation maximale de la carte : 10 367 Mio.
- **Par la passerelle, à froid** : de 3,8 à 17,7 s avec un modèle, de 1,8 à 22,9 s avec trois. Aucune ne dépasse 30 s.
- **Par la passerelle, à chaud** : une génération dépasse l'échéance, 504 après 30,0 s. Dans la première série, trois générations à chaud durent de 26 à 28 s.
- **Cause des générations « à chaud » lentes** : la passerelle recharge le modèle des résumés toutes les 30 s, hors de la file. Le journal du moteur montre ce rechargement pendant ces demandes, et le modèle d'Alfred est évincé.

### Deux contextes

Un même modèle demandé avec 16 384 puis 8 192 est rechargé à chaque alternance : de 6,9 à 7,1 s avec un modèle, de 4,1 à 4,4 s avec trois. Au même contexte : 0,1 s.

## Charge commune

MOT-07-S1. Six connexions pendant 180 s, avec 1 s de pause : `argos` un résumé d'environ 2 000 caractères et une génération, `minos` deux fois des lots de 16 textes, `jarvis` un vecteur et une génération. Les trois modèles sont chargés une fois, hors de la passerelle, avant la mesure. Seconde série :

| Réglage, client | Demandes | Servies | `BUSY` | `TIMEOUT` | Attente médiane / max | Moteur médiane / max |
| --- | --- | --- | --- | --- | --- | --- |
| Un modèle, `argos` | 28 | 6 | 22 | 0 | 3,5 / 8,9 s | 16,5 / 17,6 s |
| Un modèle, `minos` | 35 | 6 | 29 | 0 | 4,1 / 7,9 s | 1,1 / 5,0 s |
| Un modèle, `jarvis` | 27 | 3 | 21 | 3 | 8,2 / 9,5 s | 5,2 / 6,6 s |
| Trois modèles, `argos` | 26 | 8 | 18 | 0 | 5,3 / 9,6 s | 14,3 / 21,6 s |
| Trois modèles, `minos` | 35 | 9 | 26 | 0 | 6,8 / 9,0 s | 1,5 / 3,1 s |
| Trois modèles, `jarvis` | 32 | 9 | 23 | 0 | 5,8 / 8,7 s | 1,2 / 15,5 s |

Attente et moteur ne portent que sur les demandes servies.

- **Première série** : 8 servies sur 88 avec un modèle, aucune pour `minos` ; 21 sur 94 avec trois.
- **Génération de `jarvis`, un modèle** : 11 demandes, aucune servie, dont 3 `TIMEOUT` à 30 s.
- **Refus** : presque tous `BUSY`, après 10 s d'attente. Aucun quota atteint. Les compteurs de la passerelle concordent avec le banc.
- **`/health/ready`** : 200 à 4 sondes sur 142 avec un modèle, 14 sur 140 avec trois. La sonde suit le modèle des résumés, évincé par les autres ([R-17](../../architecture/risks/register.md#r-17)).

## Accès depuis un conteneur

Conteneur éphémère `node:24.18.0-bookworm-slim`, déjà présent, supprimé ensuite. Adresse : `host.docker.internal`.

| Cible | Issue |
| --- | --- |
| Passerelle, sonde | Réussie, 200 |
| Passerelle, résumé sans jeton | Refusée, 401 |
| Moteur du banc, version | Réussie, 200 |
| Moteur du banc, inférence sans jeton | **Réussie, 200** |

Le moteur du banc n'écoute que sur `127.0.0.1:11500`. L'Ollama du poste écoute de même sur 11434 ; l'essai ne le vise pas. Aucun réglage de réseau ni de pare-feu n'est changé.

## Vecteurs selon la version

Même modèle, mêmes poids, même corps de demande de 22 textes synthétiques. Le système diffère : la 0.40.21 tourne dans son image Linux, sans réseau ; la 0.40.26 est native sous Windows. Seuil : 0,999, celui de la [mesure de signature](../m2/signature-vectorielle.md).

| Comparaison | Cosinus minimal | Vecteurs identiques | Écart maximal d'une composante |
| --- | --- | --- | --- |
| 0.40.26 contre 0.40.21, carte | 1 | 22 sur 22 | 0 |
| 0.40.26 contre 0.40.21, processeur | 1, arrondi à six décimales | 0 sur 22 | 0,000035 |
| 0.40.26, carte contre processeur | 0,999982 | 0 sur 22 | — |
| 0.40.26, répétée puis redémarrée | 1 | 22 sur 22 | — |

- **Par texte** : le cosinus de chacun des 22 textes est dans [`vecteurs-versions.json`](vecteurs-versions.json). Aucun n'est sous le seuil.
- **Processeur sous Windows** : `CUDA_VISIBLE_DEVICES=-1` ne suffit pas, Ollama atteint la carte par Vulkan. Le banc coupe aussi Vulkan et ne compare que si le moteur déclare zéro octet sur la carte.
- **Portée** : `nomic-embed-text` seul, sur ce poste. Les index existants ne sont pas relus.

## Limites

- **Applications réelles** : aucune n'est basculée. La charge est synthétique et continue ; elle ne représente pas un usage mesuré. `moteur-unique` la rejoue avec les applications.
- **Poste partagé** : les autres programmes ne sont ni arrêtés ni mesurés. L'écart entre les deux séries mêle le cache du disque et leur activité.
- **Une exécution par série** : aucune dispersion n'est établie.
- **Mémoire de la carte** : relevée à l'échelle du poste ; la mémoire par modèle est celle que déclare Ollama.
- **Qualité des sorties, autres profils, autres versions d'Ollama** : indéterminés.

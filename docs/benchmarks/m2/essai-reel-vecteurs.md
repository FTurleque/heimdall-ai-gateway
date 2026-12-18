# Essai de `POST /v1/vectors` sur Ollama réel

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-18  
> **But** : Consigner le premier essai de l'opération `POST /v1/vectors` de la passerelle contre de vrais moteurs Ollama, en boucle locale, sur le corpus synthétique : VEC-01 à VEC-05, T08 et la durée d'un lot maximal du changement `contrat-vectoriel` (H-12).

Mesure du 18 décembre 2026, de 20 h 27 à 21 h 28 (UTC). Données : [`essai-reel-vecteurs.json`](essai-reel-vecteurs.json) (statuts, compteurs, durées et empreintes : aucun texte, aucun vecteur, aucun jeton). Script : [`essai-reel.mjs`](essai-reel.mjs). Les mesures sur moteur simulé restent dans les tests du prototype et du banc ; ce document ne porte que des mesures **réelles**.

## Conclusion

| Sujet | Résultat | Preuve |
| --- | --- | --- |
| VEC-01, lot complet et ordonné | **Réussi** sur `nomic-embed-text` et `bge-m3` : lot de 22 textes, 200, 22 vecteurs, ordre et doublons conservés | [§ VEC-01](#vec-01-et-vec-02-lot-complet-et-contrôles-de-réponse) |
| VEC-02, refus d'un résultat incomplet | **Partiel** : les contrôles de réponse valide (nombre, dimension, finitude, norme) passent ; les refus (vecteur manquant, dimension, norme) ne se provoquent pas avec un moteur réel : **indéterminé** hors moteur simulé | idem |
| VEC-03 et T08, signature | **Réussi** pour la signature sur deux modèles réels et deux versions d'Ollama ; **indéterminé** pour « zéro écriture dans l'index, restauration vérifiée » : la passerelle n'écrit aucun index | [§ VEC-03](#vec-03-et-t08-signature-de-lespace) |
| VEC-04, dépassement réel du contexte | **Réussi** : 422 `CONTEXT_LIMIT` avec la bonne position, sur les deux modèles ; la limite réelle (2 048 jetons) tient sous la borne de 12 000 caractères du contrat | [§ VEC-04](#vec-04-dépassement-du-contexte) |
| VEC-05, isolation du client | **Réussi** : 14 refus attendus, aucun appel au moteur | [§ VEC-05](#vec-05-isolation-du-client) |
| Hypothèse « un lot maximal tient sous 30 s » | **Confirmée sur GPU** (au plus 6,6 s), **réfutée sur processeur seul** (61 s à 233 s hors passerelle, 504 à chaque passage) | [§ Durées](#durées-dun-lot) |
| Non-sortie réseau du moteur | **Indéterminé** (voir [Protocole](#protocole)) | |

## Protocole

| Élément | Valeur |
| --- | --- |
| Commande | `node docs/benchmarks/m2/essai-reel.mjs --nomic-volume=<volume Docker de modèles> --nomic-alt-volume=<second volume> --models-dir=<dossier de modèles Ollama>`, après `mvn -o -f prototypes/quarkus-gateway/pom.xml package -DskipTests` |
| Versions | Ollama 0.40.21 (image `8079c3b9ed3c`) et 0.32.0 (image `57f573b47f1f`), déjà présentes ; JDK 21.0.12.1 ; Maven 3.9.11 ; Node 24.18.0 ; Docker 29.9.3 |
| Passerelle | prototype `quarkus-gateway`, commit de départ `362ef16`, condensé du jar d'application `19e282ca5409…` ; `heimdall.vectors.reference-version` égale à la version du moteur, `equivalent-versions` vide sauf pour le contrôle de qualification |
| Clients | deux clients dans `config/application.properties` du dossier de travail du processus (`benchmarks/work/cwd/…`, ignoré par Git), jeton fictif : l'un avec l'opération `vectors`, l'autre avec `summary` seulement |
| Moteur | un conteneur éphémère par essai : `--pull never`, `OLLAMA_NO_CLOUD=1`, port publié sur `127.0.0.1` seulement (18434 à 18437). Modèles montés en lecture seule puis copiés dans le conteneur ; conteneurs supprimés en fin d'essai (aucun conteneur `heimdall-essai-*` ne subsiste) |
| Modèles | `nomic-embed-text:latest` (manifeste `0a109f422b47`, 768 dimensions) et `bge-m3:latest` (manifeste `790764642607`, 1 024 dimensions), manifestes vérifiés dans chaque conteneur |
| Corpus | 22 textes synthétiques (12 articles du banc et 10 cas limites de [`corpus.json`](corpus.json)), condensé `9f988e9c8d71…` ; textes longs : phrase synthétique répétée |
| Matériel | Ryzen 7 5700G (8 cœurs, 16 threads logiques, 16 visibles de Docker), 48 Gio de mémoire dont 16 Gio libres au départ ; RTX 3060 12 Gio (10,5 Gio libres au départ). Série « processeur » : conteneur sans GPU ; série « GPU » : `--gpus all`, modèle chargé sur GPU vérifié par `/api/ps`. Le poste héberge d'autres services (ARGOS, MINOS, NEXUS, JARVIS) : le processeur n'était pas réservé à l'essai |
| Échéances | 180 s pour les contrôles fonctionnels (VEC-01 à 03, VEC-05) ; **30 s**, valeur de `max-total`, pour VEC-04 et les durées |
| Réseau | Le conteneur du moteur est sur le réseau `bridge` par défaut : **qu'il ne puisse rien joindre à l'extérieur n'est pas prouvé** (« indéterminé »). `OLLAMA_NO_CLOUD=1` est posé et la passerelle lit `cloud.disabled` avant chaque lot. Connexions non locales du processus de la passerelle : 0 à l'échantillonnage (un échantillonnage n'exclut pas une connexion brève) |
| Journaux | journaux de la passerelle relus : 0 extrait du corpus, 0 jeton (compteurs dans le JSON) |

Le volume de modèles du moteur de MINOS en production porte deux manifestes pour `nomic-embed-text:latest`, dans deux dispositions du dossier de modèles : `manifests-v2/ollama.com/…` (`0a109f422b47`, quatre couches) et `manifests/registry.ollama.ai/…` (`8688dbc0926c`, cinq couches, daté du 9 novembre 2026). Le moteur 0.40.13 en production affiche `0a109f422b47` (`ollama list`). L'essai principal lit un volume dont le manifeste est `0a109f422b47` (celui de la [comparaison entre versions](signature-vectorielle.md)). Le contrôle « même nom, autre manifeste » de VEC-03 lit l'ancienne disposition du volume de production, qui donne `8688dbc0926c` à un moteur 0.40.21. Aucun volume n'a été écrit, aucun conteneur existant n'a été arrêté.

## VEC-01 et VEC-02, lot complet et contrôles de réponse

Moteur 0.40.21, processeur seul, lot des 22 textes du corpus.

| Contrôle | `nomic-embed-text` | `bge-m3` |
| --- | --- | --- |
| Statut | 200 | 200 |
| Vecteurs, dimension | 22, 768 | 22, 1 024 |
| Norme (limite du contrat : 1 ± 1e-3) | de 0,9999998 à 1,0000006 | de 0,9999996 à 1,0000005 |
| Valeurs finies | oui | oui |
| `id` de signature, deux appels | identique | identique |
| `id` après redémarrage du moteur | identique | identique |
| Vecteurs, deux appels et après redémarrage | identiques bit à bit | identiques bit à bit |
| Vecteurs de la passerelle contre `/api/embed` direct | identiques | identiques |
| Vecteurs contre la [comparaison du 14 décembre](signature-vectorielle.md) (0.40.21, processeur) | même empreinte | même empreinte |
| Texte seul contre texte du lot (22 textes) | 22 identiques | 22 identiques |
| Deux copies d'un texte dans le lot | même vecteur | même vecteur |
| Ordre inversé de deux textes | vecteurs inversés | vecteurs inversés |
| `id` | `22ea6fa90b78…` | `c67d5aba27c3…` |

Première réponse après le redémarrage du moteur, modèle à recharger : 10,8 s (`nomic-embed-text`) et 28,2 s (`bge-m3`), sous l'échéance de 180 s des contrôles fonctionnels ; une valeur isolée, aucun percentile n'en est déduit.

**VEC-02.** Le moteur réel ne rend jamais un vecteur manquant, une dimension différente ou une norme hors tolérance : ces refus restent prouvés sur moteur simulé seulement. **Indéterminé** sur moteur réel.

## VEC-03 et T08, signature de l'espace

Même passerelle, même modèle, moteurs différents ; le lot est celui du corpus.

| Cas | Moteur | `engine` dans la signature | `id` `nomic-embed-text` | `id` `bge-m3` |
| --- | --- | --- | --- | --- |
| Référence | 0.40.21, référence 0.40.21 | `ollama/0.40.21` | `22ea6fa90b78` | `c67d5aba27c3` |
| (b) autre version, non qualifiée | 0.32.0, référence 0.32.0 | `ollama/0.32.0` | `ccc687cee140` : **différent** | `d1adcfd85e1b` : **différent** |
| (b) autre version, non qualifiée | 0.32.0, référence 0.40.21, liste vide | `ollama/0.32.0` | `ccc687cee140` | `d1adcfd85e1b` |
| (c) autre version, qualifiée | 0.32.0, référence 0.40.21, `equivalent-versions=0.32.0` | `ollama/0.40.21` | `22ea6fa90b78` : **identique** | `c67d5aba27c3` : **identique** |
| (a) référence différente de la version du moteur | 0.40.21, référence 0.99.0 | `ollama/0.40.21` | `22ea6fa90b78` | `c67d5aba27c3` |
| Modèle absent du moteur | 0.40.21 | sans objet | 503, 0 appel `/api/embed` | 503, 0 appel `/api/embed` |
| Même nom, autre manifeste (ancienne disposition du volume de MINOS) | 0.40.21, manifeste `8688dbc0926c` | `ollama/0.40.21` | `3a832ce58fdd` : **différent** | non mesuré |

- Le condensé du modèle est identique sur 0.32.0 et 0.40.21 (mêmes manifestes) : **seule la version du moteur fait différer l'`id`**, ce que la [comparaison entre versions](signature-vectorielle.md) avait établi sans passerelle.
- Le critère des vecteurs témoins de la [conception](../../../openspec/changes/contrat-vectoriel/design.md) (cosinus d'au moins 0,999 pour chaque texte) est atteint entre 0.32.0 et 0.40.21 : minimum 0,9999988 (`nomic-embed-text`) et 0,9999986 (`bge-m3`), mesuré par la passerelle sur les 22 textes. Les versions 0.32.0 et 0.40.21 sont donc qualifiables pour ces deux modèles, comme la conception le retient.
- **(a) ne donne pas un 503.** Un refus 503 sans appel d'embedding quand `reference-version` diffère de la version du moteur n'est pas le comportement conçu : la décision D7 donne à une version non listée **son propre numéro** dans la signature. Avec la référence 0.99.0 et un moteur 0.40.21, la réponse est 200 et l'`id` est celui d'une référence 0.40.21, puisque les deux écrivent `ollama/0.40.21`. Le refus 503 sans appel au moteur s'observe pour un modèle absent du moteur (ligne « Modèle absent »). Le refus par la version passe donc par le changement d'`id`, que l'application compare avant d'écrire.
- **Même nom, autre manifeste.** L'ancienne disposition du volume de MINOS en production (`manifests/registry.ollama.ai/…`) compte une couche de plus que celle de la comparaison (mêmes couches de poids `970aa74c0a90`, de licence `c71d239df917` et de paramètres `ce4a164fc046`). Les vecteurs des 22 textes sont identiques bit à bit, et l'`id` est différent : c'est le coût de D2 (condensé du manifeste, pas des poids). Le même volume porte aussi la disposition `manifests-v2/…`, de manifeste `0a109f422b47`, que lit le moteur 0.40.13 en production : le condensé annoncé par un moteur dépend donc de la disposition de modèles qu'il lit. La cause de la couche supplémentaire n'est pas établie.
- Le matériel n'entre pas dans la signature : l'`id` mesuré sur GPU pour `nomic-embed-text` est identique à celui du processeur.
- **T08** (« même dimension, autre digest ») : le même nombre de dimensions (768) avec deux manifestes donne deux `id` : la passerelle fait ce qu'il faut pour que l'application **refuse avant d'écrire**. « Zéro écriture dans l'index initial, restauration vérifiée » relève de l'index de l'application, que cet essai n'a pas : **indéterminé**. T08 : **partiel**.

## VEC-04, dépassement du contexte

Limite cherchée par essais bornés (8 appels par modèle, directement sur le moteur, `truncate=false`) avec une phrase synthétique de 87 caractères répétée.

| Modèle (0.40.21) | Plus long texte accepté | Plus court texte refusé | Refus du moteur |
| --- | --- | --- | --- |
| `nomic-embed-text` | 78 phrases, 6 786 caractères, 2 030 jetons | 79 phrases | statut 400, « the input length exceeds the context length » |
| `bge-m3` | 97 phrases, 8 439 caractères, 2 039 jetons | 98 phrases | statut **413**, même libellé |

La limite appliquée est de 2 048 jetons pour les deux modèles ; `/api/ps` annonce 2 048 (`nomic-embed-text`) et 4 096 (`bge-m3`), comme relevé dans la comparaison : la valeur annoncée n'est pas la limite appliquée.

| Cas par la passerelle | `nomic-embed-text` | `bge-m3` |
| --- | --- | --- |
| Texte trop long en position 2 d'un lot de 4 | **422**, `textIndex` 2, 4 appels au moteur (1 lot + 3 relectures) | **422**, `textIndex` 2, 4 appels |
| Texte trop long seul | **422**, `textIndex` 0, 2 appels | **422**, `textIndex` 0, 2 appels |
| Plus long texte accepté, seul | 200 | 200 |
| Texte de 12 000 caractères, la borne du contrat | **422** | **422** |
| 31 textes du corpus et un texte trop long en position 31 | **422**, `textIndex` 31, 33 appels (1 + 32), 29,7 s | **504** après 30 s, 8 appels faits |
| 31 textes de 39 ou 48 phrases et un texte trop long en position 31 | **504** après 30 s | **504** après 30 s |

- Les statuts 400 et 413 du moteur donnent le même 422 : le libellé du refus reste le critère.
- La relecture ne dépasse pas 32 appels (33 appels au total avec le lot, borne du banc respectée).
- **Comparaison avec le contrat.** La borne de 12 000 caractères dépasse de 42 % à 77 % ce que les deux moteurs acceptent pour ce texte ; le texte de 12 000 caractères donne 422, comme la conception le prévoit ([risque « limite de contexte »](../../../openspec/changes/contrat-vectoriel/design.md)). La limite en caractères dépend de la langue et du contenu ; seule la limite de 2 048 jetons est une mesure du moteur.
- **Observation.** La recherche de position recalcule les textes un à un : son coût en durée est celui d'un lot complet, pas celui de ses appels. Sur processeur, un lot de 32 textes avec un texte trop long en dernier dure 29,7 s pour `nomic-embed-text` et dépasse 30 s pour `bge-m3` : le client reçoit alors un **504** au lieu du 422 qui désigne le texte fautif. Rendue à ses appels (au plus 32), la borne de la conception tient ; rendue en temps, elle suit la durée d'un lot (voir ci-dessous).

## VEC-05, isolation du client

Passerelle sur `nomic-embed-text`, moteur 0.40.21. Chaque ligne compare le nombre de lignes `/api/embed` du journal du moteur avant et après la demande.

| Demande | Attendu | Observé | Appels au moteur |
| --- | --- | --- | --- |
| Modèle imposé par le client | 400 | 400 `INVALID_INPUT` | 0 |
| URL imposée | 400 | 400 | 0 |
| Dimensions imposées | 400 | 400 | 0 |
| Troncature imposée | 400 | 400 | 0 |
| Client sans l'opération `vectors` | 403 | 403 `FORBIDDEN` | 0 |
| Sans jeton | 401 | 401 | 0 |
| Jeton inconnu | 401 | 401 | 0 |
| Liste vide | 400 | 400 | 0 |
| 33 textes | 400 | 400 | 0 |
| Texte blanc | 400 | 400 | 0 |
| Texte de 12 001 caractères | 400 | 400 | 0 |
| Corps de plus de 262 144 octets | 413 | 413 `TOO_LARGE` | 0 |
| Type de média autre que JSON | 415 | 415 | 0 |
| Corps illisible | 400 | 400 | 0 |

Le journal du moteur est lisible (le compte progresse après une demande valide) : la colonne « appels » est une mesure, pas une supposition.

## Durées d'un lot

Passerelle avec `max-total` de 30 s, modèle chargé ou déchargé dans un moteur dont le processus tourne. **À froid** : le modèle est déchargé (`ollama stop`, vérifié par `/api/ps`) avant chaque demande ; le démarrage du processus du moteur est une valeur isolée, donnée en VEC-01. **À chaud** : le modèle est chargé par une demande préalable non mesurée. Chaque série compte 5 répétitions ; médiane et maximum des demandes réussies, en millisecondes ; les échecs sont comptés à part. Aucun p95.

Lots : 1, 8 et 32 textes du corpus répétés en boucle (corps de 519 octets, 9 878 octets et 54 392 octets), et le **lot maximal admis** : 32 textes proches du plus long texte accepté (75 phrases pour `nomic-embed-text`, 213 867 octets ; 91 phrases pour `bge-m3`, 259 435 octets sur 262 144 de borne), soit environ 61 000 jetons.

### Processeur seul

| Lot | `nomic-embed-text` à froid | à chaud | `bge-m3` à froid | à chaud |
| --- | --- | --- | --- | --- |
| 1 texte | 433 / 662 | 137 / 148 | 2 048 / 2 150 | 234 / 241 |
| 8 textes | 2 604 / 3 099 | 2 393 / 2 694 | 5 975 / 6 063 | 4 145 / 4 273 |
| 32 textes du corpus | 16 353 / 22 875 | 17 250 / 19 354 | 29 453 / 29 868, **2 échecs 504** | 27 697 / 28 362, **2 échecs 504** |
| 32 textes, lot maximal | **5 échecs 504** | **5 échecs 504** | **5 échecs 504** | **5 échecs 504** |

Même lot maximal demandé directement au moteur, sans passerelle ni échéance, modèle chargé, 5 répétitions : `nomic-embed-text` 61 552 de médiane (de 61 198 à 62 046), `bge-m3` 163 673 de médiane (de 152 352 à 232 909). Environ 1 000 jetons par seconde pour le premier, 370 pour le second.

### GPU (RTX 3060, conteneur 0.40.21)

| Lot | `nomic-embed-text` à froid | à chaud | `bge-m3` à froid | à chaud |
| --- | --- | --- | --- | --- |
| 1 texte | 1 908 / 24 703, **1 échec 504** | 33 / 45 | 2 195 / 2 277 | 47 / 49 |
| 8 textes | 1 902 / 1 931 | 148 / 154 | 2 379 / 2 744 | 222 / 228 |
| 32 textes du corpus | 3 186 / 21 900 | 797 / 843 | 3 449 / 5 087 | 1 109 / 1 143 |
| 32 textes, lot maximal | 4 118 / 4 956 | 2 107 / 2 163 | 6 535 / 6 564 | 4 835 / 4 970 |

Lot maximal direct sur GPU : `nomic-embed-text` 2 091 de médiane, `bge-m3` 4 600.

Les maxima de 24 703 et 21 900 et l'échec 504 de `nomic-embed-text` sont les premières demandes d'un conteneur GPU neuf (initialisation du moteur de calcul) ; ils sont publiés avec le reste parce qu'ils arrivent à froid, et ne se généralisent pas : 3 demandes sur 5 de la même série tiennent sous 2 s.

### Lecture contre l'hypothèse de `max-total`

- **GPU** : le lot maximal admis tient largement sous 30 s (au plus 6,6 s à froid avec `bge-m3`, 2,2 s à chaud avec `nomic-embed-text`). L'hypothèse tient sur ce matériel.
- **Processeur seul** : le lot maximal ne tient pas, ni de loin (de 61 s à 233 s hors passerelle, 20 échecs 504 sur 20 par la passerelle) ; 32 textes du corpus avec `bge-m3` sont à la limite (de 27,2 s à 29,9 s, 4 échecs sur 10). Un lot de 22 textes (le corpus entier) passe, avec 17,7 s pour `bge-m3`.
- L'hypothèse n'est donc vraie que pour un moteur sur GPU. Le profil à qualifier (poste Windows ou Compose, avec ou sans GPU) n'est pas fixé par cet essai : **Non déterminé** pour les profils sans GPU, ce qui revient au propriétaire (voir plus bas).

## Écarts et défauts

| Réf. | Constat | Cas minimal | Observé | Attendu |
| --- | --- | --- | --- | --- |
| E1 | Le refus 503 attendu pour une référence différente du moteur n'existe pas dans la conception : D7 la traite par l'`id` | `reference-version=0.99.0` avec un moteur 0.40.21, un lot de 22 textes | 200, `engine=ollama/0.40.21`, `id` égal à celui d'une référence 0.40.21 | D7 : une version non listée porte son propre numéro. Un 503 demanderait une règle que la conception n'a pas. **Écart d'attente, pas de code** |
| E2 | Le 422 est remplacé par un 504 quand la recherche de position dépasse l'échéance | `bge-m3`, processeur seul, 31 textes du corpus puis un texte de 98 phrases, `max-total` 30 s | 504 après 30 s (8 appels faits) | 422 avec `textIndex` 31 si le lot passait sous l'échéance (passe pour `nomic-embed-text`, 29,7 s) |
| E3 | Le premier chargement d'un modèle sur un conteneur GPU neuf dépasse l'échéance | première demande à froid de `nomic-embed-text`, GPU, conteneur neuf, 1 texte | un 504 (30,06 s) et une réponse de 24,7 s parmi les 5 premières demandes à froid ; les trois autres autour de 1,9 s | une réponse sous l'échéance. Le préchauffage de la passerelle (`ModelKeeper`) ne couvre que le modèle de résumé : le modèle vectoriel se charge à la première demande |
| E4 | Même nom, deux manifestes, mêmes poids | `nomic-embed-text:latest` : ancienne disposition du volume de MINOS en production contre celui de la comparaison | `id` différents, vecteurs identiques | D2 le prévoit (coût accepté) ; le relevé de partage de la tâche 1.1 doit savoir qu'un même volume porte deux manifestes, et que le moteur en production affiche `0a109f422b47` |

Aucun de ces constats n'a été corrigé dans le code, les ADR ou la conception.

## Indéterminés

- Non-sortie réseau du moteur : le conteneur est sur le réseau `bridge` ; un conteneur sans réseau (comme dans la comparaison) ne permet pas de joindre le port publié.
- VEC-02 en refus (vecteur manquant, dimension, valeur non finie, norme) : seuls les moteurs simulés les provoquent.
- T08, partie « zéro écriture dans l'index, restauration vérifiée » : aucun index dans la passerelle.
- Durées sur processeur seul pour un matériel autre que le Ryzen 7 5700G, sur NAS, ARM, et avec le poste libre d'autres services.
- Ollama 0.40.22 installé sous Windows : non essayé (le moteur est celui des images 0.40.21 et 0.32.0).
- Autres modèles (`embeddinggemma`, `qwen3-embedding:0.6b`) : non essayés, hors des deux modèles de l'essai.
- Textes dans d'autres langues que le français et le code, pour la limite en caractères.
- Concurrence : une seule demande à la fois ; la file d'admission n'est pas sollicitée (attente maximale en file : 0,34 ms).

## Décisions attendues du propriétaire

1. **Échéance et taille du lot.** Garder 30 s et 32 textes suppose un GPU ; sur processeur seul, le lot maximal demande de 61 s à 233 s. Choix : réduire la borne de lot ou du corps pour le profil sans GPU, relever `max-total` pour les vecteurs, ou exiger un GPU. La conception porte l'hypothèse « à valider » : cet essai la lève pour le GPU et la réfute sans lui.
2. **Statuts de VEC-01 à VEC-05** dans la matrice de traçabilité et la note de [`TRACEABILITY.md`](../../project/TRACEABILITY.md) (« partiel tant que… ») : les trois mesures réelles qu'elle citait existent désormais (T08 sur deux modèles réels, dépassement réel, durée du lot maximal). Passer un statut à `prouvé` est une décision écrite ; la colonne Preuve renvoie à ce rapport sans toucher au statut.
3. **Tâche 1.1 de `contrat-vectoriel`** (relevé de partage) : non cochée par cet essai ; le volume de MINOS en production porte deux manifestes pour le même nom, dont un seul est lu par son moteur (E4).

## Reproduire

```powershell
mvn -o -f prototypes/quarkus-gateway/pom.xml package -DskipTests   # JDK 21
$env:HEIMDALL_JAVA_HOME = '<dossier du JDK 21>'
node docs/benchmarks/m2/essai-reel.mjs --nomic-volume=<volume du manifeste 0a109f422b47> `
  --nomic-alt-volume=<volume du manifeste 8688dbc0926c> --models-dir=<dossier de modèles Ollama> [--no-gpu] [--quick]
```

Prérequis : Docker, les images `ollama/ollama` 0.40.21 et 0.32.0 et les deux modèles déjà présents ; le script ne télécharge rien, s'arrête sous 2 Gio de mémoire libre ou si `benchmarks/work/ARRET` existe, exige un dossier de travail vide (`benchmarks/work/essai-vecteurs`, à déplacer et non à supprimer pour rejouer), et ne supprime que ses conteneurs. Le fichier de données est réécrit à chaque exécution : une valeur se rejoue, elle ne se corrige pas à la main.

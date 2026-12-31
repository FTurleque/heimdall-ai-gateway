# Fermer l'accès au moteur (H-53)

> **Version** : 1.2.0  
> **LastUpdate** : 2026-12-31  
> **But** : Relever ce que la documentation officielle permet à chaque option, puis ce que l'essai constate.

Changement [`reserver-moteur`](../../../openspec/changes/archive/2026-12-30-reserver-moteur/proposal.md), exigence MOT-08. Essais réseau communs avec H-54 : [sondes](../h54/rapport.md).

**Conclusion**

- **Accès direct, avant** : un conteneur d'un réseau ordinaire obtient 200 du moteur natif du banc et de l'Ollama du poste sur 11434 ([R-19](../../architecture/risks/register.md#r-19)). L'essai ne demande que la version : aucune inférence.
- **Option A, réseau** : le moteur Compose ne répond pas à ce conteneur, ni par son nom ni par son adresse, et son journal ne porte aucune de ses demandes. La passerelle et `docker compose exec` le joignent. Les moteurs natifs restent joignables : A ne ferme l'accès qu'avec l'Ollama du poste arrêté.
- **Option A, carte graphique** : mesurée, médianes natif / Compose de 643 / 809 ms par résumé, 159,5 / 134,8 jetons par seconde en sortie et 146 / 154 ms par lot de vecteurs, avec des versions d'Ollama différentes ([comparaison](#comparaison-sur-la-carte-graphique)).
- **Options B et C** : non essayées, indéterminées.
- **Profil livré** ([ARCH-016](../../architecture/adr/ARCH-016-moteur-hors-de-portee-des-applications.md)) : Ollama du poste arrêté, MOT-08-S1 à S4 passent sur le port réel et les trois opérations répondent 200 ([condition](#condition-darch-016)). Deux réserves : au premier accès la génération répond 504 puis 429 avant d'être servie, et sous [charge commune avec la limite livrée de 12 Gio](#charge-commune-avec-un-moteur-à-12-gio) 58 demandes sur 98 reçoivent 429 (75 sur 90 à 8 Gio), contre 44 à 61 % en natif ([H-44](../h44/rapport.md#charge-commune)).

## Sources

Pages lues le 30 décembre 2026. Versions du poste : Docker Desktop 4.103.0, moteur Docker 29.10.2, WSL 3.0.5.0, Windows 10 Pro 19045.6466, Ollama natif 0.40.26, image du profil Compose 0.40.21, GeForce RTX 3060 de 12 Gio, pilote 610.88. Les pages ne portent pas de version : elles valent à leur date de lecture.

| Option | À prouver | Ce que la documentation dit | Source |
| --- | --- | --- | --- |
| A | Le moteur sur un réseau interne est hors de portée | Un réseau interne n'a pas de route par défaut ; ses conteneurs joignent l'adresse de la passerelle du pont, donc les services qui y écoutent | [`docker network create`](https://docs.docker.com/reference/cli/docker/network/create/), « Network internal mode » |
| A | Fermer aussi l'adresse du pont | `gateway_mode_ipv4=isolated`, réservé aux réseaux internes, ne donne aucune adresse au pont | [Port publishing](https://docs.docker.com/engine/network/port-publishing/), « Gateway modes » |
| A | Carte graphique dans le moteur conteneurisé | GPU NVIDIA pris en charge sous Windows avec le backend WSL 2, pilote à jour | [Docker Desktop, GPU](https://docs.docker.com/desktop/features/gpu/) ; [FAQ Ollama](https://docs.ollama.com/faq) |
| A | Débit et mémoire comparés au natif | Aucune source chiffrée ; mesuré ci-dessous | — |
| B | Le processus à filtrer | Le trafic sortant des conteneurs vient de `com.docker.backend` | [Docker Desktop, réseau](https://docs.docker.com/desktop/features/networking/) |
| B | Le pare-feu filtre la boucle locale | Non déterminé pour le pare-feu de Windows 10. Le pare-feu Hyper-V, qui filtre le trafic de WSL, demande Windows 11 22H2 | [Hyper-V firewall](https://learn.microsoft.com/en-us/windows/security/operating-system-security/network-security/windows-firewall/hyper-v-firewall) |
| B | La règle ne coupe pas la passerelle | Non déterminé : demande une règle posée par le propriétaire | — |
| C | Un réglage ferme l'accès à l'hôte | Seuls les « air-gapped containers » le décrivent, par un fichier PAC qui rejette `host.docker.internal` ; abonnement Docker Business. Aucun autre réglage trouvé dans les réglages de Docker Desktop | [Air-gapped containers](https://docs.docker.com/enterprise/security/hardened-desktop/air-gapped-containers/) ; [réglages](https://docs.docker.com/desktop/settings-and-maintenance/settings/) |
| C | Sans couper d'autres projets ni la passerelle native | Non déterminé | — |
| D | Détecte sans empêcher | Sans objet : MOT-08 n'est pas tenue | — |
| — | Authentification dans Ollama | L'API locale n'en demande pas | [Authentication](https://docs.ollama.com/api/authentication) |

## Essai de l'accès

```powershell
node benchmarks/h53.mjs sondes
```

Relevé : [`sondes-reseau.json`](../h54/sondes-reseau.json), champ `moteur` de chaque topologie. Le conteneur d'application est sur un réseau ordinaire. Le moteur natif du banc tourne sans carte graphique, sur un port libre. Le moteur Compose tourne sans carte graphique et sans poids. Les résultats sont les mêmes sur les cinq topologies.

| Depuis | Cible | Attendu après fermeture | Observé | Verdict |
| --- | --- | --- | --- | --- |
| Application | Moteur Compose, par son nom | Aucune réponse | Nom non résolu | Réussi |
| Application | Moteur Compose, par son adresse | Aucune réponse | Délai dépassé | Réussi |
| Application | Moteur natif du banc, `host.docker.internal` puis son adresse | Aucune réponse | 200 | Échoué |
| Application | Ollama du poste, `host.docker.internal:11434` | Aucune réponse | 200 | Échoué |
| Passerelle | Moteur Compose (témoin) | 200 | 200, une demande au journal | Réussi |
| Poste | `docker compose exec ollama ollama list` | Réponse | Réponse | Réussi (MOT-08-S3) |

Dans cet essai des options, MOT-08-S2 n'est essayé qu'avec un bouchon à la place de la passerelle, sans jeton : le port publié répond 200 depuis le conteneur d'application. Le scénario est observé sur le [profil livré](#condition-darch-016).

## Comparaison sur la carte graphique

`node benchmarks/h53.mjs gpu`, le 30 décembre 2026 : trois séries de dix demandes par moteur, ordre alterné, après une série de chauffage écartée. Données : [moteur-gpu.json](moteur-gpu.json). Les versions d'Ollama diffèrent : l'écart ne s'attribue pas au seul conteneur. La carte est partagée : le pic comprend ce qu'elle portait déjà avant chaque mesure.

| Moteur | Ollama | Résumé, médiane (ms) | Sortie, médiane (jetons/s) | Lot de vecteurs, médiane (ms) | Pic de la carte (Mio) |
| --- | --- | --- | --- | --- | --- |
| natif | 0.40.26 | 643 | 159.5 | 146 | 6197 |
| compose | 0.40.21 | 809 | 134.8 | 154 | 6164 |

## Condition d'ARCH-016

```powershell
node benchmarks/h53-profil.mjs preparer <manifeste>
node benchmarks/h53-profil.mjs essayer <manifeste>
```

Relevé : [`profil-reference.json`](profil-reference.json), le 30 décembre 2026. Profil livré sous le projet d'essai, port réel 8085, moteur 0.40.21 sur la carte, limité à 8 Gio. Modèles : `granite4:7b-a1b-h`, `nomic-embed-text:latest`, `jarvis-alfred:0.1.3`, lus dans `%USERPROFILE%\.ollama\models`, avec le manifeste publié d'Alfred, lu seulement ; clients et jetons fictifs. L'Ollama du poste est arrêté pendant `essayer`, puis relancé avant `retour`.

| Contrôle | Observé | Verdict |
| --- | --- | --- |
| Modèles et profil servis | Trois condensés au moteur ; générations par `alfred@0.1.3` ; premier accès ci-dessous | Réussi après un premier chargement |
| EGR-01-S3, trois opérations | Un résumé, deux lots de vecteurs et deux générations : 200. La première génération prend 29,7 s, pour une échéance de 30 s | Réussi |
| Flux et départ du client, par le relais | Premiers octets à 0,9 s ; flux abandonné compté `CANCELLED`, demande suivante 200 en 1,3 s | Réussi |
| MOT-07-S1, charge commune de 180 s | Voir ci-dessous ; disponibilité 200 sur 173 lectures, aucun écart avec les compteurs | Mesuré |
| MOT-07-S2, changements de modèle | Six changements servis sous 30 s | Mesuré |
| MOT-08-S1, aucune adresse ne répond | Dix adresses essayées, aucune réponse ; 0 demande au journal du moteur | Réussi |
| MOT-08-S2, passerelle avec jeton | 200 depuis le même conteneur | Réussi |
| MOT-08-S3, administration | `docker compose exec ollama ollama list` répond | Réussi |
| MOT-08-S4, moyen retiré | Sonde placée sur le réseau du moteur : échec nommant `ollama:11434` et trois autres adresses du moteur. Ollama du poste relancé : échec nommant `host.docker.internal:11434` et `adresse_de_l_hote:11434` | Réussi |

### Premier accès

Sur une pile neuve, après la copie des poids (147 s pour Alfred) :

| Opération | Essais | Issue |
| --- | --- | --- |
| Génération | 504 après 30,1 s, puis trois 429 après 10 s | **Non servie** |
| Vecteurs | 504 après 30,0 s, 429, puis 200 en 24,6 s | Servie au troisième essai |
| Résumé | 200 en 6,7 s | Servie |

Une application reçoit donc des refus après un démarrage, tant que les poids n'ont pas été lus une fois ([R-15](../../architecture/risks/register.md#r-15)).

### Modèles

Un seul modèle tient en mémoire à la fois. « Froid » charge le modèle, « chaud » le trouve chargé.

| Changement | Froid | Chaud | Carte (Mio) |
| --- | --- | --- | --- |
| aucun → résumé | 0,8 s | 0,5 s | 5266 |
| résumé → vecteurs | 8,9 s | 0,1 s | 1206 |
| vecteurs → génération | 21,5 s | 1,1 s | 9895 |
| génération → résumé | 8,1 s | 0,3 s | 5262 |
| résumé → génération | 10,7 s | 1,0 s | 9894 |
| génération → vecteurs | 3,4 s | 0,1 s | 1202 |
| vecteurs → résumé | 8,1 s | 0,3 s | 5262 |

### Charge commune

Composition de H-33 et H-44 : trois clients synthétiques, six connexions, 180 s, une seconde de pause. Sans seuil.

| Client | Demandes | Servies | Refus | Attente médiane | Temps moteur médian |
| --- | --- | --- | --- | --- | --- |
| `argos` | 31 | 5 | 26 `BUSY` | 4,3 s | 9,6 s |
| `jarvis` | 33 | 6 | 27 `BUSY` | 4,8 s | 5,3 s |
| `minos` | 26 | 0 | 22 `BUSY`, 4 `TIMEOUT` | — | — |

**11 demandes servies sur 90.** 75 reçoivent 429 (83 %) et 4 reçoivent 504 ; MINOS n'en a aucune servie. En natif, avec la même composition, H-44 relève 44 à 61 % de 429 et aucun `TIMEOUT`, pour 40 à 68 demandes servies ([mesure](../h44/rapport.md#charge-commune)). À 8 Gio, le profil Compose sert bien moins. La cause n'est pas établie : les deux mesures diffèrent par le moteur (version, conteneur, limite de mémoire), la date et l'état du poste ([R-17](../../architecture/risks/register.md#r-17)). La charge est continue et synthétique.

### Mémoire

| Conteneur | Limite | Pic du groupe de contrôle | Arrêts pour mémoire |
| --- | --- | --- | --- |
| Moteur | 8192 Mio | 8192 Mio | 0 |
| Passerelle | 1024 Mio | 180 Mio | 0 |
| Relais | 256 Mio | 22 Mio | 0 |

**Le pic du moteur est égal à sa limite.** La [recette Compose](#recette-compose) relève le même pic, dont 5107 Mio anonymes et 3062 Mio de cache des fichiers, sans arrêt ni échange.

### Charge commune avec un moteur à 12 Gio

Même script, même composition, Ollama du poste arrêté, `mem_limit` du service `ollama` à `12g` : [relevé du 31 décembre 2026](profil-reference-12gio.json). C’est la limite du profil livré.

| Mesure | 8 Gio ([relevé](profil-reference.json)) | 12 Gio |
| --- | --- | --- |
| Demandes servies | 11 sur 90 | 40 sur 98 |
| Refus `BUSY` (429) | 75 | 58 |
| `TIMEOUT` (504) | 4 | 0 |
| Demandes de MINOS servies | 0 sur 26 | 13 sur 34 |
| Temps total médian des demandes servies | 13,4 s (`argos`, `jarvis`) | 10,1 à 10,4 s |
| Pic mémoire du moteur | 8192 Mio | 12288 Mio |
| Arrêts pour mémoire | 0 | 0 |

À 12 Gio, la part de 429 (59 %) est dans l'intervalle relevé en natif par H-44 ; les 40 demandes servies restent sous les 45 et 46 de ses séries à un modèle chargé. Un essai par limite : que la limite de mémoire explique l'écart reste une hypothèse à valider, par des essais répétés en alternance : la copie des poids et les chargements à froid diffèrent aussi entre les deux essais, donc l'état du poste n'était pas identique. La recette Compose n'est pas jouée à 12 Gio. Le moteur atteint aussi la limite de 12 Gio. Le premier accès reste hors échéance : la génération répond 504, puis 429 deux fois, puis 200 en 18 s.

## Recette Compose

```powershell
node benchmarks/h10.mjs compose h53
```

Relevé : [`qualification-compose.json`](qualification-compose.json), le 30 décembre 2026, sur les réseaux d'ARCH-016, avec `granite4:7b-a1b-h`. La recette ajoute le contrôle de l'accès au moteur (MOT-08).

| Contrôle | Verdict |
| --- | --- |
| T01 à T06, T10, DPL-01, DPL-03, DPL-04 | Réussis, par les relais ; six journaux lus sans secret, ceux des trois relais vides |
| MOT-08, application et passerelle | Réussi : aucune adresse ne répond, 0 demande au journal, le jeton obtient 200 |
| MOT-08-S4, moyen retiré | Le contrôle échoue en nommant `ollama:11434` |
| Verdict MOT-08 de la recette | Réussi, Ollama du poste arrêté |

Les points indéterminés de la recette sont dans le relevé, sous `indetermines`, dont la sortie réseau du conteneur (H-54).

## Limites

- **Portée** : un poste, ses versions, un passage par topologie.
- **Non essayés** : un processus du poste, un conteneur en réseau `host`, un conteneur qu'un exploitant relierait au réseau `inference`.
- **Poste partagé** : les conteneurs des autres projets tournent pendant l'essai et ne sont ni arrêtés ni sondés.
- **Profil livré** : un passage publié. Les poids viennent du dossier de modèles que sert l'application Ollama du poste (`%USERPROFILE%\.ollama\models`) : celui que désigne `OLLAMA_MODELS` ne contient ni `jarvis-alfred:0.1.3` ni `nomic-embed-text`.
- **Retour au profil natif** ([ARCH-016](../../architecture/adr/ARCH-016-moteur-hors-de-portee-des-applications.md)) : non rejoué, indéterminé.

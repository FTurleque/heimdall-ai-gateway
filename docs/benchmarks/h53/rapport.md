# Fermer l'accès au moteur (H-53)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-30  
> **But** : Relever ce que la documentation officielle permet à chaque option, puis ce que l'essai constate.

Changement [`reserver-moteur`](../../../openspec/changes/reserver-moteur/proposal.md), exigence MOT-08. Essais réseau communs avec H-54 : [sondes](../h54/rapport.md).

**Conclusion**

- **Accès direct, avant** : un conteneur d'un réseau ordinaire obtient 200 du moteur natif du banc et de l'Ollama du poste sur 11434 ([R-19](../../architecture/risks/register.md#r-19)). L'essai ne demande que la version : aucune inférence.
- **Option A, réseau** : le moteur Compose ne répond pas à ce conteneur, ni par son nom ni par son adresse, et son journal ne porte aucune de ses demandes. La passerelle et `docker compose exec` le joignent. Les moteurs natifs restent joignables : A ne ferme l'accès qu'avec l'Ollama du poste arrêté.
- **Option A, carte graphique** : indéterminée. La comparaison est prête et n'est pas lancée.
- **Options B et C** : non essayées, indéterminées.

## Sources

Pages lues le 30 décembre 2026. Versions du poste : Docker Desktop 4.103.0, moteur Docker 29.10.2, WSL 3.0.5.0, Windows 10 Pro 19045.6466, Ollama natif 0.40.26, image du profil Compose 0.40.21, GeForce RTX 3060 de 12 Gio, pilote 610.88. Les pages ne portent pas de version : elles valent à leur date de lecture.

| Option | À prouver | Ce que la documentation dit | Source |
| --- | --- | --- | --- |
| A | Le moteur sur un réseau interne est hors de portée | Un réseau interne n'a pas de route par défaut ; ses conteneurs joignent l'adresse de la passerelle du pont, donc les services qui y écoutent | [`docker network create`](https://docs.docker.com/reference/cli/docker/network/create/), « Network internal mode » |
| A | Fermer aussi l'adresse du pont | `gateway_mode_ipv4=isolated`, réservé aux réseaux internes, ne donne aucune adresse au pont | [Port publishing](https://docs.docker.com/engine/network/port-publishing/), « Gateway modes » |
| A | Carte graphique dans le moteur conteneurisé | GPU NVIDIA pris en charge sous Windows avec le backend WSL 2, pilote à jour | [Docker Desktop, GPU](https://docs.docker.com/desktop/features/gpu/) ; [FAQ Ollama](https://docs.ollama.com/faq) |
| A | Débit et mémoire comparés au natif | Non déterminé : aucune source chiffrée ; essai à lancer | — |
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

MOT-08-S2 n'est essayé qu'avec un bouchon à la place de la passerelle, sans jeton : le port publié répond 200 depuis le conteneur d'application. Le scénario reste indéterminé.

## Comparaison sur la carte graphique, à lancer

```powershell
node benchmarks/h53.mjs gpu
```

- **Ce qu'elle fait** : copie `granite4:7b-a1b-h` et `nomic-embed-text` du dossier des poids du poste (`~/.ollama/models`, ou `H53_MODELS_DIR`) vers un volume du projet `heimdall-h53`, démarre le moteur Compose avec la carte, puis un moteur natif du banc sur les mêmes poids. Une série de chauffage, puis trois séries de dix résumés et dix lots de 16 vecteurs par côté, en alternant l'ordre. Tout est retiré à la fin.
- **Ce qu'elle publie** : `moteur-gpu.json`, avec les durées déclarées par chaque moteur, les débits, la mémoire par modèle et le pic de la carte.
- **Refus** : au-delà de 2 500 Mio occupés sur la carte, rien n'est lancé.
- **Durée** : de l'ordre de 15 minutes, estimation non mesurée.
- **Limite** : aucune image d'Ollama 0.40.26 n'est présente. La comparaison oppose 0.40.21 en conteneur à 0.40.26 en natif : un écart mêle la version et le déploiement.

## Limites

- **Portée** : un poste, ses versions, un passage par topologie.
- **Non essayés** : un processus du poste, un conteneur en réseau `host`, un conteneur qu'un exploitant relierait au réseau `inference`.
- **Poste partagé** : les conteneurs des autres projets tournent pendant l'essai et ne sont ni arrêtés ni sondés.

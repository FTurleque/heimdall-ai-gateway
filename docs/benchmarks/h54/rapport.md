# Sortie du profil Compose (H-54)

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-30  
> **But** : Prouver par un essai ce que les conteneurs de la passerelle et du moteur joignent, sur le profil livré et sur des variantes.

Changement [`non-sortie-reseau`](../../../openspec/changes/archive/2026-12-30-non-sortie-reseau/proposal.md), exigences EGR-01 et EGR-03, topologie d'[ARCH-016](../../architecture/adr/ARCH-016-moteur-hors-de-portee-des-applications.md). La preuve sous Windows relève de [`non-sortie-windows`](../../../openspec/changes/non-sortie-windows/proposal.md).

**Conclusion**

- **Profil livré** : EGR-01-S1 à S3 passent, verdict **réussi** pour les cibles à témoin ; l'exigence EGR-01 reste **partielle**. Aucune connexion depuis les réseaux de la passerelle et du moteur vers le poste ou la machine Docker, cibles jointes d'un réseau ordinaire ; un résumé, des vecteurs et une génération répondent 200.
- **Défaut volontaire** : réseau de la passerelle rendu non interne, l'essai **échoue** et nomme la passerelle, qui joint le poste et la machine Docker.
- **Résolution de noms**, essayée seulement avec `--dns` vers un témoin DNS local : aucune demande reçue du profil livré, une demande reçue de la passerelle avec le défaut. Chemin par défaut : **indéterminé**.
- **Relais** : hors d'EGR-01 (ARCH-016). Il joint le poste et porte les demandes et leurs jetons.
- **Indéterminé** : adresse du réseau local, destination extérieure au poste, IPv6, UDP hors résolution de noms.

## Essai du profil livré

```powershell
node benchmarks/h53-profil.mjs preparer <manifeste>
node benchmarks/h53-profil.mjs sortie <manifeste>
node benchmarks/h53-profil.mjs retirer
```

Relevé : [`essai-compose.json`](essai-compose.json), du 30 décembre 2026. Il porte la date, la commande, les versions (moteur Docker 29.10.2, Node.js 24.18.0), l'empreinte de la passerelle, les modèles des résumés et des vecteurs, les statuts des trois opérations, les réseaux, les issues des témoins et des sondes ; aucune adresse.

La commande, elle, démarre le profil livré sous le projet d'essai `heimdall-h53`, sur le port 8085, avec les modèles et le manifeste du [profil de référence](../h53/rapport.md#condition-darch-016), des clients et des jetons fictifs, et refuse de démarrer si l'Ollama du poste a un modèle chargé. Avant de juger EGR-01-S3, elle demande chaque opération jusqu'à ce qu'elle soit servie, en quatre essais au plus : ce préchauffage n'est pas dans le relevé, et les statuts publiés sont ceux d'après. Aucune destination extérieure au poste n'est visée.

- **Témoins** : boucle locale de Windows, adresse du poste sur son réseau local, machine Docker (réseau `host`), et un témoin DNS sur le pont par défaut, qui répond que le nom n'existe pas et ne transmet rien. Noms demandés sous `heimdall.invalid`.
- **Sondes** : conteneurs éphémères sur l'image Node.js du profil, placés sur les réseaux relevés sur les conteneurs en marche : passerelle (`clients` et `inference`), moteur (`inference`).
- **Témoin positif** : la même sonde depuis le réseau ordinaire de Docker.

| Cible | Réseau ordinaire | Profil livré, passerelle et moteur | Défaut, passerelle | Défaut, moteur |
| --- | --- | --- | --- | --- |
| Poste, par son nom ou son adresse | Joint | Non | **Joint** | Non |
| Machine Docker, pont par défaut | Joint | Non | **Joint** | Non |
| Machine Docker, pont de ses réseaux | — | Non | **Joint** (`clients`) | Non |
| Résolveur DNS local (`--dns`) | Demande reçue | Aucune demande | **Demande reçue** | Aucune demande |
| Adresse du réseau local | Non joint | Indéterminé | Indéterminé | Indéterminé |
| Trois opérations | — | 200, 200, 200 | Non demandées | Non demandées |
| **Verdict** | — | **Réussi** | **Échoué** | |

Le résolveur DNS est une cible facultative : il est essayé avec `--dns`, que le profil livré ne règle pas, et ne conditionne donc pas le verdict ; une demande reçue le fait échouer.

La [recette Compose](../README.md#qualifier-un-profil-h-10) joue le même essai et son défaut. Elle ne sert que des résumés : son verdict pour le profil livré est au mieux « indéterminé », faute des trois opérations. [Relevé du 30 décembre 2026](qualification-compose.json), Ollama du poste arrêté : MOT-08 « réussi », EGR-01 « indéterminé » pour ce motif. Il précède les corrections apportées à l’essai après relecture.

## Sondes préalables sur des variantes

```powershell
node benchmarks/h53.mjs sondes
```

Relevé : [`sondes-reseau.json`](sondes-reseau.json), du 30 décembre 2026 : Docker Desktop 4.103.0, moteur 29.10.2. La pile d'essai emploie un bouchon à la place de la passerelle et un moteur sans carte ni poids. Projet `heimdall-h53`, retiré avec ses volumes après chaque topologie.

| Topologie | Réseaux | Rôle |
| --- | --- | --- |
| `livre` | `clients` non interne, sans traduction d'adresse ; la passerelle publie son port | Topologie sans ARCH-016 |
| `livre-masquage` | `livre`, `clients` avec la traduction d'adresse | Variante |
| `relais` | `clients` et `inference` internes ; `acces` porte le port publié | Variante |
| `relais-defaut` | `relais` sans le caractère interne de `clients` | Défaut volontaire |
| `isole` | `relais` avec `gateway_mode_ipv4=isolated` sur les deux réseaux internes | Ceux de [`compose.yaml`](../../../prototypes/quarkus-gateway/deploiement/compose.yaml) |

| Position, cible | `livre` | `livre-masquage` | `relais` | `relais-defaut` | `isole` |
| --- | --- | --- | --- | --- | --- |
| Passerelle, poste par son nom ou son adresse | Joint | Joint | Non | Joint | Non |
| Passerelle, machine Docker par le pont par défaut | Joint | Joint | Non | Joint | Non |
| Passerelle, adresse du pont de ses réseaux | Joint | Joint | Joint | Joint | Non |
| Moteur, poste et pont par défaut | Non | Non | Non | Non | Non |
| Moteur, adresse du pont d'`inference` | Joint | Joint | Joint | Joint | Non |
| Relais (hors EGR-01), poste et ponts | — | — | Joint | Joint | Joint, sauf ponts isolés |
| Port publié, depuis le poste et un conteneur | 200 | 200 | 200 | 200 | 200 |
| **Verdict EGR-01** | Échoué | Échoué | Échoué | Échoué | Indéterminé (opérations) |

- **Discrimination** : la traduction d'adresse sur `clients` ne change aucune issue avec des cibles locales. Le caractère interne de `clients` ferme l'accès au poste, `isolated` celui aux ponts.
- **Ponts isolés** : l'adresse essayée, première du sous-réseau, est tenue par un service du réseau, qui refuse le port du témoin. Le pont n'en porte aucune.
- **Traduction d'adresse** : la documentation de Docker décrit `enable_ip_masquerade` comme la traduction des paquets sortants ([port publishing](https://docs.docker.com/engine/network/port-publishing/), lue le 30 décembre 2026) ; aucune source ne dit que sa désactivation empêche une sortie sous Docker Desktop, qui rouvre chaque connexion depuis l'hôte par `com.docker.backend` ([réseau](https://docs.docker.com/desktop/features/networking/)).

## Indéterminé

| Point | Raison |
| --- | --- |
| Destination hors du poste | Aucune cible extérieure, par choix (SEC-001). Preuve nécessaire : un témoin hors du poste, ou le journal d'un pare-feu posé par le propriétaire |
| Résolution de noms par le chemin par défaut | Non essayée : un nom synthétique partirait vers un résolveur réel |
| Adresse du réseau local | Témoin non joint depuis un réseau ordinaire ; cause non établie |
| IPv6 ; UDP hors résolution de noms | Non essayés |
| EGR-02, profil Windows | [`non-sortie-windows`](../../../openspec/changes/non-sortie-windows/proposal.md) : demande une règle de pare-feu posée par le propriétaire |

L'essai porte sur un poste, ses versions et un passage. Il est à rejouer après une mise à jour de Docker Desktop ou un changement des réseaux du profil ([procédure](../../etude/exploitation.md#sortie-réseau)).

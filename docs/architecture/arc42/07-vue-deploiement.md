# 7. Vue de déploiement

> **Version** : 1.10.2  
> **LastUpdate** : 2026-12-29  
> **But** : Décrire les nœuds, les zones réseau et la façon de déployer et de revenir en arrière.

Secret, volumes, démarrage et limites du profil Compose sont détaillés dans les [vues du déploiement](../diagrams/gateway-deployment.md).

## 7.1 Environnements

| Environnement | Usage | Données | Accès | État |
| --- | --- | --- | --- | --- |
| Poste de mesure M0 | Comparer les candidats | Corpus synthétique | Boucle locale, moteur dédié sur 11500 | Existant |
| Applications actuelles | ARGOS, MINOS et JARVIS, chacune avec son conteneur Ollama | Celles de chaque application | Réseau Docker de chaque application | Existant, sans HEIMDALL |
| Windows natif | Profil de référence | Articles d'ARGOS | Boucle locale | Qualifié en H-10 ([rapport](../../benchmarks/m1/qualification-windows.md)) |
| Windows natif, trois applications | [Profil de référence partagé](#profil-de-référence-partagé) | Celles d'ARGOS, de MINOS et de JARVIS | Boucle locale et `host.docker.internal` | Cible, essayée avec des clients synthétiques ([rapport H-33](../../benchmarks/h33/rapport.md)) ; aucune application basculée |
| Docker Compose | Moteur isolé du poste | Articles d'ARGOS | Passerelle seule publiée | Qualifié en H-10 ([rapport](../../benchmarks/m1/qualification-compose.md)), requalifié en H-23 ([rapport](../../benchmarks/h23/rapport.md)) et en H-29 sur les images désignées par le Compose et le Dockerfile ([rapport](../../benchmarks/h29/rapport.md)), puis en H-49 avec des journaux bornés ([rapport](../../benchmarks/h49/rapport.md)) ; sortie réseau non éprouvée par sonde |
| NAS Synology DS1522+ | Facultatif | `Non déterminé` | `Non déterminé` | À qualifier, H-15 |

## 7.2 Profil Windows natif

**Type** : `C4Deployment` · **Portée** : poste de référence · Cible M1 ([ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md))

```mermaid
C4Deployment
    title Diagramme de déploiement — Windows natif

    Deployment_Node(poste, "PC Windows", "Boucle locale 127.0.0.1") {
        Deployment_Node(hoteArgos, "Processus ARGOS", "Java") {
            Container_Ext(argos, "ARGOS", "Application cliente", "Collecte des articles et affiche leur résumé")
        }
        Deployment_Node(jvm, "Processus HEIMDALL", "JVM 21") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
        Deployment_Node(moteur, "Processus Ollama", "GPU NVIDIA") {
            Container_Ext(ollama, "Ollama", "Serveur natif", "Exécute les modèles locaux")
        }
    }

    Rel(argos, passerelle, "Demande un résumé", "HTTP 8085")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")

    UpdateRelStyle(argos, passerelle, $offsetX="-45", $offsetY="50")
    UpdateRelStyle(passerelle, ollama, $offsetX="-45", $offsetY="50")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="3")
```

Ollama démarre avec `OLLAMA_NO_CLOUD=1` : sans cela la passerelle refuse toute inférence. Les autres processus du même utilisateur peuvent toujours joindre Ollama directement. Ce profil suppose un poste de confiance.

### Profil de référence partagé

**Type** : `C4Deployment` · **Portée** : cible, profil Windows natif · **Exigences** : MOT-02, MOT-06

```mermaid
C4Deployment
    title Diagramme de déploiement — profil de référence

    Deployment_Node(poste, "PC Windows", "Boucle locale 127.0.0.1") {
        Deployment_Node(docker, "Docker Desktop", "Projets Compose des applications") {
            Container_Ext(apps, "ARGOS, MINOS, JARVIS", "Applications clientes", "Portent un jeton chacune, sans adresse de moteur")
        }
        Deployment_Node(jvm, "Processus HEIMDALL", "JVM 21, fichier des clients protégé") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
        Deployment_Node(moteur, "Processus Ollama", "GPU NVIDIA, cloud désactivé") {
            Container_Ext(ollama, "Ollama", "Serveur natif", "Exécute les modèles locaux")
        }
    }

    Rel(apps, passerelle, "Demandent une opération permise", "HTTP 8085, host.docker.internal")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434, 127.0.0.1")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="2")
```

- **État** : cible. Les applications y entrent une par une, par [`moteur-unique`](../../../openspec/changes/moteur-unique/tasks.md). Le poste porte quatre moteurs le 27 décembre 2026 ([relevé](../../benchmarks/h33/releve-moteurs.md)).
- **Droits** : un client par application, limité à ses opérations ([réglage](../../etude/exploitation.md#clients-du-profil-de-référence)).
- **Isolation** : un conteneur atteint aussi, sans jeton, un moteur natif qui écoute sur `127.0.0.1` ([essai](../../benchmarks/h33/rapport.md#accès-depuis-un-conteneur), sur le port du banc). Aucune mesure ne l'en empêche ([R-19](../risks/register.md#r-19)).

## 7.3 Profil Docker Compose

**Type** : `C4Deployment` · **Portée** : moteur isolé · **Exigences** : DPL-01 à DPL-04 · Qualifié en H-10, H-23, H-29 et H-49 ([`compose.yaml`](../../../prototypes/quarkus-gateway/deploiement/compose.yaml))

```mermaid
C4Deployment
    title Diagramme de déploiement — Docker Compose

    Deployment_Node(reseauClients, "Réseau clients", "Publié sur 127.0.0.1") {
        Deployment_Node(conteneurArgos, "Conteneur ou processus client", "Docker ou Windows") {
            Container_Ext(argos, "ARGOS", "Application cliente", "Collecte des articles et affiche leur résumé")
        }
        Deployment_Node(conteneurPasserelle, "Conteneur passerelle", "JRE 21, relié aux deux réseaux, clients lus dans un secret, journal borné") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
    }

    Deployment_Node(reseauInference, "Réseau inférence", "Interne, aucun port publié") {
        Deployment_Node(conteneurOllama, "Conteneur moteur", "Docker, journal borné") {
            Container_Ext(ollama, "Ollama", "Serveur en conteneur", "Exécute les modèles locaux")
        }
    }

    Rel(argos, passerelle, "Demande un résumé", "HTTP 8085")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")

    UpdateRelStyle(argos, passerelle, $offsetX="-45", $offsetY="50")
    UpdateRelStyle(passerelle, ollama, $offsetX="-45", $offsetY="50")
    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

La passerelle vise alors le moteur par son nom : ce nom figure dans `heimdall.engine.allowed-hosts`, et le conteneur du moteur porte `OLLAMA_NO_CLOUD=1`. La passerelle écoute sur `127.0.0.1` par défaut. Dans le conteneur, `QUARKUS_HTTP_HOST=0.0.0.0` l'ouvre à l'interface du conteneur ; le port est publié sur `127.0.0.1` de l'hôte seulement. Le réseau `clients`, qui porte ce port, n'a pas de NAT sortant ; le réseau d'inférence est interne ; le moteur ne publie aucun port. Le moteur monte un volume de poids copié depuis l'hôte.

| Propriété | Réalisation | Exigence |
| --- | --- | --- |
| Jetons des clients | Fichier de l'exploitant, hors du dépôt, monté en lecture seule comme secret Compose. L'environnement du conteneur n'en porte que le chemin ; [`demarrer.sh`](../../../prototypes/quarkus-gateway/deploiement/demarrer.sh) refuse de démarrer sans lui | DPL-01 |
| Images | Version complète et empreinte `sha256`, contrôlées par `verify --only=images` | DPL-02 |
| Ressources | Mémoire et nombre de processus bornés pour chaque conteneur ; valeurs et mesures dans le [rapport H-23](../../benchmarks/h23/rapport.md#ressources) | DPL-03 |
| Journaux | Pilote `json-file` de Docker : trois fichiers de 10 Mio au plus pour chaque conteneur, copie des poids et recette comprises ([relevé](../../benchmarks/h49/rapport.md#journaux)). Le profil Windows natif n'a pas ce pilote | DPL-04 |
| Santé | L'image et le Compose interrogent `/health/live` ; `/health/ready` dépend du moteur | — |
| Comptes | Passerelle : utilisateur 10001. Moteur et copie des poids : root sans aucune capacité ([essai](../../benchmarks/h23/rapport.md#exécution-sans-root)) | — |

## 7.4 Protocoles et flux réseau

| Source | Destination | Protocole | Port | Chiffré | Authentifié |
| --- | --- | --- | --- | --- | --- |
| ARGOS | Passerelle | HTTP | 8085 | Non, boucle locale | Jeton porteur |
| Exploitant | Passerelle, sondes | HTTP | 8085 | Non, boucle locale | Non |
| Passerelle | Ollama | HTTP | 11434 | Non, local | Non |
| Application en conteneur, cible | Passerelle native, par `host.docker.internal` | HTTP | 8085 | Non, local | Jeton porteur |

La passerelle appelle `/api/status` et `/api/ps` pour toute opération, `/api/show`, `/api/generate` et `/api/chat` pour les textes, `/api/embed` pour les vecteurs, `/api/tags` et `/api/version` pour les vecteurs et les profils publiés.

`localhost` désigne l'hôte depuis Windows, le conteneur depuis un conteneur, et dépend du mode réseau depuis WSL. Sous Docker Desktop, `host.docker.internal` atteint depuis un conteneur une passerelle qui écoute sur `127.0.0.1` de l'hôte ([qualification](../../benchmarks/m1/qualification.md#adresse-découte-face-à-un-argos-en-conteneur)). Ce nom figure dans les [hôtes acceptés](../../benchmarks/h24/rapport.md#hôtes-acceptés) ; la passerelle du poste répond 400 à tout autre nom étranger à la boucle locale.

## 7.5 Déploiement et retour arrière

| | |
| --- | --- |
| **Artefact déployé** | `prototypes/quarkus-gateway/target/quarkus-app/`, construit sur le poste ; sous Compose, l'image `heimdall-gateway`, construite sur un JRE |
| **Artefact publié** | À chaque étiquette de version, une archive, le jar du client et une image `ghcr.io` désignée par son empreinte ([ARCH-014](../adr/ARCH-014-publication-des-artefacts.md), [contenu](../../developer/versions.md#publier-une-version)). Aucune version publiée à ce jour ; le Compose construit l'image sur le poste par défaut |
| **Procédure** | [Guide d'exploitation](../../etude/exploitation.md) |
| **Interruption de service** | Oui, une seule instance ; les clients continuent sans résumé |
| **Retour arrière** | Avant une mise à jour, garder l'image ou le dossier en service sous le nom de son commit. Pour revenir : arrêter la passerelle, ce qui ferme sa file, retirer les clés que la version antérieure ne connaît pas, puis relancer son artefact. Le moteur et le Compose ne reviennent pas avec l'image ([procédure](../../etude/exploitation.md#revenir-à-la-version-précédente), [rejouée sous Compose](../../benchmarks/h49/rapport.md#retour-à-la-version-précédente)). À défaut, chaque application rétablit son fournisseur direct |
| **Migration de données** | Aucune : la passerelle ne stocke rien |

### Traçabilité

| Élément | Preuve | Hypothèse | Risque |
| --- | --- | --- | --- |
| Ports et adresses | `prototypes/quarkus-gateway/src/main/resources/application.properties` | — | — |
| Artefacts publiés | `.github/workflows/publication.yml`, `scripts/publication/`, [répétition locale](../../benchmarks/h42/rapport.md) | Hypothèse à valider : le workflow publie. Preuve nécessaire : la première étiquette du propriétaire | — |
| Profil de référence partagé | [Rapport H-33](../../benchmarks/h33/rapport.md), clients synthétiques | Hypothèse à valider : la charge des applications réelles tient dans ce profil. Preuve nécessaire : la charge rejouée par `moteur-unique` | [R-16](../risks/register.md#r-16), [R-17](../risks/register.md#r-17), [R-19](../risks/register.md#r-19) |
| ARGOS sur l'hôte | — | La [recette](../../benchmarks/m1/recette-argos.md) lance ARGOS en processus Windows. Hypothèse à valider : un ARGOS en conteneur joint la passerelle par un hôte déclaré dans `ARGOS_IA_HEIMDALL_HOTES_HTTP`. Preuve nécessaire : essai sur ce profil d'ARGOS | — |
| Compose | `prototypes/quarkus-gateway/deploiement/compose.yaml`, `prototypes/quarkus-gateway/Dockerfile`, [rapport H-10](../../benchmarks/m1/qualification-compose.md), [rapport H-23](../../benchmarks/h23/rapport.md), [rapport H-29](../../benchmarks/h29/rapport.md), [rapport H-49](../../benchmarks/h49/rapport.md) | Hypothèse à valider : absence de route sortante. Preuve nécessaire : essai avec un pare-feu sortant ou un poste hors réseau | [D-05](../risks/register.md#d-05) |

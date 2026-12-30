# 7. Vue de déploiement

> **Version** : 1.11.1  
> **LastUpdate** : 2026-12-30  
> **But** : Décrire les nœuds, les zones réseau et la façon de déployer et de revenir en arrière.

Secret, volumes, démarrage et limites du profil Compose sont détaillés dans les [vues du déploiement](../diagrams/gateway-deployment.md).

## 7.1 Environnements

| Environnement | Usage | Données | Accès | État |
| --- | --- | --- | --- | --- |
| Poste de mesure M0 | Comparer les candidats | Corpus synthétique | Boucle locale, moteur dédié sur 11500 | Existant |
| Applications actuelles | ARGOS, MINOS et JARVIS, chacune avec son conteneur Ollama | Celles de chaque application | Réseau Docker de chaque application | Existant, sans HEIMDALL |
| Windows natif | Profil de référence | Articles d'ARGOS | Boucle locale | Qualifié en H-10 ([rapport](../../benchmarks/m1/qualification-windows.md)) |
| Docker Compose, trois applications | [Profil de référence partagé](#profil-de-référence-partagé) | Celles d'ARGOS, de MINOS et de JARVIS | `host.docker.internal` et boucle locale, par le relais | Cible, essayée avec des clients synthétiques ([rapport H-53](../../benchmarks/h53/rapport.md#condition-darch-016)) ; aucune application basculée |
| Docker Compose | Moteur isolé du poste | Articles d'ARGOS | Relais seul publié | Qualifié en H-10 ([rapport](../../benchmarks/m1/qualification-compose.md)), requalifié en H-23 ([rapport](../../benchmarks/h23/rapport.md)) et en H-29 sur les images désignées par le Compose et le Dockerfile ([rapport](../../benchmarks/h29/rapport.md)), puis en H-49 avec des journaux bornés ([rapport](../../benchmarks/h49/rapport.md)) et en H-53 avec les réseaux d'ARCH-016 ([rapport](../../benchmarks/h53/rapport.md#recette-compose)) ; aucune sortie vers le poste ni la machine Docker à l'essai H-54 ([rapport](../../benchmarks/h54/rapport.md)) |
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

## 7.3 Profil Docker Compose

**Type** : `C4Deployment` · **Portée** : moteur isolé · **Exigences** : DPL-01 à DPL-04, MOT-08 · Qualifié en H-10, H-23, H-29, H-49 et H-53 ([`compose.yaml`](../../../prototypes/quarkus-gateway/deploiement/compose.yaml))

```mermaid
C4Deployment
    title Diagramme de déploiement — Docker Compose

    Deployment_Node(hote, "Poste", "Windows, Docker Desktop") {
        Container_Ext(argos, "ARGOS", "Application cliente", "Collecte des articles et affiche leur résumé")
    }

    Deployment_Node(reseauAcces, "Réseau acces", "Port publié sur 127.0.0.1, sans NAT sortant") {
        Deployment_Node(conteneurRelais, "Conteneur relais", "Node.js, relié à acces et clients, journal borné") {
            Container(relais, "Relais", "Node.js", "Publie la passerelle, destination fixe, ne garde rien")
        }
    }

    Deployment_Node(reseauClients, "Réseau clients", "Interne, pont sans adresse") {
        Deployment_Node(conteneurPasserelle, "Conteneur passerelle", "JRE 21, relié à clients et inference, clients lus dans un secret, journal borné") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
    }

    Deployment_Node(reseauInference, "Réseau inference", "Interne, pont sans adresse, aucun port publié") {
        Deployment_Node(conteneurOllama, "Conteneur moteur", "Docker, journal borné") {
            Container_Ext(ollama, "Ollama", "Serveur en conteneur", "Exécute les modèles locaux")
        }
    }

    Rel(argos, relais, "Demande un résumé", "HTTP 8085")
    Rel(relais, passerelle, "Porte la demande", "TCP 8085")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

La passerelle vise alors le moteur par son nom : ce nom figure dans `heimdall.engine.allowed-hosts`, et le conteneur du moteur porte `OLLAMA_NO_CLOUD=1`. La passerelle écoute sur `127.0.0.1` par défaut. Dans le conteneur, `QUARKUS_HTTP_HOST=0.0.0.0` l'ouvre à l'interface du conteneur. Les réseaux `clients` et `inference` sont internes et leurs ponts n'ont pas d'adresse ; seul le [relais](../../../prototypes/quarkus-gateway/deploiement/relais.mjs) est sur `acces`, qui porte le port publié sur `127.0.0.1` de l'hôte. Le relais joint le poste et voit passer demandes et jetons : il est le seul composant hors d'EGR-01 ([ARCH-016](../adr/ARCH-016-moteur-hors-de-portee-des-applications.md)). Le moteur ne publie aucun port et monte un volume de poids copié depuis l'hôte. Les manifestes de profils sont montés en lecture seule.

| Propriété | Réalisation | Exigence |
| --- | --- | --- |
| Jetons des clients | Fichier de l'exploitant, hors du dépôt, monté en lecture seule comme secret Compose. L'environnement du conteneur n'en porte que le chemin ; [`demarrer.sh`](../../../prototypes/quarkus-gateway/deploiement/demarrer.sh) refuse de démarrer sans lui | DPL-01 |
| Images | Version complète et empreinte `sha256`, contrôlées par `verify --only=images` | DPL-02 |
| Ressources | Mémoire et nombre de processus bornés pour chaque conteneur ; valeurs et mesures dans le [rapport H-23](../../benchmarks/h23/rapport.md#ressources) | DPL-03 |
| Journaux | Pilote `json-file` de Docker : trois fichiers de 10 Mio au plus pour chaque conteneur, copie des poids et recette comprises ([relevé](../../benchmarks/h49/rapport.md#journaux)). Le profil Windows natif n'a pas ce pilote | DPL-04 |
| Santé | L'image et le Compose interrogent `/health/live` ; `/health/ready` dépend du moteur | — |
| Comptes | Passerelle : utilisateur 10001. Moteur et copie des poids : root sans aucune capacité ([essai](../../benchmarks/h23/rapport.md#exécution-sans-root)) | — |

### Profil de référence partagé

**Type** : `C4Deployment` · **Portée** : cible, profil Docker Compose · **Exigences** : MOT-02, MOT-06, MOT-08 · [ARCH-016](../adr/ARCH-016-moteur-hors-de-portee-des-applications.md)

```mermaid
C4Deployment
    title Diagramme de déploiement — profil de référence

    Deployment_Node(poste, "PC Windows", "Docker Desktop, Ollama du poste arrêté") {
        Deployment_Node(docker, "Projets Compose des applications", "Docker") {
            Container_Ext(apps, "ARGOS, MINOS, JARVIS", "Applications clientes", "Portent un jeton chacune, sans adresse de moteur")
        }
        Deployment_Node(projet, "Projet heimdall", "Docker Compose") {
            Container(relais, "Relais", "Node.js", "Publie la passerelle, destination fixe")
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
            Container_Ext(ollama, "Ollama", "Serveur en conteneur, GPU NVIDIA", "Exécute les modèles locaux, cloud désactivé")
        }
    }

    Rel(apps, relais, "Demandent une opération permise", "HTTP 8085, host.docker.internal")
    Rel(relais, passerelle, "Porte la demande", "TCP 8085")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="2")
```

- **État** : cible. Les trois modèles, le manifeste d'Alfred et trois clients synthétiques sont essayés sur le profil du poste ([condition d'ARCH-016](../../benchmarks/h53/rapport.md#condition-darch-016)). Les applications y entrent une par une, par [`moteur-unique`](../../../openspec/changes/moteur-unique/tasks.md). Le poste porte quatre moteurs le 27 décembre 2026 ([relevé](../../benchmarks/h33/releve-moteurs.md)).
- **Droits** : un client par application, limité à ses opérations ([réglage](../../etude/exploitation.md#clients-du-profil-de-référence)).
- **Isolation** : un conteneur d'application n'obtient aucune réponse du moteur du profil (MOT-08). L'Ollama installé sur Windows, s'il tourne, lui répond sans jeton ([R-19](../risks/register.md#r-19)).

## 7.4 Protocoles et flux réseau

| Source | Destination | Protocole | Port | Chiffré | Authentifié |
| --- | --- | --- | --- | --- | --- |
| ARGOS | Passerelle, par le relais sous Compose | HTTP | 8085 | Non, boucle locale | Jeton porteur |
| Exploitant | Passerelle, sondes | HTTP | 8085 | Non, boucle locale | Non |
| Passerelle | Ollama | HTTP | 11434 | Non, local | Non |
| Application en conteneur, cible | Relais, par `host.docker.internal` | HTTP | 8085 | Non, local | Jeton porteur |
| Relais | Passerelle | TCP | 8085 | Non, réseau interne | Aucune : le jeton passe |

La passerelle appelle `/api/status` et `/api/ps` pour toute opération, `/api/show`, `/api/generate` et `/api/chat` pour les textes, `/api/embed` pour les vecteurs, `/api/tags` et `/api/version` pour les vecteurs et les profils publiés.

`localhost` désigne l'hôte depuis Windows, le conteneur depuis un conteneur, et dépend du mode réseau depuis WSL. Sous Docker Desktop, `host.docker.internal` atteint depuis un conteneur un port publié ou écouté sur `127.0.0.1` de l'hôte ([qualification](../../benchmarks/m1/qualification.md#adresse-découte-face-à-un-argos-en-conteneur)). Ce nom figure dans les [hôtes acceptés](../../benchmarks/h24/rapport.md#hôtes-acceptés) ; la passerelle du poste répond 400 à tout autre nom étranger à la boucle locale.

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
| Profil de référence partagé | [Rapport H-33](../../benchmarks/h33/rapport.md) et [rapport H-53](../../benchmarks/h53/rapport.md#condition-darch-016), clients synthétiques | Hypothèse à valider : la charge des applications réelles tient dans ce profil. Preuve nécessaire : la charge rejouée par `moteur-unique` | [R-16](../risks/register.md#r-16), [R-17](../risks/register.md#r-17), [R-19](../risks/register.md#r-19) |
| ARGOS sur l'hôte | — | La [recette](../../benchmarks/m1/recette-argos.md) lance ARGOS en processus Windows. Hypothèse à valider : un ARGOS en conteneur joint la passerelle par un hôte déclaré dans `ARGOS_IA_HEIMDALL_HOTES_HTTP`. Preuve nécessaire : essai sur ce profil d'ARGOS | — |
| Compose | `prototypes/quarkus-gateway/deploiement/compose.yaml`, `prototypes/quarkus-gateway/deploiement/relais.mjs`, `prototypes/quarkus-gateway/Dockerfile`, [rapport H-53](../../benchmarks/h53/rapport.md), [rapport H-10](../../benchmarks/m1/qualification-compose.md), [rapport H-23](../../benchmarks/h23/rapport.md), [rapport H-29](../../benchmarks/h29/rapport.md), [rapport H-49](../../benchmarks/h49/rapport.md), [essai de sortie H-54](../../benchmarks/h54/rapport.md) | Hypothèse à valider : aucune destination extérieure au poste n'est joignable. Preuve nécessaire : un témoin hors du poste ou le journal d'un pare-feu sortant | [R-05](../risks/register.md#r-05) |

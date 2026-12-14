# 7. Vue de déploiement

> **Version** : 1.3.0  
> **LastUpdate** : 2026-12-14  
> **But** : Décrire les nœuds, les zones réseau et la façon de déployer et de revenir en arrière.

## 7.1 Environnements

| Environnement | Usage | Données | Accès | État |
| --- | --- | --- | --- | --- |
| Poste de mesure M0 | Comparer les candidats | Corpus synthétique | Boucle locale, moteur dédié sur 11500 | Existant |
| Applications actuelles | ARGOS, MINOS et JARVIS, chacune avec son conteneur Ollama | Celles de chaque application | Réseau Docker de chaque application | Existant, sans HEIMDALL |
| Windows natif | Profil de référence | Articles d'ARGOS | Boucle locale | Cible, H-10 |
| Docker Compose | Moteur isolé du poste | Articles d'ARGOS | Passerelle seule publiée | Cible, H-10 |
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

**Type** : `C4Deployment` · **Portée** : moteur isolé · Cible M1 (H-10), jamais exécutée

```mermaid
C4Deployment
    title Diagramme de déploiement — Docker Compose

    Deployment_Node(reseauClients, "Réseau clients", "Publié sur 127.0.0.1") {
        Deployment_Node(conteneurArgos, "Conteneur ou processus client", "Docker ou Windows") {
            Container_Ext(argos, "ARGOS", "Application cliente", "Collecte des articles et affiche leur résumé")
        }
        Deployment_Node(conteneurPasserelle, "Conteneur passerelle", "Relié aux deux réseaux") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
    }

    Deployment_Node(reseauInference, "Réseau inférence", "Interne, aucun port publié") {
        Deployment_Node(conteneurOllama, "Conteneur moteur", "Docker") {
            Container_Ext(ollama, "Ollama", "Serveur en conteneur", "Exécute les modèles locaux")
        }
    }

    Rel(argos, passerelle, "Demande un résumé", "HTTP 8085")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")

    UpdateRelStyle(argos, passerelle, $offsetX="-45", $offsetY="50")
    UpdateRelStyle(passerelle, ollama, $offsetX="-45", $offsetY="50")
    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

La passerelle vise alors le moteur par son nom : ce nom figure dans `heimdall.engine.allowed-hosts`, et le conteneur du moteur porte `OLLAMA_NO_CLOUD=1`. La passerelle écoute sur `127.0.0.1` par défaut ; son adresse dans le conteneur et sa publication restent à qualifier en H-10.

## 7.4 Protocoles et flux réseau

| Source | Destination | Protocole | Port | Chiffré | Authentifié |
| --- | --- | --- | --- | --- | --- |
| ARGOS | Passerelle | HTTP | 8085 | Non, boucle locale | Jeton porteur |
| Exploitant | Passerelle, sondes | HTTP | 8085 | Non, boucle locale | Non |
| Passerelle | Ollama | HTTP | 11434 | Non, local | Non |

La passerelle appelle `/api/status`, `/api/generate`, `/api/ps` et `/api/chat`.

`localhost` désigne l'hôte depuis Windows, le conteneur depuis un conteneur, et dépend du mode réseau depuis WSL. Joindre l'hôte depuis un conteneur demande une adresse dédiée, à qualifier en H-10.

## 7.5 Déploiement et retour arrière

| | |
| --- | --- |
| **Artefact déployé** | `prototypes/quarkus-gateway/target/quarkus-app/`, construit sur le poste. Empaquetage distribué : `Non déterminé` |
| **Procédure** | [Guide d'exploitation](../../etude/exploitation.md) |
| **Interruption de service** | Oui, une seule instance ; les clients continuent sans résumé |
| **Retour arrière** | Suspendre les admissions, rétablir le fournisseur direct des clients, restaurer les versions |
| **Migration de données** | Aucune : la passerelle ne stocke rien |

### Traçabilité

| Élément | Preuve | Hypothèse | Risque |
| --- | --- | --- | --- |
| Ports et adresses | `prototypes/quarkus-gateway/src/main/resources/application.properties` | — | — |
| ARGOS sur l'hôte | — | Hypothèse à valider : ARGOS lancé en processus Windows. Il tourne en conteneur le 13 décembre 2026 ([relevé](../../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste)). Preuve nécessaire : choix du profil en H-10 | — |
| Compose | Aucun fichier | Hypothèse à valider : isolation effective. Preuve nécessaire : essai H-10 | [D-05](../risks/register.md#d-05) |

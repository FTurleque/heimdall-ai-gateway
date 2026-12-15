# 7. Vue de déploiement

> **Version** : 1.4.0  
> **LastUpdate** : 2026-12-15  
> **But** : Décrire les nœuds, les zones réseau et la façon de déployer et de revenir en arrière.

## 7.1 Environnements

| Environnement | Usage | Données | Accès | État |
| --- | --- | --- | --- | --- |
| Poste de mesure M0 | Comparer les candidats | Corpus synthétique | Boucle locale, moteur dédié sur 11500 | Existant |
| Applications actuelles | ARGOS, MINOS et JARVIS, chacune avec son conteneur Ollama | Celles de chaque application | Réseau Docker de chaque application | Existant, sans HEIMDALL |
| Windows natif | Profil de référence | Articles d'ARGOS | Boucle locale | Qualifié en H-10 ([rapport](../../benchmarks/m1/qualification-windows.md)) |
| Docker Compose | Moteur isolé du poste | Articles d'ARGOS | Passerelle seule publiée | Qualifié en H-10 ([rapport](../../benchmarks/m1/qualification-compose.md)) ; sortie réseau non éprouvée par sonde |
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

**Type** : `C4Deployment` · **Portée** : moteur isolé · Qualifié en H-10 ([`compose.yaml`](../../../prototypes/quarkus-gateway/deploiement/compose.yaml))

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

La passerelle vise alors le moteur par son nom : ce nom figure dans `heimdall.engine.allowed-hosts`, et le conteneur du moteur porte `OLLAMA_NO_CLOUD=1`. La passerelle écoute sur `127.0.0.1` par défaut. Dans le conteneur, `QUARKUS_HTTP_HOST=0.0.0.0` l'ouvre à l'interface du conteneur ; le port est publié sur `127.0.0.1` de l'hôte seulement. Le réseau `clients`, qui porte ce port, n'a pas de NAT sortant ; le réseau d'inférence est interne ; le moteur ne publie aucun port. Le moteur monte un volume de poids copié depuis l'hôte.

## 7.4 Protocoles et flux réseau

| Source | Destination | Protocole | Port | Chiffré | Authentifié |
| --- | --- | --- | --- | --- | --- |
| ARGOS | Passerelle | HTTP | 8085 | Non, boucle locale | Jeton porteur |
| Exploitant | Passerelle, sondes | HTTP | 8085 | Non, boucle locale | Non |
| Passerelle | Ollama | HTTP | 11434 | Non, local | Non |

La passerelle appelle `/api/status`, `/api/generate`, `/api/ps` et `/api/chat`.

`localhost` désigne l'hôte depuis Windows, le conteneur depuis un conteneur, et dépend du mode réseau depuis WSL. Sous Docker Desktop, `host.docker.internal` atteint depuis un conteneur une passerelle qui écoute sur `127.0.0.1` de l'hôte ([qualification](../../benchmarks/m1/qualification.md#adresse-découte-face-à-un-argos-en-conteneur)).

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
| ARGOS sur l'hôte | — | Hypothèse à valider : ARGOS lancé en processus Windows. Il tourne en conteneur le 13 décembre 2026 ([relevé](../../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste)) et son adaptateur n'admet `http` que vers la boucle locale. Preuve nécessaire : choix du profil d'ARGOS et modification de son adaptateur | — |
| Compose | `prototypes/quarkus-gateway/deploiement/compose.yaml`, [rapport](../../benchmarks/m1/qualification-compose.md) | Hypothèse à valider : absence de route sortante. Preuve nécessaire : essai avec un pare-feu sortant ou un poste hors réseau | [D-05](../risks/register.md#d-05) |

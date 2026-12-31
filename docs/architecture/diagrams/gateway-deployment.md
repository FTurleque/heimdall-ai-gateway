# Vues — déploiement de la passerelle

> **Version** : 1.2.1  
> **LastUpdate** : 2026-12-31  
> **But** : Détailler, en UML et C4, la protection des jetons, les images, les limites et les journaux du profil Compose.

Capacité : [`gateway-deployment`](../../../openspec/specs/gateway-deployment/spec.md) (DPL-01 à DPL-04). Parties : Déploiement, Contrôles et CI. Sources : `prototypes/quarkus-gateway/deploiement/` et `scripts/foundation/verify.mjs`.

| Vue | Où |
| --- | --- |
| Déploiement (C4) | [Chapitre 7](../arc42/07-vue-deploiement.md#73-profil-docker-compose) pour les réseaux, le relais et la borne des journaux ; [Déploiement : secret et volumes](#déploiement--secret-et-volumes) pour le secret et les volumes |
| Séquence avec refus | [Séquence : démarrage du profil](#séquence--démarrage-du-profil) |
| Activité | [Activité : contrôle d'une image](#activité--contrôle-dune-image) |
| États | [États : jugement des limites](#états--jugement-des-limites) |
| Composants | [Accès au moteur](../arc42/05-vue-blocs.md#accès-au-moteur-sous-compose) |
| Contexte | [Chapitre 3](../arc42/03-contexte-perimetre.md) : inchangé par le profil |
| Classes, paquets | Non applicable : scripts et configuration, sans type Java |
| Cas d'utilisation | Non applicable : l'exploitant est le seul acteur |
| Stockage | Non applicable : le volume des poids est un cache, sans donnée métier |

## Déploiement : secret et volumes

**Question** : Où vivent les jetons et les poids ?

**Type** : `C4Deployment` · **Portée** : profil Compose, existant · **Exigences** : DPL-01, DPL-03

```mermaid
C4Deployment
    title Profil Compose — secret et volumes

    Deployment_Node(hote, "Poste", "Windows, Docker Desktop") {
        Container_Ext(fichierClients, "Fichier des clients", "clients.properties", "Jetons et droits, hors du dépôt")
        Container_Ext(poidsHote, "Modèles de l'hôte", "Dossier Ollama", "Poids déjà présents, lecture seule")
        Deployment_Node(conteneurPasserelle, "Conteneur passerelle", "1 Gio, 256 processus") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
        Deployment_Node(conteneurCopie, "Conteneur chargement-poids", "256 Mio, 64 processus") {
            Container(copie, "Copie des poids", "Profil outils", "Copie un modèle une fois")
        }
        Deployment_Node(conteneurOllama, "Conteneur moteur", "12 Gio, 256 processus") {
            Container_Ext(ollama, "Ollama", "Serveur en conteneur", "Exécute les modèles locaux")
        }
        Deployment_Node(conteneurRelais, "Conteneur relais", "256 Mio, 64 processus") {
            Container(relais, "Relais", "Node.js", "Publie la passerelle, destination fixe")
        }
        ContainerDb(volumeModeles, "Volume heimdall_modeles", "Docker", "Poids lus par le moteur")
    }

    Rel(passerelle, fichierClients, "Lit au démarrage", "Secret monté")
    Rel(copie, poidsHote, "Lit")
    Rel(copie, volumeModeles, "Écrit")
    Rel(ollama, volumeModeles, "Lit")
    Rel(relais, passerelle, "Porte la demande", "TCP 8085")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

L'environnement du conteneur ne porte que le chemin du secret : `docker inspect` ne montre aucun jeton. Qui pilote Docker peut encore lire le fichier dans le conteneur.

## Séquence : démarrage du profil

**Question** : Que se passe-t-il au démarrage ?

**Type** : `sequenceDiagram` (UML) · **Portée** : profil Compose, existant · **Exigences** : DPL-01

```mermaid
sequenceDiagram
    autonumber
    actor exploitant as Exploitant
    participant compose as Docker Compose
    participant demarrer as demarrer.sh
    participant passerelle as Passerelle
    participant relais as Relais

    exploitant->>compose: up --build --wait
    alt Variable HEIMDALL_CLIENTS_FILE absente
        compose-->>exploitant: Arrêt, variable nommée
    else Chemin sans fichier
        compose->>demarrer: Monte un dossier vide
        demarrer-->>compose: Code 1, chemin nommé au journal
        compose-->>exploitant: Code d'erreur
    else Fichier lisible
        compose->>demarrer: Monte le secret en lecture seule
        compose->>relais: Démarre avec la passerelle, publie le port
        demarrer->>passerelle: Lance la JVM
        passerelle->>passerelle: Lit les clients
        compose->>passerelle: GET /health/live
        passerelle-->>compose: 200
        compose-->>exploitant: Prêt à servir
    end
```

Sans le contrôle de `demarrer.sh`, un mauvais chemin donnerait une passerelle active qui ne connaît aucun client. La sonde de Compose lit la vivacité ; l'exploitant attend `/health/ready` avant le premier client.

## Activité : contrôle d'une image

**Question** : Une image est-elle acceptée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : contrôle `images` de `verify`, existant · **Exigences** : DPL-02

```mermaid
flowchart TD
    debut(["Compose et Dockerfile"]) --> origine{"Construite par le dépôt ?"}
    origine -->|Oui| enligne{"Dockerfile en ligne ?"}
    enligne -->|Oui| refus["Contrôle en échec, image nommée"]
    enligne -->|Non| lit["Lit les images du Dockerfile"]
    origine -->|Non| version{"Version complète ?"}
    lit --> version
    version -->|Non| refus
    version -->|Oui| empreinte{"Empreinte sha256 complète ?"}
    empreinte -->|Non| refus
    empreinte -->|Oui| fin(["Image acceptée"])
```

Une variable, une étiquette flottante ou une empreinte absente échouent toutes : ce qui est qualifié est ce qui s'exécute.

## États : jugement des limites

**Question** : Comment une limite est-elle jugée ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : recette Compose, `resourceVerdict` · **Exigences** : DPL-03

```mermaid
stateDiagram-v2
    state "À juger" as juger
    state "Échoué" as echoue
    state "Indéterminé" as indetermine
    state "Réussi" as reussi
    [*] --> juger: résumé T01 joué
    juger --> echoue: limite absente, arrêt pour mémoire ou T01 échoué
    juger --> indetermine: relevé manquant
    juger --> reussi: tout relevé, borné et sans arrêt
    echoue --> [*]
    indetermine --> [*]
    reussi --> [*]
```

Un relevé manquant ne vaut pas réussite. La borne des journaux (DPL-04) suit la même règle, par `containerLogBound` et `logVerdict` : une taille ou un nombre de fichiers absent échoue, un conteneur non relevé est indéterminé, et tous doivent réussir.

## Preuves

`verify --only=images`, [tests négatifs](../../../scripts/foundation/tests/negative.test.mjs), [`qualification.test.mjs`](../../../benchmarks/tests/qualification.test.mjs), [rapport H-23](../../benchmarks/h23/rapport.md), [rapport H-29](../../benchmarks/h29/rapport.md), [rapport H-49](../../benchmarks/h49/rapport.md). Lecture du secret sous Linux par l'utilisateur 10001 : indéterminée.

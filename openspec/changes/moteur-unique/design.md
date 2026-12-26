# Design

**Profil** : complet

## Context

[Existant vérifié] Usages du moteur, lus dans le code des applications le 25 décembre 2026 (`docs/etude/integration.md`) :

| Application | Usage | Appel direct actuel | Opération de HEIMDALL |
| --- | --- | --- | --- |
| ARGOS | `resume-alerte`, `resume-actualite`, `resume-avis` | `POST /api/chat` | `POST /v1/summaries`, option désactivée par défaut |
| ARGOS | `analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire`, `suggestion-standard` | `POST /api/chat` avec consigne et schéma | `POST /v1/generations` (`generation-locale`) |
| MINOS | Vecteurs d'indexation et de requête | `POST /api/embed`, un texte par appel | `POST /v1/vectors` (`qualification-minos`) |
| JARVIS | Vecteurs d'indexation et de requête | `POST /api/embed`, un texte par appel | `POST /v1/vectors` (`qualification-jarvis`) |
| JARVIS | Génération « Approfondir » | `POST /api/generate` | `POST /v1/generations` (`qualification-jarvis`) |
| JARVIS | Sonde avant chaque génération | `GET /api/tags` | `GET /health/ready` |

[Existant vérifié] La passerelle native écoute sur `127.0.0.1:8085` et accepte les noms `127.0.0.1`, `localhost` et `host.docker.internal` (`docs/benchmarks/h24/rapport.md`). Le fichier des clients porte, par application, jeton, opérations, file et quota (`docs/etude/exploitation.md`).

[Existant vérifié] Obstacles relevés chez les applications :

- le Compose de JARVIS publie le port 11434 de l'hôte et fait dépendre ses services de son moteur ;
- le conteneur `minos-mcp` n'est relié qu'à un réseau interne, sans route vers l'hôte, et le fournisseur de MINOS refuse `host.docker.internal` ;
- ARGOS garde quatre tâches sur son moteur et un service de téléchargement de modèles, second processus Ollama.

## Goals / Non-Goals

**Goals:** un moteur, trois clients, une bascule par application, réversible jusqu'au retrait de son moteur embarqué.

**Non-Goals:** haute disponibilité ; moteur hors du PC ; priorité d'une application sur une autre.

## Composants et contrats

| Bloc | Emplacement | Responsabilité |
| --- | --- | --- |
| Ollama natif | PC de référence | Seul moteur, en boucle locale, cloud désactivé |
| Passerelle native | PC de référence | Seul appelant du moteur |
| Fichier des clients | Hors dépôt, protégé | Un jeton, des opérations, une file et un quota par application |
| Fournisseur HEIMDALL d'ARGOS | Dépôt d'ARGOS | Route les sept tâches, résumés et générations |
| Profils de Watchtower | Moteur unique | Installés une fois par l'exploitant ; désignés par la route d'une application |
| Banc | `benchmarks/` | Charge mixte, changement de modèle, T05 et T10 par application |

Clients du profil de référence (valeurs fictives pour les jetons) :

```properties
heimdall.clients.argos.token=<jeton>
heimdall.clients.argos.operations=summary,generation
heimdall.clients.minos.token=<autre jeton>
heimdall.clients.minos.operations=vectors
heimdall.clients.jarvis.token=<troisième jeton>
heimdall.clients.jarvis.operations=vectors,generation
```

Usages de génération du profil de référence, chacun avec sa route (`generation-locale`, D8) : `analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire` et `suggestion-standard` pour ARGOS, qui garde ainsi un modèle et une borne de sortie par tâche ; `approfondir` et `raisonnement` pour JARVIS, qui garde ses deux profils.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Par quels blocs ARGOS atteint-il la passerelle ? | Déploiement ; ARGOS | MOT-03 | `docs/etude/integration.md` |
| Séquence | UML | Que devient une tâche d'ARGOS ? | Déploiement ; ARGOS | MOT-03, MOT-04 | `docs/etude/integration.md` |
| Classes | UML | Non applicable : aucun type de HEIMDALL ne change ; ceux d'ARGOS se décrivent dans son dépôt | — | — | — |
| États | UML | Par quels états passe une application ? | Déploiement | MOT-01, MOT-04, MOT-05 | `docs/etude/exploitation.md` |
| Activité | flowchart, adaptation UML | Le moteur embarqué peut-il être retiré ? | Déploiement | MOT-01, MOT-05 | `docs/etude/exploitation.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun paquet de HEIMDALL ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : la vue de `generation-locale` montre les trois applications et leurs opérations | — | — | — |
| Déploiement | C4 | Où s'exécutent le moteur, la passerelle et les applications ? | Déploiement | MOT-01, MOT-02 | `docs/architecture/arc42/07-vue-deploiement.md` |
| Contexte | C4 | Quelles applications passent par HEIMDALL ? | Déploiement | MOT-01, MOT-02, MOT-06 | `docs/architecture/arc42/03-contexte-perimetre.md` |
| Stockage | entité-relation | Non applicable : aucun stockage ne s'ajoute ; les index restent chez MINOS et JARVIS | — | — | — |

### Quelles applications passent par HEIMDALL ?

**Type** : `C4Context` · **Portée** : cible · **Exigences** : MOT-01, MOT-02, MOT-06

```mermaid
C4Context
    title Diagramme de contexte — moteur mutualisé

    System_Ext(argos, "ARGOS", "Collecte des articles et affiche leur résumé")
    System_Ext(minos, "MINOS", "Recherche sémantique dans le code")
    System_Ext(jarvis, "JARVIS", "Recherche documentaire et conversation")

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")
    System(heimdall, "HEIMDALL", "Contrôle l'accès des applications au moteur")

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    System_Ext(watchtower, "Watchtower", "Publie et qualifie les profils de modèles")

    Rel(exploitant, heimdall, "Configure et surveille", "fichier local, HTTP")
    Rel(exploitant, ollama, "Installe et qualifie les modèles", "ligne de commande")
    Rel(watchtower, ollama, "Crée chaque profil une fois", "ligne de commande")
    Rel(heimdall, watchtower, "Lit le manifeste d'un profil", "fichier local")
    Rel(argos, heimdall, "Demande un résumé ou une génération", "HTTP/JSON")
    Rel(minos, heimdall, "Demande des vecteurs", "HTTP/JSON")
    Rel(jarvis, heimdall, "Demande des vecteurs ou une génération", "HTTP/JSON")
    Rel(heimdall, ollama, "Demande une inférence", "HTTP/JSON")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Aucune application ne garde de relation avec Ollama ni avec Watchtower : la passerelle est le seul appelant du moteur, et c'est la route du serveur qui désigne un profil. Un profil créé une fois sert toute application dont la route le désigne.

### Où s'exécutent le moteur, la passerelle et les applications ?

**Type** : `C4Deployment` · **Portée** : cible, profil Windows natif · **Exigences** : MOT-01, MOT-02

```mermaid
C4Deployment
    title Diagramme de déploiement — moteur mutualisé sur le PC

    Deployment_Node(poste, "PC Windows", "Boucle locale 127.0.0.1") {
        Deployment_Node(docker, "Docker Desktop", "Trois projets Compose, sans moteur") {
            Container_Ext(argos, "ARGOS", "Application cliente", "Collecte des articles et affiche leur résumé")
            Container_Ext(minos, "MINOS", "Application cliente", "Recherche sémantique dans le code")
            Container_Ext(jarvis, "JARVIS", "Application cliente", "Recherche documentaire et conversation")
        }
        Deployment_Node(jvm, "Processus HEIMDALL", "JVM 21, fichier des clients protégé") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
        Deployment_Node(moteur, "Processus Ollama", "GPU NVIDIA, cloud désactivé") {
            Container_Ext(ollama, "Ollama", "Serveur natif", "Exécute les modèles locaux")
        }
    }

    Rel(argos, passerelle, "Demande un résumé ou une génération", "HTTP 8085, host.docker.internal")
    Rel(minos, passerelle, "Demande des vecteurs", "HTTP 8085, host.docker.internal")
    Rel(jarvis, passerelle, "Demande des vecteurs ou une génération", "HTTP 8085, host.docker.internal")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434, 127.0.0.1")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="2")
```

Le port 11434 de l'hôte appartient au moteur natif : aucun projet Compose ne le publie. MINOS joint l'hôte par un réseau que son dépôt décide (`qualification-minos`).

### Par quels blocs ARGOS atteint-il la passerelle ?

**Type** : `C4Component` · **Portée** : existant et cible dans ARGOS · **Exigences** : MOT-03

```mermaid
C4Component
    title ARGOS — routage des tâches

    Container_Boundary(argos, "ARGOS") {
        Component(passerelleIa, "PasserelleIa", "Java", "Existant : quotas, consignes, validation de sortie")
        Component(aiguilleur, "FournisseurModeleParTache", "Java", "Existant : choisit le fournisseur ; cible : les sept tâches")
        Component(fournisseurHeimdall, "FournisseurHeimdall", "Java", "Existant : résumés ; cible : générations")
        Component(fournisseurOllama, "FournisseurOllama", "Java", "Existant : appel direct, gardé pour le retour")
    }
    System_Ext(heimdall, "HEIMDALL", "Contrôle l'accès des applications au moteur")
    System_Ext(ollamaArgos, "Ollama d'ARGOS", "Moteur embarqué, profil Compose ia")

    Rel(passerelleIa, aiguilleur, "Demande une sortie")
    Rel(aiguilleur, fournisseurHeimdall, "Option active")
    Rel(aiguilleur, fournisseurOllama, "Option inactive")
    Rel(fournisseurHeimdall, heimdall, "POST /v1/summaries ou /v1/generations", "HTTP/JSON, jeton porteur")
    Rel(fournisseurOllama, ollamaArgos, "POST /api/chat", "HTTP/JSON")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

ARGOS garde ses quotas, ses consignes et sa validation de sortie : seul le transport change. Les noms sont ceux du code d'ARGOS.

### Que devient une tâche d'ARGOS ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : MOT-03, MOT-04

```mermaid
sequenceDiagram
    autonumber
    participant tache as PasserelleIa
    participant fournisseur as FournisseurHeimdall
    participant heimdall as HEIMDALL
    participant ollama as Ollama

    tache->>fournisseur: Tâche, consigne, message, schéma
    alt Tâche de résumé
        fournisseur->>heimdall: POST /v1/summaries, texte et schéma
    else Tâche à consigne propre
        fournisseur->>heimdall: POST /v1/generations, consigne, texte et schéma
    end
    alt Passerelle arrêtée
        heimdall--xfournisseur: Connexion refusée
        fournisseur-->>tache: Indisponible, aucun autre moteur appelé
    else Refus avant inférence
        heimdall-->>fournisseur: 4xx et code stable
        fournisseur-->>tache: Refus, quota de la tâche rendu
    else Demande admise
        heimdall->>ollama: Demande une inférence
        ollama-->>heimdall: Sortie
        heimdall-->>fournisseur: 200, objet de sortie
        fournisseur-->>tache: Sortie à valider
    end
```

L'issue « indisponible » existe déjà dans ARGOS : la collecte continue sans IA.

### Par quels états passe une application ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible, vaut pour chaque application · **Exigences** : MOT-01, MOT-04, MOT-05

```mermaid
stateDiagram-v2
    state "Moteur embarqué, appel direct" as Direct
    state "En qualification sur la passerelle" as Qualification
    state "Servie par la passerelle, moteur embarqué arrêté" as Mutualisee
    state "Moteur embarqué retiré du déploiement" as Retiree
    [*] --> Direct
    Direct --> Qualification: option activée, jeton fourni
    Qualification --> Direct: T05 ou T10 échoue, ou écart inexpliqué
    Qualification --> Mutualisee: T05 et T10 réussis, sorties de référence comparées
    Mutualisee --> Direct: retour par configuration
    Mutualisee --> Retiree: décision prise dans le dépôt de l'application
    Retiree --> [*]
```

Le retour par configuration vaut jusqu'à « Retiree » : au-delà, il faut redéployer le moteur de l'application.

### Le moteur embarqué peut-il être retiré ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : MOT-01, MOT-05

```mermaid
flowchart TD
    debut(["Application servie par la passerelle"]) --> usages{"Tous ses usages passent par la passerelle ?"}
    usages -->|Non| garder["Garder le moteur embarqué"]
    usages -->|Oui| preuves{"T05 et T10 réussis ?"}
    preuves -->|Non| garder
    preuves -->|Oui| charge{"Charge mixte mesurée sans refus inexpliqué ?"}
    charge -->|Non| garder
    charge -->|Oui| decision{"Décision du propriétaire dans le dépôt de l'application ?"}
    decision -->|Non| garder
    decision -->|Oui| retrait(["Retirer le service Ollama de son Compose"])
```

Une application dont un usage reste direct garde son moteur : c'est le cas de JARVIS tant que sa génération n'est pas basculée.

## Decisions

- **D1 — Moteur et passerelle natifs, applications en conteneurs** (ARCH-009, accepté). Écarté : tout en Compose sur un réseau partagé, dont le GPU en conteneur et le réseau commun restent à qualifier.
- **D2 — Ordre de bascule : ARGOS, puis JARVIS, puis MINOS.** ARGOS a déjà son adaptateur et son retour prouvé (`docs/benchmarks/m1/recette-argos.md`). JARVIS libère le port 11434 de l'hôte, préalable au moteur natif. MINOS demande la révision d'une décision de son dépôt et un réseau vers l'hôte.
- **D3 — Une version d'Ollama, qualifiée sur les témoins vectoriels avant installation** (DATA-001, proposé ; R-11). [Existant vérifié] 0.40.13 et 0.31.2 sont compatibles avec la référence 0.40.21 pour `nomic-embed-text` (`docs/benchmarks/m2/compatibilite-versions-minos-jarvis.md`).
- **D4 — Un modèle de vecteurs pour toute la passerelle** : `nomic-embed-text`, que MINOS et JARVIS emploient déjà avec le même manifeste. La politique vectorielle n'en approuve qu'un.
- **D5 — Le quota d'une réindexation se règle par application**, par `heimdall.clients.<alias>.hourly-quota`, le temps de l'opération. [Existant vérifié] Une indexation complète de MINOS compte de l'ordre de 25 000 documents : en lots de 32, elle dépasse 600 demandes par heure.
- **D7 — Un profil de Watchtower est une ressource du moteur, pas d'une application** (MOT-06). [Existant vérifié] La passerelle lit le manifeste d'un profil et applique sa stratégie de prompt (ARCH-005 et ARCH-006, acceptés) ; JARVIS lit le même catalogue par son propre routeur. Le moteur étant unique, le profil y est créé une fois et la route d'ARGOS comme celle de JARVIS peuvent le désigner. Écarté : déplacer la fabrication des profils dans HEIMDALL, qui mêlerait le cycle de qualification d'un modèle au service des demandes.
- **D6 — L'administration des modèles reste directe.** Télécharger, créer ou décharger un modèle est un geste de l'exploitant sur le moteur ; la passerelle n'offre aucune opération d'administration. Le service de téléchargement d'ARGOS et les scripts de Watchtower visent le moteur unique ou s'arrêtent.
- **D8 — Le profil de référence admet le seul statut `experimental`** (PID-01). [Décision] Propriétaire, 26 décembre 2026 : `heimdall.profiles.admitted-statuses=experimental`, le statut d'Alfred `0.1.1`. Un profil d'un autre statut demande un réglage explicite de l'exploitant.

## Sécurité et confidentialité

Le moteur reste en boucle locale, cloud désactivé (SEC-001, accepté). Chaque application a son jeton, hors dépôt. Les jetons d'exemple sont fictifs.

`Hypothèse à valider` : depuis un conteneur, `host.docker.internal:11434` atteint peut-être le moteur natif sans passer par la passerelle. Preuve nécessaire : l'essai de la tâche 2.4. S'il aboutit, l'isolation repose sur l'absence d'adresse de moteur dans les applications (MOT-01-S2) et se consigne comme risque.

## Concurrence et admission

Un traitement actif, une file de quatre et un quota par application (ARCH-008, accepté). Une réindexation et une demande interactive se suivent à tour de rôle : l'attente d'une alerte d'ARGOS, qui patiente 10 s, se mesure sous charge mixte. [Question] Faut-il une priorité aux demandes interactives ? ARCH-008 écarte le tour de rôle pondéré faute de besoin mesuré ; la mesure de 3.2 le dira.

Résumé, vecteurs et générations peuvent demander quatre modèles. [Question] Combien tiennent ensemble dans la mémoire du GPU, et que coûte un changement de modèle ? Mesure de 3.3 ; valeur `Non déterminé`.

## Observabilité

Par application : demandes admises, refus `BUSY` et `QUOTA_EXHAUSTED`, attente en file, durée du moteur. Compteurs et durées seulement.

## Vérification

| Exigence | Preuve |
| --- | --- |
| MOT-01 | Relevé des processus et des configurations effectives, en lecture seule |
| MOT-02 | Essai du banc avec les trois jetons sur la passerelle du profil de référence |
| MOT-03 | Tests dans le dépôt d'ARGOS ; recette avec passerelle et modèle réels |
| MOT-04, MOT-05 | T05 et T10 par application ; ceux de MINOS et de JARVIS viennent de H-13 et H-14 |
| MOT-06 | Essai du banc avec deux jetons sur un même profil, et liste des modèles du moteur ; le service réel du profil Alfred par la passerelle est indéterminé à ce jour (`docs/benchmarks/h20/rapport.md`) |

Ce qui ne se prouve pas ici : la qualité des sorties d'un modèle commun face au modèle de chaque application. Chaque application rejoue ses sorties de référence.

## Migration Plan

1. Installer et qualifier la version d'Ollama unique ; y installer les modèles requis, avec l'accord du propriétaire.
2. Déclarer les trois clients ; démarrer la passerelle native.
3. Basculer ARGOS, puis JARVIS, puis MINOS, chacune par son option, moteur embarqué arrêté mais conservé.
4. Mesurer la charge mixte, puis décider les retraits, un par dépôt.

Retour au fournisseur direct : désactiver l'option de l'application et redémarrer son moteur embarqué. La passerelle ne garde aucun état.

## Risks / Trade-offs

- [Point de passage unique] → T05 par application ; retour par configuration.
- [Port 11434 disputé entre JARVIS et le moteur natif] → JARVIS cesse de le publier avant l'installation.
- [Version d'Ollama qui change l'espace vectoriel] → qualification sur témoins avant installation (R-11).
- [Mémoire du GPU insuffisante pour quatre modèles] → mesure de 3.3 ; une route peut reprendre un modèle déjà chargé.
- [Décisions à réviser dans trois dépôts] → une PR par dépôt, chacune portée par son changement.

## Open Questions

- [Question] Quel modèle pour chaque usage d'ARGOS et de JARVIS : celui des résumés, ou le leur (`qwen2.5:1.5b`, `mistral:7b`, profil Alfred) ? Réglage par usage, sans effet sur les exigences ; le profil de raisonnement de JARVIS n'a pas encore de modèle dans le catalogue de Watchtower.
- [Question] Un profil `EMBEDDED` qualifié pour JARVIS convient-il aux tâches d'ARGOS, dont chacune porte sa consigne ? Une route `EMBEDDED` refuse la consigne du client (GNR-05) : ARGOS emploierait alors un modèle de base ou un profil `INJECTED`.
- [Question] Le moteur démarre-t-il avec la session Windows ou comme service ? À décider à l'installation.

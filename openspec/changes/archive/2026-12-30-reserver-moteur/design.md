# Design

**Profil** : complet

## Context

[Existant vérifié] Le profil de référence emploie un Ollama natif sous Windows, qui écoute sur `127.0.0.1:11434`. Le profil Compose place le moteur sur le réseau `inference`, interne, sans port publié : les conteneurs des autres projets ne le joignent pas (`docs/benchmarks/m1/qualification-compose.md`).

[Existant vérifié] Depuis un conteneur d'un réseau ordinaire, le moteur natif du banc et l'Ollama du poste, sur 11434, répondent. Un moteur sur un réseau interne sans port publié ne répond pas ; la passerelle et `docker compose exec` le joignent (`docs/benchmarks/h53/rapport.md`).

L'option A ne ferme l'accès qu'avec l'Ollama du poste arrêté.

Exigences : `openspec/changes/archive/2026-12-30-reserver-moteur/specs/`. Vue de la cible sans cette fermeture : `openspec/changes/moteur-unique/design.md`.

## Goals / Non-Goals

**Goals:** choisir sur un essai, puis fermer le contournement sans perdre l'administration du moteur.

**Non-Goals:** se défendre du propriétaire du poste, ou d'un programme qui a ses droits.

## Composants et contrats

| Option | Principe | Coût d'exploitation | À prouver |
| --- | --- | --- | --- |
| A — Moteur du profil Compose | Le moteur vit sur le réseau interne ; seule la passerelle le joint | Poids copiés dans un volume, administration par `docker compose exec` | Débit et mémoire du GPU comparés au moteur natif |
| B — Règle de pare-feu du poste | Bloquer vers le port du moteur le processus qui relaie `host.docker.internal` | Une règle Windows à tenir, avec élévation | Que le pare-feu filtre la boucle locale, et que la règle ne coupe pas la passerelle |
| C — Réglage de Docker Desktop | Fermer aux conteneurs l'accès à l'hôte | Peut couper d'autres projets du poste, et l'accès à une passerelle native | Qu'un tel réglage existe dans la version installée |
| D — Suivi seul | Comparer le journal du moteur à celui de la passerelle | Relevé périodique | Détecte sans empêcher : MOT-08 n'est pas tenue |

[Proposition] Préférer A : le mécanisme existe, il est recetté, et il ne dépend d'aucune règle hors du dépôt. La passerelle native perdrait alors l'accès au moteur : elle passe dans le même projet Compose.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Qui peut joindre le moteur ? | Déploiement | MOT-08 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Que devient un appel direct d'une application ? | Déploiement | MOT-08-S1, MOT-08-S2 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Non applicable : ni port, ni valeur du domaine, ni cas d'usage ne change | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Quelle option retenir ? | Déploiement | MOT-08 | ADR proposé |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Où vit le moteur dans l'option A ? | Déploiement | MOT-08 | `docs/architecture/arc42/07-vue-deploiement.md` |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Qui peut joindre le moteur ?

**Type** : `C4Component` · **Portée** : cible, option A · **Exigences** : MOT-08

```mermaid
C4Component
    title Accès au moteur — cible

    System_Ext(applications, "ARGOS, MINOS et JARVIS", "Applications en conteneur")
    Person(exploitant, "Exploitant", "Installe et qualifie les modèles")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    Container(relais, "Relais", "Node.js", "Nouveau : publie la passerelle, destination fixe")
    Container_Boundary(passerelle, "Passerelle") {
        Component(resources, "Ressources HTTP", "Jakarta REST", "Existant : authentifient et valident")
        Component(adapter, "OllamaAdapter", "Java, paquet ollama", "Existant : seul appelant du moteur")
    }

    Rel(applications, relais, "Demandent une opération", "HTTP/JSON, jeton")
    Rel(relais, resources, "Porte la demande", "TCP")
    Rel(resources, adapter, "Transmettent une demande admise")
    Rel(adapter, ollama, "Demande une inférence", "HTTP/JSON, réseau interne")
    Rel(exploitant, ollama, "Administre", "ligne de commande dans le conteneur")
```

Aucune relation ne va des applications au moteur : le réseau la rend impossible, pas une consigne.

### Que devient un appel direct d'une application ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : MOT-08-S1, MOT-08-S2

```mermaid
sequenceDiagram
    autonumber
    participant app as Application en conteneur
    participant relais as Relais
    participant passerelle as Passerelle
    participant ollama as Ollama

    app-xollama: Appel direct, sans réponse
    app->>relais: Demande avec jeton
    relais->>passerelle: Mêmes octets
    alt Demande admise
        passerelle->>ollama: Inférence
        ollama-->>passerelle: Résultat
        passerelle-->>app: 200
    else Droit absent, file pleine ou quota épuisé
        passerelle-->>app: 403 ou 429, aucune inférence
    else Moteur arrêté
        passerelle--xollama: Connexion refusée
        passerelle-->>app: 503 UNAVAILABLE
    end
```

### Quelle option retenir ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : MOT-08

```mermaid
flowchart TD
    debut(["Essai des options"]) --> compose{"Moteur Compose aussi rapide<br/>que le natif, à la dispersion près ?"}
    compose -->|Oui| a(["Proposer l'option A"])
    compose -->|Non| parefeu{"Le pare-feu ferme-t-il<br/>l'accès sans couper la passerelle ?"}
    parefeu -->|Oui| b(["Proposer l'option B"])
    parefeu -->|Non| reglage{"Un réglage de Docker Desktop<br/>le fait-il ?"}
    reglage -->|Oui| c(["Proposer l'option C"])
    reglage -->|Non| d(["Proposer le suivi seul,<br/>MOT-08 retirée et R-19 maintenu"])
```

L'arbre ordonne les propositions ; le propriétaire garde le choix.

### Où vit le moteur dans l'option A ?

**Type** : `C4Deployment` · **Portée** : profil Compose, cible · **Exigences** : MOT-08

```mermaid
C4Deployment
    title Option A — moteur sur un réseau interne

    Deployment_Node(poste, "Poste de référence", "Windows, Docker Desktop") {
        Deployment_Node(projets, "Projets des applications", "Docker Compose") {
            Container(applications, "ARGOS, MINOS et JARVIS", "Applications", "Demandent des opérations")
        }
        Deployment_Node(projet, "Projet heimdall", "Docker Compose") {
            Container(relais, "Relais", "Node.js", "Port 8085, boucle locale")
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Réseaux internes, aucun port publié")
            Container(ollama, "Ollama", "Serveur HTTP", "Réseau inference, aucun port publié")
        }
    }

    Rel(applications, relais, "Demandent une opération", "HTTP/JSON")
    Rel(relais, passerelle, "Porte la demande", "TCP")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP/JSON, réseau interne")
```

## Decisions

- **D1 — Essayer avant de proposer.** L'ADR cite les relevés de la tâche 1.2, pas une préférence.
- **D2 — Un conteneur témoin tient lieu d'application.** L'essai se fait sans toucher aux projets d'ARGOS, de MINOS et de JARVIS.
- **D3 — Le contrôle se rejoue.** Il entre dans la recette du profil : une mise à jour de Docker Desktop ou d'Ollama peut rouvrir l'accès.
- **D4 — Mécanisme.** Cherché dans le dépôt : le réseau interne de `compose.yaml` et les sondes de `benchmarks/src/docker.mjs`. Aucune dépendance ne s'ajoute pour l'essai.

## Sécurité et confidentialité

L'essai emploie un texte synthétique et un modèle déjà présent. Une règle de pare-feu ou un réglage de Docker Desktop est posé par le propriétaire, avec son retour écrit avant.

## Concurrence et admission

Un appel direct ne prend aucune place : c'est le défaut que MOT-08 ferme. L'admission de la passerelle ne change pas.

## Observabilité

La recette compte les demandes du journal du moteur sans demande correspondante de la passerelle ; le compte attendu est zéro, et le témoin de MOT-08-S4 prouve que le compte sait monter.

## Vérification

| Exigence | Preuve |
| --- | --- |
| MOT-08-S1, S2 | Conteneur témoin : appel direct sans réponse, passerelle à 200, sur le port réel du profil |
| MOT-08-S3 | Commande documentée, exécutée depuis le poste |
| MOT-08-S4 | Contrôle rejoué, moyen retiré : il échoue |

Sans Docker ou sans GPU, la mesure est indéterminée et le rapport le dit.

## Migration Plan

Après l'ADR accepté : installer les modèles à leur nouvel emplacement s'il change, basculer la passerelle, rejouer la recette. Retour : remettre la configuration antérieure, dont le rapport garde la procédure. Retour au fournisseur direct : une application qui rétablit son propre moteur n'est pas concernée ; elle ne doit pas viser le moteur de HEIMDALL.

## Risks / Trade-offs

- [Option A plus lente] → l'arbre passe à l'option B ; les mesures décident.
- [Passerelle native et moteur en conteneur] → incompatibles sans port publié : l'option A déplace les deux.
- [Port publié plus tard par commodité] → MOT-08-S1 rejoué à chaque recette le voit.

## Open Questions

- [Question] Le pare-feu de Windows filtre-t-il le trafic de la boucle locale relayé par Docker Desktop ? Non déterminé par la documentation ; tâches 1.2 et 1.3.
- [Existant vérifié] Seuls les « air-gapped containers », sous abonnement Docker Business, décrivent un réglage qui ferme l'accès à l'hôte : l'option C n'est pas disponible sans lui.
- [Question] L'option A est-elle aussi rapide que le moteur natif ? La [comparaison](../../../../docs/benchmarks/h53/rapport.md#comparaison-sur-la-carte-graphique) donne un résumé médian de 809 ms sous Compose et de 643 ms en natif, avec des versions d'Ollama différentes ; l'acceptabilité de l'écart reste à décider.

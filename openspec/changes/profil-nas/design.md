# Design

**Profil** : complet

## Context

Profil facultatif décrit dans `docs/etude/exploitation.md`. Les mesures de M0 viennent d'un PC avec GPU et ne se transposent pas. [Existant vérifié] Le processeur seul n'est pas qualifié pour les vecteurs (`docs/benchmarks/m2/essai-reel-vecteurs.md`) : l'essai porte sur les résumés.

## Goals / Non-Goals

**Goals:** une décision fondée sur des mesures.

**Non-Goals:** rendre ce profil obligatoire.

## Composants et contrats

Banc existant (`benchmarks/`), passerelle en conteneur, moteur simulé puis réel. Aucun contrat modifié.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Que mesure l'essai ? | Banc de mesure, Déploiement | — | `docs/benchmarks/`, rapport de H-15 |
| Séquence | UML | Non applicable : l'activité la remplace : l'essai enchaîne des mesures, il n'ajoute aucun échange à la passerelle | — | — | — |
| Classes | UML | Non applicable : aucun type ajouté | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ajouté | — | — | — |
| Activité | flowchart, adaptation UML | Quand abandonner ce profil ? | Déploiement | — | `docs/etude/exploitation.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance modifiée | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ajoutés | — | — | — |
| Déploiement | C4 | Où tourne l'essai ? | Déploiement | — | `docs/architecture/arc42/07-vue-deploiement.md`, seulement si le profil est retenu |
| Contexte | C4 | Non applicable : ARGOS et Ollama gardent leur rôle d'arc42 §3 | — | — | — |
| Stockage | entité-relation | Non applicable : corpus synthétique et relevés du banc seulement | — | — | — |

### Que mesure l'essai ?

**Type** : `C4Component` · **Portée** : cible, modules du banc existants · **Tâche** : H-15

```mermaid
C4Component
    title Essai NAS — ce qui est mesuré

    Container_Boundary(banc, "Banc de mesure") {
        Component(gateway, "gateway.mjs", "Node.js", "Existant : demandes et sondes")
        Component(simulator, "simulator.mjs", "Node.js", "Existant : moteur à délai fixe")
        Component(qualification, "qualification.mjs", "Node.js", "Existant : limites et relevés d'un conteneur")
        Component(rapport, "Rapport H-15", "Markdown et JSON", "Cible : machine, versions, mesures et limites")
    }
    Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
    System_Ext(ollama, "Ollama", "Petit modèle, mémoire bornée")
    System_Ext(services, "Services du NAS", "Latence relevée avant, pendant et après")

    Rel(gateway, passerelle, "Envoie le corpus synthétique", "HTTP")
    Rel(passerelle, simulator, "Première mesure", "HTTP")
    Rel(passerelle, ollama, "Seconde mesure", "HTTP")
    Rel(qualification, passerelle, "Relève mémoire et processus")
    Rel(gateway, rapport, "Alimente")
    Rel(rapport, services, "Compare la latence")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

Le moteur simulé isole le coût de la passerelle ; seule la seconde mesure dépend du processeur du NAS.

### Où tourne l'essai ?

**Type** : `C4Deployment` · **Portée** : cible, essai temporaire ; architecture et mémoire du NAS `Non déterminé` · **Tâche** : H-15

```mermaid
C4Deployment
    title Essai sur NAS, PC éteint

    Deployment_Node(nas, "Synology DS1522+", "Docker, ressources à relever") {
        Deployment_Node(reseauClients, "Réseau clients", "Publié sur 127.0.0.1 du NAS") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
            Container(sonde, "Client d'essai", "Node.js", "Envoie le corpus synthétique")
        }
        Deployment_Node(reseauInference, "Réseau inférence", "Interne, aucun port publié") {
            Container_Ext(ollama, "Ollama", "Serveur en conteneur", "Petit modèle, mémoire bornée")
        }
        Container_Ext(services, "Services existants", "Synology", "Ne doivent pas ralentir")
    }

    Rel(sonde, passerelle, "Demande un résumé", "HTTP 8085")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

Les deux réseaux reprennent le profil Compose. Le client tourne sur le NAS : ni la passerelle ni le moteur ne s'exposent au réseau local.

### Quand abandonner ce profil ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Tâche** : H-15

```mermaid
flowchart TD
    A(["Relever mémoire, charge et espace libres"]) --> B{"Passerelle avec moteur simulé acceptable ?"}
    B -->|Non| X(["Abandonner et consigner"])
    B -->|Oui| C["Petit modèle, mémoire bornée"]
    C --> D{"Pagination, ou services du NAS ralentis ?"}
    D -->|Oui| X
    D -->|Non| E{"Latence compatible avec ARGOS ?"}
    E -->|Non| X
    E -->|Oui| F(["Proposer un ADR de déploiement"])
```

L'abandon est un résultat valable, pas un échec du changement.

## Decisions

- **D1 — Moteur simulé d'abord** : il isole le coût de la passerelle.
- **D2 — Mémoire bornée par le conteneur**, pour protéger les autres services.
- **D3 — PC éteint pendant l'essai** : sinon le profil n'apporte rien.

## Sécurité et confidentialité

Aucun port du moteur publié. Corpus synthétique seulement. Un accès depuis le réseau local demanderait chiffrement et authentification : hors de ce changement.

## Concurrence et admission

Un client, une demande active : la capacité du NAS ne justifie pas davantage avant mesure.

## Observabilité

Mémoire, processeur et latence des services du NAS, avant, pendant et après.

## Vérification

Rapport de mesure avec machine, versions et limites. Une mesure absente reste marquée absente.

## Migration Plan

Rien ne reste installé : supprimer conteneurs, images et poids ajoutés par l'essai. Les clients gardent leur fournisseur direct.

## Risks / Trade-offs

- [NAS en service] → essai sur un créneau choisi par le propriétaire, arrêt immédiat en cas de pagination.

## Open Questions

- [Question] Le petit modèle et l'image de l'architecture du NAS doivent-ils être téléchargés ? Accord du propriétaire requis avant tout téléchargement.
- [Question] Quelle latence ARGOS accepte-t-il pour un résumé produit la nuit ? Son délai actuel est de 60 s.

# Design

<!-- Français. « Non applicable : <raison> » pour une section sans objet.
     Étiquettes : [Exigence] [Existant vérifié] [Décision] [Proposition] [Question].
     Profil `complet` dès qu'un comportement exécutable change ; `court` sinon. -->

**Profil** : <!-- complet | court -->

## Context

<!-- État vérifié (chemin ou commande) et contraintes. Motivation : proposal.md. -->

## Goals / Non-Goals

**Goals:**

**Non-Goals:**

## Composants et contrats

<!-- Responsabilités, ports, entrées, sorties, erreurs. Référencer docs/api/ sans le recopier. -->

## Vues du changement

<!-- Profil complet : une ligne par vue exigée (règles `design` de openspec/config.yaml), dessinée ou
     « Non applicable : <fait> ». Parties : noms de la carte des parties. Les blocs Mermaid sont des
     squelettes : remplacer chaque nom « Exemple » par un nom réel, ou supprimer le bloc.
     Sous chaque diagramme : une explication de ce qu'il apprend. -->

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | | | | |
| Séquence | UML | | | | |
| Classes | UML | | | | |
| États | UML | | | | |
| Activité | flowchart, adaptation UML | | | | |
| Paquets | flowchart, adaptation UML | | | | |
| Cas d'utilisation | flowchart, adaptation UML | | | | |
| Déploiement | C4 | | | | |
| Contexte | C4 | | | | |
| Stockage | entité-relation | | | | |

### Quelles parties le changement touche-t-il ?

**Type** : `C4Component` · **Portée** : existant | cible · **Exigences** : <identifiants>

```mermaid
C4Component
    title Exemple — parties touchées

    System_Ext(exempleClient, "Exemple client", "Rôle du client")

    Container_Boundary(passerelle, "Passerelle") {
        Component(exempleResource, "ExempleResource", "Jakarta REST", "Existant : responsabilité")
        Component(exempleUseCase, "ExempleUseCase", "Java", "Cible : responsabilité")
        Component(exemplePort, "«interface» ExemplePort", "Java", "Cible : contrat du domaine")
    }

    Rel(exempleClient, exempleResource, "Demande", "HTTP/JSON")
    Rel(exempleResource, exempleUseCase, "Exécute")
    Rel(exempleUseCase, exemplePort, "Demande un résultat")
```

### Comment une demande est-elle servie, refusée ou interrompue ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant | cible · **Exigences** : <identifiants>

```mermaid
sequenceDiagram
    autonumber
    participant client as Exemple client
    participant resource as ExempleResource
    participant useCase as ExempleUseCase
    participant ollama as Ollama

    client->>resource: Exemple de demande
    resource->>useCase: Exécute
    alt Demande acceptée
        useCase->>ollama: Appelle le moteur
        ollama-->>useCase: Résultat
        resource-->>client: 200 et résultat
    else Refus avant inférence
        useCase-->>resource: Refus typé
        resource-->>client: Code stable, aucune inférence
    else Moteur en panne ou échéance atteinte
        ollama--xuseCase: Échec
        resource-->>client: 502, 503 ou 504, sans répétition
    end
```

### Quels types portent la règle ?

**Type** : `classDiagram` (UML) · **Portée** : existant | cible · **Exigences** : <identifiants>

```mermaid
classDiagram
    class ExempleUseCase {
        +execute(input, receivedAtNanos) ExempleResult
    }
    class ExemplePort {
        <<interface>>
        +compute(input, remaining) ExempleResult
    }
    class ExempleAdapter {
        <<adapter>>
    }
    class ExempleResult {
        <<record>>
    }
    ExempleUseCase --> ExemplePort : demande
    ExemplePort <|.. ExempleAdapter : implémente
    ExemplePort --> ExempleResult : renvoie
```

### Par quels états passe l'objet ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant | cible · **Exigences** : <identifiants>

```mermaid
stateDiagram-v2
    [*] --> ExempleEnAttente
    ExempleEnAttente --> ExempleActif: place obtenue
    ExempleEnAttente --> ExempleRefuse: attente ou échéance dépassée
    ExempleActif --> ExempleTermine: résultat vérifié
    ExempleActif --> ExempleEchec: panne ou abandon
    ExempleRefuse --> [*]
    ExempleTermine --> [*]
    ExempleEchec --> [*]
```

### Comment la décision est-elle prise ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant | cible · **Exigences** : <identifiants>

```mermaid
flowchart TD
    debut(["Exemple : entrée"]) --> droit{"Droit accordé ?"}
    droit -->|Non| refus["Refus, code stable"]
    droit -->|Oui| borne{"Dans la borne ?"}
    borne -->|Non| refus
    borne -->|Oui| traiter["Exemple : traitement"]
    traiter --> fin(["Sortie"])
    refus --> fin
```

### Quelles dépendances entre paquets changent ?

**Type** : `flowchart`, adaptation du diagramme de paquets UML · **Portée** : existant en trait plein, cible en pointillé · **Exigences** : <identifiants>

```mermaid
flowchart TD
    subgraph gateway["io.heimdall.gateway"]
        rest["rest"]
        application["application"]
        domain["domain"]
        exempleNouveau["exemple"]
    end
    rest --> application
    application --> domain
    exempleNouveau -.->|cible| domain
```

### Qui peut faire quoi ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : existant | cible · **Exigences** : <identifiants>

```mermaid
flowchart LR
    acteur["Exemple : application cliente"]
    subgraph heimdall["HEIMDALL"]
        cas(["Exemple : demander un résultat"])
        droit(["Vérifier le droit"])
    end
    acteur --- cas
    cas -.->|inclut| droit
```

### Où s'exécute-t-il ?

**Type** : `C4Deployment` · **Portée** : profil Windows | Compose · **Exigences** : <identifiants>

```mermaid
C4Deployment
    title Exemple — profil

    Deployment_Node(poste, "Poste de référence", "Windows") {
        Deployment_Node(jvm, "JVM", "Java 21") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet")
        }
        Deployment_Node(moteur, "Moteur local", "Processus voisin") {
            Container(ollama, "Ollama", "Serveur HTTP", "Exécute les modèles locaux")
        }
    }

    Rel(passerelle, ollama, "Demande une inférence", "HTTP/JSON, boucle locale")
```

### Avec quel système externe dialogue-t-il ?

**Type** : `C4Context` · **Portée** : existant | cible · **Exigences** : <identifiants>

```mermaid
C4Context
    title Exemple — système externe

    System_Ext(exempleExterne, "Exemple application", "Rôle")
    System(heimdall, "HEIMDALL", "Passerelle locale vers le moteur")

    Rel(exempleExterne, heimdall, "Demande une opération", "HTTP/JSON")
```

## Decisions

<!-- D<n> — choix, alternatives écartées, raison, ADR lié et son statut. -->

## Sécurité et confidentialité

## Concurrence et admission

## Observabilité

## Vérification

<!-- Par exigence : test, commande ou rapport ; ce qui ne peut pas être prouvé et pourquoi. -->

## Migration Plan

<!-- Activation, retour au fournisseur direct, état laissé. -->

## Risks / Trade-offs

<!-- [Risque] → réduction. -->

## Open Questions

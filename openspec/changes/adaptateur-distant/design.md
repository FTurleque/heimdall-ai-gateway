# Design

**Profil** : complet

## Context

Règles de destination et de budget : `openspec/changes/acces-distant/`.

## Goals / Non-Goals

**Goals:** un fournisseur, une tâche, une facture qui concorde.

**Non-Goals:** généraliser à plusieurs fournisseurs.

## Composants et contrats

Un adaptateur derrière `InferencePort`, le port du moteur local ; un fichier de tarif versionné ; une commande de rapprochement. [Existant vérifié] `ollama/EngineHttp.java` appelle déjà sans proxy, redirection ni répétition avec le client HTTP du JDK : le même client suffit, sans dépendance nouvelle, si le fournisseur retenu expose une API HTTP.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Où se branche le fournisseur réel ? | Moteur et disponibilité, Assemblage et configuration | RMT-01, RMT-02, RMT-05 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Qui peut arrêter une demande distante ? | Moteur et disponibilité, Identité et admission | RMT-01, RMT-02, RMT-03, RMT-05 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Quels types portent tarif et coût ? | Moteur et disponibilité | RMT-01, RMT-02, RMT-03 | `docs/architecture/diagrams/remote-provider.md` |
| États | UML | Non applicable : les états d'une réservation sont ceux d'`acces-distant` ; ce changement n'en ajoute pas | — | — | — |
| Activité | flowchart, adaptation UML | Le relevé concorde-t-il avec le registre ? | Assemblage et configuration | RMT-04 | `docs/architecture/diagrams/remote-provider.md` |
| Paquets | flowchart, adaptation UML | De quoi dépend l'adaptateur distant ? | Moteur et disponibilité | RMT-05 | `docs/architecture/arc42/05-vue-blocs.md` |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : les acteurs sont ceux d'`acces-distant` ; le rapprochement y est déjà un cas du propriétaire | — | — | — |
| Déploiement | C4 | Où vit la clé du fournisseur ? | Déploiement | RMT-05 | `docs/architecture/arc42/07-vue-deploiement.md` |
| Contexte | C4 | Que voit le fournisseur ? | Déploiement | RMT-03, RMT-05 | `docs/architecture/arc42/03-contexte-perimetre.md` |
| Stockage | entité-relation | Non applicable : le registre est celui d'`acces-distant` ; la version de tarif s'y ajoute comme champ d'une réservation | — | — | — |

### Que voit le fournisseur ?

**Type** : `C4Context` · **Portée** : cible · **Exigences** : RMT-03, RMT-05

```mermaid
C4Context
    title Accès à un fournisseur distant

    Person(proprietaire, "Propriétaire", "Choisit le fournisseur, plafonne et rapproche")
    System_Ext(application, "Application autorisée", "Une application, une tâche")
    System(heimdall, "HEIMDALL", "Contrôle l'accès des applications au moteur")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    System_Ext(distant, "Fournisseur distant", "Non déterminé, choisi par ADR")

    Rel(application, heimdall, "Demande une opération", "HTTP/JSON")
    Rel(heimdall, ollama, "Demande une inférence, route locale", "HTTP/JSON")
    Rel(heimdall, distant, "Envoie une demande bornée, route autorisée", "HTTPS")
    Rel(proprietaire, distant, "Fixe le plafond, lit le relevé")
    Rel(proprietaire, heimdall, "Écrit la règle et rapproche")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Le fournisseur reçoit le texte de la demande : c'est l'effet que la règle à quatre éléments autorise, et la raison du corpus synthétique pendant la qualification.

### Où se branche le fournisseur réel ?

**Type** : `C4Component` · **Portée** : cible, sauf mention « existant » ; noms proposés · **Exigences** : RMT-01, RMT-02, RMT-05

```mermaid
C4Component
    title Adaptateur distant — parties touchées

    Container_Boundary(passerelle, "Passerelle") {
        Component(summarizeUseCase, "SummarizeUseCase", "Java", "Route fixée par acces-distant")
        Component(priceList, "PriceList", "Java", "Cible : tarif daté par modèle")
        Component(budgetLedger, "«interface» BudgetLedger", "Java", "Livré par acces-distant")
        Component(inferencePort, "«interface» InferencePort", "Java", "Existant : contrat d'inférence du domaine")
        Component(remoteAdapter, "«adapter» Fournisseur distant", "Client HTTP du JDK", "Cible : borne la sortie, masque la clé")
        Component(reconciliation, "Rapprochement", "Commande", "Cible : compare registre et relevé")
    }
    System_Ext(distant, "Fournisseur distant", "Non déterminé, choisi par ADR")

    Rel(summarizeUseCase, priceList, "Calcule le coût maximal")
    Rel(summarizeUseCase, budgetLedger, "Réserve et régularise")
    Rel(summarizeUseCase, inferencePort, "Demande un résumé")
    Rel(remoteAdapter, inferencePort, "Implémente")
    Rel(remoteAdapter, distant, "Envoie une fois", "HTTPS")
    Rel(reconciliation, budgetLedger, "Lit les dépenses")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

L'adaptateur réel remplace le fournisseur simulé derrière le même port : les règles d'`acces-distant` ne changent pas.

### Qui peut arrêter une demande distante ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : RMT-01, RMT-02, RMT-03, RMT-05

```mermaid
sequenceDiagram
    autonumber
    participant application as Application
    participant heimdall as HEIMDALL
    participant tarif as PriceList
    participant registre as BudgetLedger
    participant distant as Fournisseur distant

    application->>heimdall: Demande
    heimdall->>tarif: Tarif du modèle ?
    alt Règle absente ou tarif inconnu
        heimdall-->>application: Erreur stable, aucun envoi
    else Tarif connu
        heimdall->>registre: Réserve le coût maximal et la version du tarif
        alt Budget insuffisant
            heimdall-->>application: Erreur stable, aucun envoi
        else Réservé
            heimdall->>distant: Demande, sortie bornée
            alt Réponse reçue
                distant-->>heimdall: Résultat et consommation
                heimdall->>registre: Régularise au coût réel
                heimdall-->>application: Résultat
            else Clé refusée
                distant-->>heimdall: Refus d'authentification
                heimdall->>registre: Libère
                heimdall-->>application: Erreur stable, clé absente
            else Réponse perdue
                distant--xheimdall: Aucune réponse
                heimdall->>registre: Marque à rapprocher
                heimdall-->>application: 504 TIMEOUT, aucun second appel
            end
        end
    end
```

Politique, tarif et budget se vérifient tous avant l'envoi. Le plafond du compte, chez le fournisseur, reste le dernier arrêt.

### Quels types portent tarif et coût ?

**Type** : `classDiagram` (UML) · **Portée** : cible, noms proposés · **Exigences** : RMT-01, RMT-02, RMT-03

```mermaid
classDiagram
    class PriceList {
        <<record>>
        version
        validFrom
        +priceOf(model) Price
    }
    class Price {
        <<record>>
        inputUnit
        outputUnit
        +maximumCost(inputBound, outputBound) Cost
    }
    class Cost {
        <<record>>
        amount
        priceVersion
    }
    class InferencePort {
        <<interface>>
    }
    class RemoteAdapter {
        <<adapter>>
    }
    class OllamaAdapter {
        <<adapter>>
    }
    PriceList --> Price : contient
    Price ..> Cost : calcule
    InferencePort <|.. OllamaAdapter : implémente
    InferencePort <|.. RemoteAdapter : implémente
```

Un coût porte la version de son tarif : un changement de prix ne réécrit pas les dépenses passées.

### De quoi dépend l'adaptateur distant ?

**Type** : `flowchart`, adaptation du diagramme de paquets UML · **Portée** : existant en trait plein, cible en pointillé · **Exigences** : RMT-05

```mermaid
flowchart TD
    subgraph gateway["io.heimdall.gateway"]
        rest["rest"]
        domain["domain"]
        ollama["ollama"]
        distant["fournisseur distant (cible)"]
    end
    rest --> domain
    rest --> ollama
    ollama --> domain
    distant -.-> domain
    rest -.->|assemble, remet la clé| distant
```

`application` et `watchtower` sont omis : ce changement ne touche pas leurs dépendances. L'adaptateur distant ne dépend pas de `ollama`, et l'inverse non plus : aucun des deux ne peut se replier sur l'autre.

### Le relevé concorde-t-il avec le registre ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : RMT-04

```mermaid
flowchart TD
    debut(["Relevé du fournisseur et registre"]) --> periode{"Même période couverte ?"}
    periode -->|Non| indetermine["Indéterminé, période manquante nommée"]
    periode -->|Oui| egal{"Montants égaux ?"}
    egal -->|Oui| conforme(["Conforme"])
    egal -->|Non| ecart["Écart affiché : période et montant"]
    ecart --> intact(["Registre inchangé, incident à comprendre"])
```

Le rapprochement constate et ne corrige rien.

### Où vit la clé du fournisseur ?

**Type** : `C4Deployment` · **Portée** : cible, profil Windows ; sous Compose, la clé suivrait le secret des clients · **Exigences** : RMT-05

```mermaid
C4Deployment
    title Fournisseur distant — profil Windows

    Deployment_Node(poste, "PC Windows", "Boucle locale 127.0.0.1") {
        Container_Ext(cle, "Clé du fournisseur", "Environnement du processus", "Hors du dépôt, révocable")
        Deployment_Node(jvm, "Processus HEIMDALL", "JVM 21") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
    }
    Deployment_Node(internet, "Internet", "Hors du poste") {
        Container_Ext(distant, "Fournisseur distant", "API HTTPS", "Non déterminé, choisi par ADR")
    }

    Rel(passerelle, cle, "Lit au démarrage")
    Rel(passerelle, distant, "Envoie une demande bornée", "HTTPS 443")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

C'est la première route sortante de HEIMDALL. Le réseau `clients` du profil Compose n'a pas de NAT sortant : l'y permettre serait une décision à part.

## Decisions

- **D1 — Choix du fournisseur par ADR**, avec trois critères éliminatoires : absence d'entraînement sur les données, durée de conservation connue, plafond de dépense côté fournisseur.
- **D2 — Plafond des deux côtés** : le registre local et celui du compte. Une erreur du premier reste limitée par le second.
- **D3 — Rapprocher sans corriger** : un écart est un incident à comprendre.

## Sécurité et confidentialité

Clé lue dans l'environnement, limitée à ce projet et révocable. Aucune donnée privée avant la fin de la qualification.

## Concurrence et admission

Une demande à la fois pendant la qualification.

## Observabilité

Dépense par application, modèle et version de tarif ; écarts du rapprochement.

## Vérification

| Exigence | Preuve |
| --- | --- |
| RMT-01, RMT-02, RMT-03, RMT-05 | Tests de contrat sur fournisseur simulé |
| RMT-04 | Rapprochement d'une campagne réelle, sur corpus synthétique |

La campagne réelle dépense de l'argent : le propriétaire en fixe le montant et la lance.

## Migration Plan

Activer une seule règle, pour une application et une tâche. Retour : désactiver la route, révoquer la clé, rapprocher les dernières dépenses ; le traitement local et les fournisseurs directs continuent.

## Risks / Trade-offs

- [Tarif modifié par le fournisseur] → plafond du compte et rapprochement.
- [Conditions modifiées] → relecture datée avant chaque renouvellement.

## Open Questions

- [Question] La campagne réelle peut-elle passer par le banc, dont EVAL-11 interdit tout service payant ? Par défaut, elle reste une commande séparée.
- [Question] Quelle tâche justifie un modèle distant ? Sans réponse, ce changement n'a pas lieu d'être.

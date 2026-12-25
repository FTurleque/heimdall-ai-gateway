# Design

**Profil** : complet

## Context

Ce changement étend l'opération de `generation-locale` (H-32) : mêmes ressource, cas d'usage, port, usages nommés, admission et refus. Il suppose H-32 livré.

[Existant vérifié] `OllamaAdapter` appelle `POST /api/chat` sans flux, avec une liste de `ChatMessage`, et ne tient une réponse pour complète que sur un arrêt normal (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/ollama/OllamaAdapter.java`). [Existant vérifié] `Cancellation` et `RequestCut` rendent la place quand le client part pendant un calcul (`rest`). [Existant vérifié] La passerelle déclare l'extension `quarkus-rest-jackson` (`prototypes/quarkus-gateway/pom.xml`).

[Existant vérifié] Aucune application n'envoie de conversation ni ne lit de flux (`docs/etude/integration.md`). JARVIS attend la réponse entière de « Approfondir », avec une lecture de 45 s entre son web et son cœur.

## Goals / Non-Goals

**Goals:** une conversation renvoyée à chaque demande ; un flux dont la fin dit toujours si la sortie est entière.

**Non-Goals:** mémoire de conversation ; reprise d'un flux ; flux d'un objet à schéma ; images et outils.

## Composants et contrats

| Bloc | Emplacement | Responsabilité |
| --- | --- | --- |
| `GenerationResource` | `rest` | Choisit réponse entière ou flux d'après l'en-tête `Accept` |
| `GenerationStream` | `rest` | Exécute une génération en flux : ouvre le flux au premier fragment, écrit les événements et l'issue finale |
| `GenerateUseCase` | `application` | Contrôle la conversation, admet, relaie les fragments, rend la place |
| `GenerationRequest` | `domain` | Porte un texte ou une conversation, jamais les deux |
| `GenerationPort` | `domain` | Rend la sortie entière, ou la pousse par fragments vers un récepteur |
| `FragmentSink` | `domain` | Récepteur des fragments, réalisé par `GenerationStream` |
| `StreamEnd` | `domain` | Fin d'une sortie poussée par fragments : complète, ou coupée à la borne |
| `OllamaAdapter` | `ollama` | Lit la réponse du moteur ligne à ligne quand un flux est demandé |
| `EngineLines` | `ollama` | Lignes d'une réponse du moteur, lues une à une dans l'échéance et dans une taille bornée |

Contrat : `GenerationInput` gagne `messages`, exclusif de `text`. Le flux se demande par l'en-tête `Accept: text/event-stream`, pas par un champ du corps : GNR-03 refuse `stream`. Trois événements : fragment de texte, achèvement avec `requestId`, erreur avec `requestId` et `code`.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs portent la conversation et le flux ? | Réception HTTP ; Génération ; Moteur et disponibilité | DLG-01, DLG-04 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Comment un flux est-il servi, refusé ou interrompu ? | Réception HTTP ; Génération ; Moteur et disponibilité | DLG-04, DLG-05, DLG-07 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Quels types portent la conversation et les fragments ? | Génération | DLG-01, DLG-02, DLG-04 | `docs/architecture/diagrams/local-generation.md` |
| États | UML | Par quels états passe un flux ? | Réception HTTP ; Identité et admission | DLG-04, DLG-05, DLG-07 | `docs/architecture/diagrams/local-generation.md` |
| Activité | flowchart, adaptation UML | La demande ouvre-t-elle un flux ? | Réception HTTP ; Génération | DLG-01, DLG-02, DLG-05, DLG-06 | `docs/architecture/diagrams/local-generation.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun paquet ne s'ajoute et aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : aucun acteur ni aucune opération ne s'ajoute ; la vue de `generation-locale` reste juste | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : la passerelle ne garde aucune conversation (DLG-03) | — | — | — |

### Quels blocs portent la conversation et le flux ?

**Type** : `C4Component` · **Portée** : existant après H-32, et cible · **Exigences** : DLG-01, DLG-04

```mermaid
C4Component
    title Passerelle — conversation et flux

    System_Ext(application, "Application cliente", "JARVIS ou ARGOS")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Container_Boundary(passerelle, "Passerelle") {
        Component(resource, "GenerationResource", "Jakarta REST", "Étendu : choisit la réponse entière ou le flux")
        Component(stream, "GenerationStream", "Jakarta REST, Mutiny", "Ajouté : ouvre le flux au premier fragment, écrit les événements")
        Component(useCase, "GenerateUseCase", "Java", "Étendu : contrôle la conversation, relaie les fragments")
        Component(admitter, "Admitter", "Java", "Existant : place tenue jusqu'à la fin du flux")
        Component(port, "«interface» GenerationPort", "Java", "Étendu : sortie entière ou par fragments")
        Component(sink, "«interface» FragmentSink", "Java", "Ajouté : reçoit chaque fragment")
        Component(adapter, "«adapter» OllamaAdapter", "Java", "Étendu : lit le moteur ligne à ligne")
    }

    Rel(application, resource, "Demande une génération", "HTTP/JSON ou flux d'événements")
    Rel(resource, useCase, "Exécute")
    Rel(resource, stream, "Ouvre un flux")
    Rel(stream, useCase, "Exécute en flux")
    Rel(stream, sink, "Implémente")
    Rel(adapter, sink, "Pousse les fragments")
    Rel(useCase, admitter, "Prend et rend une place")
    Rel(useCase, port, "Demande la sortie")
    Rel(adapter, port, "Implémente")
    Rel(adapter, ollama, "POST /api/chat", "HTTP/JSON, boucle locale")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Quatre blocs s'ajoutent : `GenerationStream` dans `rest`, `FragmentSink` et `StreamEnd` dans `domain`, `EngineLines` dans `ollama`. Les cinq blocs de la génération s'étendent. `StreamEnd` et `EngineLines` figurent dans la vue Classes et dans le tableau, pas dans ce diagramme.

### Comment un flux est-il servi, refusé ou interrompu ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : DLG-04, DLG-05, DLG-07

```mermaid
sequenceDiagram
    autonumber
    participant client as Application cliente
    participant resource as GenerationResource
    participant useCase as GenerateUseCase
    participant admitter as Admitter
    participant ollama as Ollama

    client->>resource: POST /v1/generations, Accept text/event-stream
    resource->>useCase: Autorise, contrôle, admet
    alt Refus avant l'inférence
        useCase-->>resource: Refus typé
        resource-->>client: Statut et code ordinaires, aucun flux
    else Place obtenue
        useCase->>ollama: POST /api/chat en flux
        alt Panne, sortie coupée ou échéance avant le premier fragment
            ollama--xuseCase: Échec
            useCase->>admitter: Rend la place
            resource-->>client: 502, 503 ou 504 ordinaires, aucun flux
        else Premier fragment
            ollama-->>useCase: Fragment
            resource-->>client: 200, flux ouvert, événement fragment
        end
        loop Chaque fragment suivant
            ollama-->>useCase: Fragment
            resource-->>client: Événement fragment
        end
        alt Arrêt normal
            ollama-->>useCase: Fin, arrêt normal
            useCase->>admitter: Rend la place
            resource-->>client: Événement d'achèvement
        else Arrêt à la longueur, panne ou échéance
            ollama--xuseCase: Fin anormale
            useCase->>admitter: Rend la place
            resource-->>client: Événement d'erreur, code stable
        else Départ du client
            client--xresource: Connexion fermée
            useCase->>admitter: Rend la place
        end
    end
```

Le statut 200 part avec le premier fragment, pas à l'appel du moteur ni à la place obtenue : jusque-là, un refus ou une panne reçoit la réponse ordinaire (DLG-05). Il dit que le flux est ouvert, pas que la sortie est entière. Seul l'événement final le dit. La boucle et les trois issues qui la suivent ne valent que pour un flux ouvert.

### Quels types portent la conversation et les fragments ?

**Type** : `classDiagram` (UML) · **Portée** : existant après H-32 et cible, noms ajoutés proposés · **Exigences** : DLG-01, DLG-02, DLG-04

```mermaid
classDiagram
    class GenerationRequest {
        <<record>>
        usage
        instruction
        text
        messages
        schema
    }
    class ChatMessage {
        <<record>>
        role
        content
    }
    class GenerationPort {
        <<interface>>
        +generate(route, request, remaining) Answer
        +stream(route, request, remaining, sink) StreamEnd
    }
    class FragmentSink {
        <<interface>>
        +accept(fragment) void
    }
    class StreamEnd {
        <<enumeration>>
        COMPLETE
        TRUNCATED
    }
    class OllamaAdapter {
        <<adapter>>
    }
    GenerationRequest --> ChatMessage : porte, à la place du texte
    GenerationPort <|.. OllamaAdapter : implémente
    GenerationPort ..> FragmentSink : pousse vers
    GenerationPort ..> StreamEnd : renvoie
```

`ChatMessage` est le type existant du domaine. `FragmentSink` garde le domaine sans dépendance à Jakarta ni à Quarkus : la ressource en fournit la réalisation, un test en fournit une autre (ARCH-007, accepté).

### Par quels états passe un flux ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : DLG-04, DLG-05, DLG-07

```mermaid
stateDiagram-v2
    state "Demande reçue" as Recue
    state "Refusée, réponse ordinaire" as Refusee
    state "Attente du premier fragment, place tenue" as Attente
    state "Flux ouvert, place tenue" as Ouvert
    state "Achevé" as Acheve
    state "Terminé en erreur" as Erreur
    state "Abandonné par le client" as Abandonne
    [*] --> Recue
    Recue --> Refusee: refus avant l'inférence
    Recue --> Attente: place obtenue
    Attente --> Refusee: panne, sortie coupée ou échéance
    Attente --> Abandonne: connexion fermée
    Attente --> Ouvert: premier fragment, statut 200
    Ouvert --> Acheve: arrêt normal
    Ouvert --> Erreur: arrêt à la longueur, panne ou échéance
    Ouvert --> Abandonne: connexion fermée
    Refusee --> [*]
    Acheve --> [*]
    Erreur --> [*]
    Abandonne --> [*]
```

Les sorties de « Attente du premier fragment » et de « Flux ouvert » rendent la place. Aucun état ne permet de reprendre un flux.

### La demande ouvre-t-elle un flux ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : DLG-01, DLG-02, DLG-05, DLG-06

```mermaid
flowchart TD
    debut(["Demande autorisée, usage déclaré"]) --> forme{"Texte seul, ou conversation bien formée ?"}
    forme -->|Non| invalide["400 INVALID_INPUT"]
    forme -->|Oui| flux{"Flux demandé ?"}
    flux -->|Non| entiere(["Admission, puis réponse entière"])
    flux -->|Oui| schema{"Schéma de sortie présent ?"}
    schema -->|Oui| invalide
    schema -->|Non| admission{"Place obtenue ?"}
    admission -->|Non| refus["429, réponse ordinaire"]
    admission -->|Oui| premier{"Premier fragment reçu ?"}
    premier -->|Non| panne["502, 503 ou 504, réponse ordinaire"]
    premier -->|Oui| ouvert(["Flux ouvert"])
```

Tout refus et toute panne antérieurs au premier fragment tombent avant l'ouverture du flux : un client n'a qu'un chemin d'erreur à lire tant qu'aucun fragment n'est parti.

## Decisions

- **D1 — La conversation voyage dans la demande.** La passerelle ne stocke rien (invariant du projet) : l'application renvoie tous les tours. Écarté : un identifiant de conversation, qui demanderait un stockage et sa purge.
- **D2 — La borne de 12 000 points de code vaut pour la consigne et tous les messages.** Aucun seuil nouveau, donc aucun nombre maximal de tours : une conversation longue se résume ou se coupe chez l'application.
- **D3 — Le flux se demande par `Accept`, pas par un champ.** Le corps garde ses quatre propriétés ; le client qui n'envoie pas l'en-tête garde la réponse entière.
- **D4 — Un flux finit toujours par un événement d'issue.** Un flux qui se ferme sans lui est une erreur pour le client. C'est le pendant de GNR-07 : une sortie coupée n'est jamais présentée comme entière.
- **D5 — Pas de flux pour une sortie à schéma** (DLG-06). Un objet ne se valide qu'entier ; l'envoyer par morceaux rendrait des fragments que la passerelle n'a pas contrôlés.
- **D6 — La place d'admission est tenue jusqu'à la fin du flux.** Un seul traitement actif (ARCH-008, accepté) : un flux lent retarde les autres comme une génération entière.
- **D7 — Mécanisme de flux : celui de l'extension REST déclarée.** [Existant vérifié] `quarkus-rest` écrit un flux d'événements à partir d'un `Multi` renvoyé par la ressource, sous `@Produces(MediaType.SERVER_SENT_EVENTS)` et `@RestStreamElementType`, sans dépendance de plus (guide « Quarkus REST », section « Server-Sent Event (SSE) support », https://quarkus.io/guides/rest). `GenerationStream` réalise `FragmentSink` au-dessus de ce `Multi` et ne le rend à l'extension qu'au premier fragment. Le départ du client se détecte par la fin de la demande, comme pour une réponse entière (`Cancellation`) : l'annulation du `Multi` n'arrive pas quand le client ferme la connexion, ce que `StreamDepartureTest` établit sur une connexion HTTP/1.1, flux ouvert et avant le premier fragment. La fin de la demande interrompt la génération, qui ferme l'appel au moteur, rend la place et journalise `CANCELLED`.

## Sécurité et confidentialité

Les messages d'une conversation sont des entrées non fiables comme le texte : bornés, sans rôle `system` (DLG-02), absents des journaux (DLG-08). Un message `assistant` vient du client et n'est pas vérifié : la passerelle ne garantit pas qu'il reprend une sortie réelle.

Les fragments partent avant que la sortie soit jugée entière : l'application ne doit pas agir sur un flux sans son événement d'achèvement.

## Concurrence et admission

Un flux tient la place active pendant toute la génération. L'échéance totale de 30 s borne le flux entier. Elle suffit à la série mesurée sur Ollama, d'une sortie de 400 jetons au plus sur un modèle chargé (`docs/benchmarks/h34/rapport.md`). [Question] Suffit-elle à une sortie plus longue ou à un modèle à charger ? Non mesuré ; une échéance propre au flux serait une décision du propriétaire.

## Observabilité

Par flux : application, usage, issue, attente, durée jusqu'au premier fragment, durée totale, nombre de fragments. Aucun contenu.

## Vérification

| Exigence | Preuve |
| --- | --- |
| DLG-01, DLG-02, DLG-03, DLG-06 | Tests de contrat sur moteur simulé, corps reçu par le moteur lu par le test |
| DLG-04, DLG-05, DLG-07 | Tests de contrat qui lisent le flux événement par événement ; départ du client par `StreamDepartureTest` ; fin d'un flux dont la génération échoue hors du contrat par `GenerationStreamTest` |
| DLG-08 | Marqueurs synthétiques cherchés dans le journal, et ligne de la demande présente |
| DLG-04 sur moteur réel | Essai du banc ; indéterminé tant qu'il n'est pas exécuté |

Ce qui ne se prouve pas : l'arrêt du calcul dans Ollama quand le client part, limite assumée du projet.

## Migration Plan

Le changement est additif. Une application garde la réponse entière tant qu'elle n'envoie ni `messages` ni l'en-tête de flux. Retour : l'application cesse de les envoyer. Retour au fournisseur direct : inchangé, par l'option de l'application (T10).

## Risks / Trade-offs

- [Client qui prend un flux tronqué pour une réponse] → événement final obligatoire (D4), documenté dans l'intégration.
- [Flux lent qui garde le moteur] → échéance totale (DLG-07) et tour de rôle par application.
- [Conversation qui grossit jusqu'à la borne] → refus explicite 400 ou 422 ; la réduction est à la charge de l'application.
- [Usage à venir] → aucune application n'envoie encore de flux ; JARVIS adapte « approfondir » dans son dépôt, après ce changement.

## Open Questions

- [Question] JARVIS affiche-t-il les fragments tels quels, ou attend-il des phrases entières ? Sans effet sur le contrat.
- [Question] Un profil `EMBEDDED` qualifié pour une question unique se comporte-t-il de même en conversation ? À qualifier par Watchtower.

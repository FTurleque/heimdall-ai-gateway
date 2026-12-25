# Vues — génération locale

> **Version** : 1.1.1  
> **LastUpdate** : 2026-12-25  
> **But** : Détailler, en UML, la route d'un usage, la règle d'instruction, l'ordre des refus d'une génération et les états de son flux.

Capacités : `local-generation` (GNR-01 à GNR-10), décrite par sa [spécification](../../../openspec/specs/local-generation/spec.md), et `interactive-generation` (DLG-01 à DLG-08), décrite par sa [spécification](../../../openspec/specs/interactive-generation/spec.md). Parties : Génération, Profils et instruction. Décision : [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md). Sources : `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, générations](../arc42/05-vue-blocs.md#générations) |
| Séquence avec refus | [Chapitre 6.9](../arc42/06-vue-execution.md#69-générer-sur-consigne), [chapitre 6.10](../arc42/06-vue-execution.md#610-générer-au-fil-de-leau) pour le flux |
| Classes | [Classes d'une route](#classes-dune-route) |
| Activité | [Activité : demande qui atteint le moteur](#activité--demande-qui-atteint-le-moteur) |
| Cas d'utilisation | [Cas d'utilisation](#cas-dutilisation) |
| États | [États d'un flux](#états-dun-flux) ; admission : [place d'admission](local-summary.md#états--place-dadmission) |
| Paquets | [Chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) : aucun paquet ne s'ajoute |
| Contexte, déploiement | [Chapitre 3](../arc42/03-contexte-perimetre.md), [chapitre 7](../arc42/07-vue-deploiement.md) |
| Stockage | Non applicable : ni la consigne ni la conversation ne survivent à la demande |

## Cas d'utilisation

**Question** : Qui peut demander une génération ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : existant dans HEIMDALL ; ARGOS et JARVIS sont des clients visés, non adaptés · **Exigences** : GNR-04

```mermaid
flowchart LR
    argos["ARGOS"]
    jarvis["JARVIS"]
    minos["MINOS"]
    subgraph heimdall["HEIMDALL"]
        generer(["Demander une génération"])
        resumer(["Demander un résumé"])
        vecteurs(["Demander des vecteurs"])
        droit(["Vérifier le droit de l'opération"])
        usage(["Vérifier l'usage de l'application"])
    end
    argos --- generer
    argos --- resumer
    jarvis --- generer
    jarvis --- vecteurs
    minos --- vecteurs
    generer -.->|inclut| droit
    generer -.->|inclut| usage
    resumer -.->|inclut| droit
    vecteurs -.->|inclut| droit
```

MINOS n'a aucun usage de génération : son client ne porte pas ce droit. Une application déclare autant d'usages qu'elle a de réglages distincts.

## Classes d'une route

**Question** : Quels types portent la route et la règle d'instruction ?

**Type** : UML `classDiagram` · **Portée** : existant, paquets `domain`, `application`, `ollama` et `rest` · **Exigences** : GNR-02, GNR-03, GNR-05, GNR-06, DLG-01, DLG-04

```mermaid
classDiagram
    class GenerateUseCase {
        +authorize(token) Recognised
        +declares(client, usage) boolean
        +execute(client, request, receivedAtNanos) Generation
        +stream(client, request, receivedAtNanos, sink) Streamed
    }
    class GenerationRoutes {
        +names(usage) boolean
        +declares(client, usage) boolean
        +route(client, usage) GenerationRoute
    }
    class GenerationRequest {
        <<record>>
        usage
        instruction
        text
        messages
        schema
        +turns() List~ChatMessage~
    }
    class GenerationRoute {
        <<record>>
        model
        strategy
        contextTokens
        outputTokens
        +base(model, contextTokens, outputTokens) GenerationRoute
        +of(profile) GenerationRoute
        +accept(request) void
        +requireRoom(request, runtimeInstructionBytes) void
        +messages(request) List~ChatMessage~
        +acceptsRuntime(carriesInstruction) boolean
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
    class GenerationStream {
        +open() Multi
        +accept(fragment) void
    }
    class StreamEnd {
        <<enumeration>>
        COMPLETE
        TRUNCATED
    }
    class OllamaAdapter {
        <<adapter>>
        +requireLocal(route) void
    }
    class PromptStrategy {
        <<enumeration>>
        EMBEDDED
        INJECTED
    }
    class ModelProfile
    class OutputSchema
    class Answer
    GenerateUseCase --> GenerationRoutes : lit la route de l'usage
    GenerateUseCase --> GenerationPort : demande
    GenerationRoutes --> GenerationRoute : associe à un usage
    GenerationRoute --> PromptStrategy : applique
    GenerationRoute ..> ModelProfile : se construit depuis
    GenerationRoute ..> GenerationRequest : contrôle
    GenerationRequest --> OutputSchema : porte, facultatif
    GenerationPort <|.. OllamaAdapter : implémente
    GenerationPort ..> Answer : renvoie
    GenerationPort ..> StreamEnd : renvoie
    GenerationPort ..> FragmentSink : pousse les fragments
    FragmentSink <|.. GenerationStream : implémente
    GenerationStream --> GenerateUseCase : exécute en flux
```

`GenerationRoute.accept` porte dans le domaine la règle d'[ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md) et les bornes : la ressource n'en décide aucune. Une route de modèle de base est `INJECTED` ; une route lue d'un manifeste prend la stratégie et les bornes du manifeste. `OutputSchema`, `Answer`, `ModelProfile` et `PromptStrategy` servent aussi aux résumés. `GenerationRequest.turns` rend la conversation, ou le texte comme unique tour `user` : la route contrôle et compte les deux de la même façon. `GenerationStream` vit dans `rest` et réalise `FragmentSink`, interface du domaine : le format des événements reste hors de `domain` et d'`application`.

## Activité : demande qui atteint le moteur

**Question** : Quelle demande atteint le moteur ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `GenerateUseCase`, `GenerationRoutes` et `GenerationRoute` · **Exigences** : GNR-01, GNR-04, GNR-05, GNR-06, DLG-01, DLG-02, DLG-06

```mermaid
flowchart TD
    debut(["Demande autorisée"]) --> nom{"Nom d'usage bien formé ?"}
    nom -->|Non| invalide["400 INVALID_INPUT"]
    nom -->|Oui| route{"Usage déclaré pour l'application ?"}
    route -->|Non| interdit["403 FORBIDDEN"]
    route -->|Oui| flux{"Flux demandé avec un schéma ?"}
    flux -->|Oui| invalide
    flux -->|Non| forme{"Texte, ou conversation de tours user et assistant finie par user, jamais les deux ?"}
    forme -->|Non| invalide
    forme -->|Oui| borne{"Aucun tour blanc, consigne et tours dans 12 000 points de code ?"}
    borne -->|Non| invalide
    borne -->|Oui| strategie{"Stratégie de la route ?"}
    strategie -->|INJECTED| injectee{"Consigne présente ?"}
    strategie -->|EMBEDDED| integree{"Consigne absente ?"}
    injectee -->|Non| invalide
    integree -->|Non| invalide
    injectee -->|Oui| contexte{"Tient dans le contexte ?"}
    integree -->|Oui| contexte
    contexte -->|Non| limite["422 CONTEXT_LIMIT"]
    contexte -->|Oui| admission(["Admission, puis moteur"])
```

Ces refus précèdent l'admission : aucun ne prend de place ni de quota. Le contexte compte les octets UTF-8 de la consigne et de chaque tour, 64 jetons de gabarit, 32 par tour au-delà du premier, et la sortie maximale de la route, comme une borne haute du nombre de jetons. Une conversation trop longue est refusée entière : aucun tour n'est retiré. Après l'admission, `OllamaAdapter` ajoute l'instruction que porte le runtime d'une route `EMBEDDED` et refuse de même un dépassement.

## États d'un flux

**Question** : Quand une demande de flux reçoit-elle une réponse ordinaire, et comment un flux finit-il ?

**Type** : UML `stateDiagram-v2` · **Portée** : existant, `GenerationStream` et `GenerateUseCase.stream` · **Exigences** : DLG-04, DLG-05, DLG-07

```mermaid
stateDiagram-v2
    [*] --> Controle : Demande de flux reçue
    Controle --> Refusee : Refus, place refusée
    Controle --> Attente : Place obtenue
    Attente --> Refusee : Panne ou échéance avant le premier fragment
    Attente --> Abandonnee : Départ du client
    Attente --> Ouvert : Premier fragment, statut 200
    Ouvert --> Ouvert : Fragment
    Ouvert --> Acheve : Arrêt normal, événement done
    Ouvert --> EnErreur : Sortie coupée, panne ou échéance, événement error
    Ouvert --> Abandonnee : Départ du client
    Refusee --> [*] : Réponse JSON, statut du refus
    Acheve --> [*]
    EnErreur --> [*]
    Abandonnee --> [*] : Journal CANCELLED
```

La place d'admission est tenue de `Attente` à la sortie de `Ouvert`, et rendue par chacune des issues. Un flux ouvert finit par un seul événement final ; `Abandonnee` n'en envoie aucun, faute de lecteur. Une sortie coupée à la borne de jetons mène à `EnErreur` avec `BAD_RESPONSE`, après ses fragments.

## Traçabilité

| Élément | Preuve |
| --- | --- |
| Droit et usage | [`GenerateUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateUseCaseTest.java), [`GenerationSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationSettingsTest.java) |
| Route, instruction et bornes | [`GenerationRouteTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationRouteTest.java) |
| Scénarios de la capacité | [`GenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationContractTest.java), sur moteur simulé ; [rapport H-32](../../benchmarks/h32/rapport.md) |
| Conversation, bornes et contexte | [`ConversationTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ConversationTest.java) |
| Flux, issue finale et place tenue | [`GenerateStreamUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateStreamUseCaseTest.java), [`InteractiveGenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InteractiveGenerationContractTest.java), [`StreamDepartureTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/StreamDepartureTest.java), sur moteur simulé ; [rapport H-34](../../benchmarks/h34/rapport.md) |

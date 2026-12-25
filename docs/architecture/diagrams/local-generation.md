# Vues — génération locale

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-25  
> **But** : Détailler, en UML, la route d'un usage, la règle d'instruction et l'ordre des refus d'une génération.

Capacité : `local-generation` (GNR-01 à GNR-10), décrite par le changement [`generation-locale`](../../../openspec/changes/generation-locale/specs/local-generation/spec.md). Parties : Génération, Profils et instruction. Décision : [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md). Sources : `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, générations](../arc42/05-vue-blocs.md#générations) |
| Séquence avec refus | [Chapitre 6.9](../arc42/06-vue-execution.md#69-générer-sur-consigne) |
| Classes | [Classes d'une route](#classes-dune-route) |
| Activité | [Activité : demande qui atteint le moteur](#activité--demande-qui-atteint-le-moteur) |
| Cas d'utilisation | [Cas d'utilisation](#cas-dutilisation) |
| États | Admission : [place d'admission](local-summary.md#états--place-dadmission) ; une génération n'a pas d'état propre |
| Paquets | [Chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) : aucun paquet ne s'ajoute |
| Contexte, déploiement | [Chapitre 3](../arc42/03-contexte-perimetre.md), [chapitre 7](../arc42/07-vue-deploiement.md) |
| Stockage | Non applicable : la consigne ne survit pas à la demande |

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

**Type** : UML `classDiagram` · **Portée** : existant, paquets `domain`, `application` et `ollama` · **Exigences** : GNR-02, GNR-03, GNR-05, GNR-06

```mermaid
classDiagram
    class GenerateUseCase {
        +authorize(token) Client
        +declares(client, usage) boolean
        +execute(client, request, receivedAtNanos) Generation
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
        schema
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
```

`GenerationRoute.accept` porte dans le domaine la règle d'[ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md) et les bornes : la ressource n'en décide aucune. Une route de modèle de base est `INJECTED` ; une route lue d'un manifeste prend la stratégie et les bornes du manifeste. `OutputSchema`, `Answer`, `ModelProfile` et `PromptStrategy` servent aussi aux résumés.

## Activité : demande qui atteint le moteur

**Question** : Quelle demande atteint le moteur ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `GenerateUseCase`, `GenerationRoutes` et `GenerationRoute` · **Exigences** : GNR-01, GNR-04, GNR-05, GNR-06

```mermaid
flowchart TD
    debut(["Demande autorisée"]) --> nom{"Nom d'usage bien formé ?"}
    nom -->|Non| invalide["400 INVALID_INPUT"]
    nom -->|Oui| route{"Usage déclaré pour l'application ?"}
    route -->|Non| interdit["403 FORBIDDEN"]
    route -->|Oui| borne{"Texte non blanc, consigne et texte dans 12 000 points de code ?"}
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

Ces refus précèdent l'admission : aucun ne prend de place ni de quota. Le contexte compte les octets UTF-8 de la consigne et du texte, 64 jetons de gabarit et la sortie maximale de la route, comme une borne haute du nombre de jetons. Après l'admission, `OllamaAdapter` ajoute l'instruction que porte le runtime d'une route `EMBEDDED` et refuse de même un dépassement.

## Traçabilité

| Élément | Preuve |
| --- | --- |
| Droit et usage | [`GenerateUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateUseCaseTest.java), [`GenerationSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationSettingsTest.java) |
| Route, instruction et bornes | [`GenerationRouteTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationRouteTest.java) |
| Scénarios de la capacité | [`GenerationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationContractTest.java), sur moteur simulé ; [rapport H-32](../../benchmarks/h32/rapport.md) |

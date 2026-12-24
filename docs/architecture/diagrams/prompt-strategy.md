# Vues — stratégie de prompt

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-24  
> **But** : Détailler, en UML, qui possède l'instruction système d'un modèle et ce que la passerelle envoie.

Capacité : [`prompt-strategy`](../../../openspec/specs/prompt-strategy/spec.md) (PRS-01 à PRS-07). Partie : Profils et instruction. Décisions : [ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md) et [ARCH-006](../adr/ARCH-006-lecture-des-manifestes-de-watchtower.md), acceptées.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, résumés](../arc42/05-vue-blocs.md#résumés-disponibilité-et-transport) : ManifestReader, ModelProfile, OllamaAdapter |
| Séquence avec refus | [Séquence : appel d'un profil](#séquence--appel-dun-profil) |
| Classes | [Classes de la stratégie](#classes-de-la-stratégie) |
| États | [États : runtime d'un profil](#états--runtime-dun-profil) |
| Activité | [Activité : démarrage permis ou refusé](#activité--démarrage-permis-ou-refusé) |
| Contexte | [Contexte : origine d'un profil](#contexte--origine-dun-profil) |
| Paquets | [Chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) : `watchtower` ne dépend que de `domain`, Jackson et SnakeYAML |
| Cas d'utilisation | Non applicable : le client ne choisit ni profil ni stratégie |
| Déploiement | Non applicable : le manifeste est un fichier local, le Compose n'en configure aucun |
| Stockage | Non applicable : la longueur de l'instruction reste en mémoire, son texte n'est pas gardé |

## Contexte : origine d'un profil

**Question** : D'où vient un profil ?

**Type** : `C4Context` · **Portée** : existant · **Exigences** : PRS-01, PRS-03

```mermaid
C4Context
    title Origine d'un profil de modèle

    Person(exploitant, "Exploitant", "Désigne le manifeste d'un profil")
    System_Ext(watchtower, "Watchtower", "Qualifie les profils et publie leur manifeste")
    System(heimdall, "HEIMDALL", "Lit la stratégie et appelle le modèle")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(exploitant, heimdall, "Configure le chemin du manifeste")
    Rel(watchtower, heimdall, "Fournit un manifeste", "Fichier YAML")
    Rel(heimdall, ollama, "Lit le runtime et demande une inférence", "HTTP/JSON")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

HEIMDALL lit un fichier : il n'appelle jamais Watchtower. Sans manifeste, il appelle un modèle de base avec sa propre instruction.

## Activité : démarrage permis ou refusé

**Question** : Le démarrage est-il permis ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant · **Exigences** : PRS-01, PRS-04

```mermaid
flowchart TD
    debut(["Démarrage"]) --> manifeste{"Manifeste configuré ?"}
    manifeste -->|Non| base["Modèle de base, INJECTED"]
    manifeste -->|Oui| fichier{"64 Kio et 20 niveaux au plus,<br/>sans ancre ni alias ?"}
    fichier -->|Non| invalide["Arrêt : MANIFEST_INVALID<br/>et nom du champ"]
    fichier -->|Oui| champs{"Champs requis et<br/>stratégie connue ?"}
    champs -->|Non| invalide
    champs -->|Oui| profil["Profil du manifeste"]
    base --> proprietaire{"Un seul propriétaire<br/>de l'instruction ?"}
    profil --> proprietaire
    proprietaire -->|Non| double["Arrêt : opération et profil nommés"]
    proprietaire -->|Oui| fin(["Service démarré"])
```

Un profil `EMBEDDED` exige l'absence d'instruction configurée, `INJECTED` exige sa présence. Le message d'un manifeste invalide ne cite aucune valeur du fichier. Celui d'un double propriétaire nomme le profil. Aucun ne cite l'instruction.

## États : runtime d'un profil

**Question** : Quand un profil est-il appelable ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant, `OllamaAdapter` · **Exigences** : PRS-02, PRS-03

```mermaid
stateDiagram-v2
    state "Runtime non inspecté" as inconnu
    state "Conforme à la stratégie" as conforme
    state "Contraire à la stratégie" as contraire
    [*] --> inconnu
    inconnu --> conforme: /api/show conforme
    inconnu --> contraire: /api/show contraire
    conforme --> contraire: runtime remplacé
    contraire --> conforme: runtime rétabli
    conforme --> inconnu: description illisible
    contraire --> inconnu: description illisible
```

Seul l'état « conforme » laisse partir une demande ; les deux autres répondent 503. L'inspection a lieu au chargement et à chaque sonde, pas à chaque demande : un runtime remplacé entre deux inspections n'est pas vu avant la suivante.

## Séquence : appel d'un profil

**Question** : Que vérifie la passerelle avant d'appeler un profil ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant · **Exigences** : PRS-02, PRS-03, PRS-05, PRS-07

```mermaid
sequenceDiagram
    autonumber
    participant modelKeeper as ModelKeeper
    participant summarizeUseCase as SummarizeUseCase
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant modelProfile as ModelProfile
    participant ollama as Ollama

    modelKeeper->>ollamaAdapter: Demande le chargement
    ollamaAdapter->>ollama: POST /api/show
    ollama-->>ollamaAdapter: Description du runtime
    ollamaAdapter->>ollamaAdapter: Garde la longueur de l'instruction
    summarizeUseCase->>ollamaAdapter: Demande un résumé
    ollamaAdapter->>modelProfile: Le runtime convient-il ?
    alt Runtime contraire ou non inspecté
        ollamaAdapter-->>summarizeUseCase: UNAVAILABLE, aucune inférence
    else Profil EMBEDDED
        ollamaAdapter->>ollama: Texte seul, sans system ni options
        ollama-->>ollamaAdapter: Réponse
    else Modèle INJECTED
        ollamaAdapter->>ollama: Message system, texte et options
        ollama-->>ollamaAdapter: Réponse
    end
```

Un message `system` remplacerait l'instruction intégrée d'un profil `EMBEDDED` ([essai](../../benchmarks/h20/rapport.md)) : la passerelle n'en envoie donc jamais à ce profil.

## Classes de la stratégie

**Question** : Quels types portent la stratégie ?

**Type** : `classDiagram` (UML) · **Portée** : existant · **Exigences** : PRS-01, PRS-04, PRS-05

```mermaid
classDiagram
    class ManifestReader {
        <<adapter>>
        +read(manifest)$ ModelProfile
    }
    class ModelProfile {
        <<record>>
        id
        version
        model
        contextTokens
        outputTokens
        +base(model, contextTokens, outputTokens)$ ModelProfile
        +requireInstructionOwner(operation, instructionSet)
        +messages(instruction, user) List~ChatMessage~
        +sendsOptions() boolean
        +acceptsRuntime(carriesInstruction) boolean
    }
    class PromptStrategy {
        <<enumeration>>
        EMBEDDED
        INJECTED
    }
    class ChatMessage {
        <<record>>
        role
        content
    }
    class OllamaAdapter {
        <<adapter>>
    }
    ManifestReader ..> ModelProfile : produit
    ModelProfile --> PromptStrategy : déclare
    ModelProfile ..> ChatMessage : construit
    OllamaAdapter --> ModelProfile : applique
```

La règle vit dans `ModelProfile` ; l'adaptateur l'applique sans tester lui-même le nom d'un profil.

## Preuves

[`ManifestReaderTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestReaderTest.java), [`PromptStrategyTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/PromptStrategyTest.java), [`EmbeddedProfileContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbeddedProfileContractTest.java), [rapport H-20](../../benchmarks/h20/rapport.md).

# Vues — stratégie de prompt

> **Version** : 1.4.1  
> **LastUpdate** : 2026-12-29  
> **But** : Détailler, en UML, qui possède l'instruction système d'un modèle, quel runtime la passerelle accepte et ce qu'elle lui envoie.

Capacité : [`prompt-strategy`](../../../openspec/specs/prompt-strategy/spec.md) (PRS-01 à PRS-09) et [`profile-identity`](../../../openspec/specs/profile-identity/spec.md) (PID-01 à PID-06). Partie : Profils et instruction. Décisions : [ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md), [ARCH-006](../adr/ARCH-006-lecture-des-manifestes-de-watchtower.md) et [ARCH-011](../adr/ARCH-011-identite-du-profil-servi.md), acceptées.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, résumés](../arc42/05-vue-blocs.md#résumés-disponibilité-et-transport) : ManifestReader, ModelProfile, RuntimeCheck, OllamaAdapter |
| Séquence avec refus | [Séquence : appel d'un profil](#séquence--appel-dun-profil) |
| Classes | [Classes de la stratégie](#classes-de-la-stratégie) |
| États | [États : runtime d'un profil](#états--runtime-dun-profil) |
| Activité | [Activité : démarrage permis ou refusé](#activité--démarrage-permis-ou-refusé) |
| Compte des jetons | [Séquence](#séquence--première-demande-dun-profil-à-longue-instruction), [séquence après un échec](#séquence--demandes-après-une-mesure-échouée), [activité](#activité--demande-acceptée-refusée-ou-différée), [états](#états--compte-dune-instruction), [classes](#classes-du-compte) |
| Contexte | [Contexte : origine d'un profil](#contexte--origine-dun-profil) |
| Paquets | [Chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) : `watchtower` ne dépend que de `domain`, Jackson et SnakeYAML |
| Cas d'utilisation | Non applicable : le client ne choisit ni profil ni stratégie |
| Déploiement | Non applicable : le manifeste est un fichier local, le Compose n'en configure aucun |
| Stockage | Non applicable : la longueur et le compte de l'instruction restent en mémoire, son texte n'est pas gardé |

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

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant · **Exigences** : PRS-01, PRS-04, PID-01, PID-02

```mermaid
flowchart TD
    debut(["Démarrage"]) --> liste{"Liste des statuts absente,<br/>ou sans design ni retired ?"}
    liste -->|Non| cle["Arrêt : clé nommée"]
    liste -->|Oui| manifeste{"Manifeste configuré ?"}
    manifeste -->|Non| base["Modèle de base, INJECTED"]
    manifeste -->|Oui| reglee{"Liste des statuts réglée ?"}
    reglee -->|Non| cle
    reglee -->|Oui| fichier{"64 Kio et 20 niveaux au plus,<br/>sans ancre ni alias ?"}
    fichier -->|Non| invalide["Arrêt : MANIFEST_INVALID<br/>et nom du champ"]
    fichier -->|Oui| champs{"Champs requis et<br/>stratégie connue ?"}
    champs -->|Non| invalide
    champs -->|Oui| condense{"Condensé de runtime déclaré ?"}
    condense -->|Non| invalide
    condense -->|Oui| statut{"Statut admis ?"}
    statut -->|Non| cle
    statut -->|Oui| profil["Profil du manifeste"]
    base --> proprietaire{"Un seul propriétaire<br/>de l'instruction ?"}
    profil --> proprietaire
    proprietaire -->|Non| double["Arrêt : opération et profil nommés"]
    proprietaire -->|Oui| fin(["Service démarré"])
```

Les mêmes contrôles valent pour le résumé et pour chaque usage de génération ; un usage n'a pas de propriétaire à vérifier au démarrage, sa consigne vient de la demande. Un profil `EMBEDDED` exige l'absence d'instruction configurée, `INJECTED` exige sa présence. Le message d'un manifeste invalide ne cite aucune valeur du fichier. Celui d'un double propriétaire nomme le profil. Aucun ne cite l'instruction.

## États : runtime d'un profil

**Question** : Quand un profil est-il appelable ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant, `OllamaAdapter` et `RuntimeCheck` · **Exigences** : PRS-02, PRS-03, PID-02, PID-03

```mermaid
stateDiagram-v2
    state "Runtime non inspecté" as inconnu
    state "Conforme à la stratégie" as conforme
    state "Contraire à la stratégie" as contraire
    state "Runtime non qualifié" as refuse
    [*] --> inconnu
    inconnu --> conforme: condensé, version et /api/show conformes
    inconnu --> refuse: condensé différent ou moteur trop ancien
    conforme --> refuse: runtime remplacé sous le même nom
    refuse --> conforme: runtime rétabli
    inconnu --> contraire: /api/show contraire
    conforme --> contraire: instruction du runtime changée
    contraire --> conforme: runtime rétabli
    conforme --> inconnu: description illisible
    contraire --> inconnu: description illisible
```

Seul l'état « conforme » laisse partir une demande ; les autres répondent 503. Le condensé et la version d'un profil publié se comparent à chaque demande, au chargement et à chaque sonde. L'instruction que porte le runtime du résumé se lit au chargement et à chaque sonde ; celle d'une route de génération, à chaque demande. Un modèle de base n'a ni condensé ni version à comparer : l'état « non qualifié » ne le concerne pas.

## Séquence : appel d'un profil

**Question** : Que vérifie la passerelle avant d'appeler un profil ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant, résumé ; une génération suit le même ordre, avec `/api/show` à chaque demande · **Exigences** : PRS-02, PRS-03, PRS-05, PRS-07, PID-02, PID-03, PID-05

```mermaid
sequenceDiagram
    autonumber
    participant modelKeeper as ModelKeeper
    participant summarizeUseCase as SummarizeUseCase
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant modelProfile as ModelProfile
    participant ollama as Ollama

    modelKeeper->>ollamaAdapter: Demande le chargement
    ollamaAdapter->>ollama: GET /api/tags, puis /api/version si une version minimale est déclarée
    ollamaAdapter->>modelProfile: Le condensé et la version conviennent-ils ?
    ollamaAdapter->>ollama: POST /api/show
    ollama-->>ollamaAdapter: Description du runtime
    ollamaAdapter->>ollamaAdapter: Garde la longueur de l'instruction
    summarizeUseCase->>ollamaAdapter: Demande un résumé
    ollamaAdapter->>modelProfile: Le runtime convient-il ?
    alt Runtime contraire ou non inspecté
        ollamaAdapter-->>summarizeUseCase: UNAVAILABLE, aucune inférence
    else Condensé différent ou moteur trop ancien
        ollamaAdapter->>ollama: GET /api/tags, /api/version
        ollamaAdapter-->>summarizeUseCase: UNAVAILABLE, aucune inférence
    else Profil EMBEDDED, runtime qualifié
        ollamaAdapter->>ollama: GET /api/tags, /api/version
        ollamaAdapter->>ollama: Texte seul, sans system ni options
        ollama-->>ollamaAdapter: Réponse
    else Modèle INJECTED
        ollamaAdapter->>ollama: Message system, texte et options
        ollama-->>ollamaAdapter: Réponse
    end
```

Un message `system` remplacerait l'instruction intégrée d'un profil `EMBEDDED` ([essai](../../benchmarks/h20/rapport.md)) : la passerelle n'en envoie donc jamais à ce profil.

## Activité : demande acceptée, refusée ou différée

**Question** : Une demande tient-elle dans le contexte d'un profil ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `InputBound`, profil `EMBEDDED` · **Exigences** : PRS-07 à PRS-09

```mermaid
flowchart TD
    debut(["Demande admise"]) --> compte{"Compte mesuré ?"}
    compte -->|Oui| mesuree{"Compte + texte + gabarit + sortie<br/>dans le contexte ?"}
    compte -->|Non| octets{"Octets de l'instruction + texte + gabarit + sortie<br/>dans le contexte ?"}
    mesuree -->|Oui| inference(["Inférence"])
    mesuree -->|Non| refus(["422 CONTEXT_LIMIT"])
    octets -->|Oui| inference
    octets -->|Non| sans{"Texte + gabarit + sortie<br/>dans le contexte ?"}
    sans -->|Non| refus
    sans -->|Oui| differe(["503 UNAVAILABLE, mesure lancée<br/>si aucune n'a échoué depuis moins d'une période"])
```

Le texte compte toujours un jeton par octet, borne haute sûre. Seule l'instruction, la même à chaque demande, est comptée par le moteur. Une instruction courte, comme celle d'Alfred, suit la branche des octets et ne déclenche une mesure que pour un texte long.

## Séquence : première demande d'un profil à longue instruction

**Question** : Que reçoit une demande avant et après la mesure ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant, génération ; le résumé suit la même règle, et son échauffement reprend dès la mesure faite · **Exigences** : PRS-08, PRS-09

```mermaid
sequenceDiagram
    autonumber
    participant client as Application
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant instructionMeter as InstructionMeter
    participant probe as «adapter» OllamaInstructionProbe
    participant ollama as Ollama

    client->>ollamaAdapter: Demande, par la route d'un profil à longue instruction
    ollamaAdapter->>instructionMeter: Compte mesuré ?
    alt Compte absent, la demande tiendrait sans l'instruction
        ollamaAdapter->>instructionMeter: Demande la mesure
        ollamaAdapter-->>client: 503 UNAVAILABLE, aucune inférence pour elle
        Note over instructionMeter: Attend que la place active se libère
        instructionMeter->>probe: Mesure
        probe->>ollama: Condensé et version, texte fixe sans option ni troncature, puis condensé
        alt Compte rapporté, condensé inchangé
            ollama-->>probe: prompt_eval_count
            probe-->>instructionMeter: Jetons de l'instruction
        else Panne, échéance, compte absent, runtime remplacé ou instruction trop longue
            probe-->>instructionMeter: Échec, daté, aucun compte retenu
        end
        Note over instructionMeter: Rend la place active
    else La demande tient, par le compte ou, sans lui, par les octets
        ollamaAdapter->>ollama: Texte seul, sans system ni option
        ollama-->>ollamaAdapter: Sortie
        ollamaAdapter-->>client: 200
    else La demande dépasse le contexte
        ollamaAdapter-->>client: 422 CONTEXT_LIMIT, aucune inférence
    end
```

La demande qui déclenche la mesure n'attend pas son résultat : elle tient la place active, et un chargement à froid peut durer plus que son échéance. La mesure interdit la troncature (`truncate: false`) : sans cela, Ollama coupe une instruction plus longue que le contexte et en rapporte un compte trop bas ([mesure](../../benchmarks/h43/rapport.md)).

## Séquence : demandes après une mesure échouée

**Question** : Que deviennent deux demandes après un échec de mesure ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant, `InstructionMeter` · **Exigences** : PRS-09-S3, PRS-09-S5, PRS-09-S6

```mermaid
sequenceDiagram
    autonumber
    participant client as Application
    participant ollamaAdapter as «adapter» OllamaAdapter
    participant instructionMeter as InstructionMeter
    participant probe as «adapter» OllamaInstructionProbe

    client->>ollamaAdapter: Première demande
    ollamaAdapter->>instructionMeter: Demande la mesure
    ollamaAdapter-->>client: 503 UNAVAILABLE
    instructionMeter->>probe: Mesure, sous la place active
    probe-->>instructionMeter: Échec
    instructionMeter->>instructionMeter: Rend la place et date l'échec du profil
    client->>ollamaAdapter: Deuxième demande
    ollamaAdapter->>instructionMeter: Demande la mesure
    alt Période de rafraîchissement en cours
        instructionMeter->>instructionMeter: Ne lance rien, la place reste libre
    else Période écoulée
        instructionMeter->>probe: Nouvelle mesure
    end
    ollamaAdapter-->>client: 503 UNAVAILABLE
```

La réponse est la même dans les deux cas : l'attente épargne la place active. Une place qui ne se libère pas à temps compte comme un échec. L'attente se compte par profil : l'échec de l'un ne retarde pas la mesure d'un autre.

## États : compte d'une instruction

**Question** : Par quels états passe le compte d'un profil ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant, `InstructionMeter` · **Exigences** : PRS-08, PRS-09

```mermaid
stateDiagram-v2
    state "Absent" as absent
    state "En mesure" as enMesure
    state "Échec récent" as echec
    state "Mesuré" as mesure
    [*] --> absent
    absent --> enMesure: demande qui en a besoin, ou préchauffage du résumé
    enMesure --> mesure: compte rapporté, condensé inchangé
    enMesure --> echec: panne, échéance, place non libérée, compte absent,<br/>runtime remplacé ou instruction trop longue
    echec --> echec: demande avant la fin de la période, aucune mesure
    echec --> enMesure: demande ou préchauffage après la période
    mesure --> [*]: arrêt du service
```

Le compte ne se périme pas : un autre condensé que celui du manifeste est refusé avant tout calcul de borne. Il ne survit pas à un redémarrage.

## Classes du compte

**Question** : Quels types portent la borne et la mesure ?

**Type** : `classDiagram` (UML) · **Portée** : existant · **Exigences** : PRS-08, PRS-09

```mermaid
classDiagram
    class InputBound {
        <<record>>
        contextTokens
        outputTokens
        +decide(sentBytes, turns, carriedBytes, carriedTokens) Room
    }
    class Room {
        <<enumeration>>
        FITS
        EXCEEDS
        NEEDS_COUNT
    }
    class InstructionCounts {
        <<interface>>
        +tokens(profile) OptionalInt
        +request(profile)
    }
    class InstructionProbe {
        <<interface>>
        +count(profile, remaining) int
    }
    class InstructionMeter {
        retryDelay
        +awaitCount(profile) boolean
        +close()
    }
    class Failure {
        <<record>>
        code
        atNanos
    }
    class OllamaInstructionProbe {
        <<adapter>>
    }
    class OllamaAdapter {
        <<adapter>>
    }
    InputBound --> Room : rend
    OllamaAdapter --> InputBound : applique
    OllamaAdapter --> InstructionCounts : lit
    InstructionCounts <|.. InstructionMeter : implémente
    InstructionMeter --> InstructionProbe : mesure par
    InstructionMeter --> Failure : garde le dernier, par profil
    InstructionProbe <|.. OllamaInstructionProbe : implémente
```

## Classes de la stratégie

**Question** : Quels types portent la stratégie ?

**Type** : `classDiagram` (UML) · **Portée** : existant · **Exigences** : PRS-01, PRS-04, PRS-05, PID-01 à PID-03

```mermaid
classDiagram
    class ManifestReader {
        <<adapter>>
        +read(manifest)$ ModelProfile
        +readServed(manifest)$ ModelProfile
    }
    class ModelProfile {
        <<record>>
        id
        version
        model
        runtime
        +base(model, contextTokens, outputTokens)$ ModelProfile
        +requireInstructionOwner(operation, instructionSet)
        +messages(instruction, user) List~ChatMessage~
        +requireAdmitted(admitted)
        +label() String
    }
    class RuntimeRule {
        <<record>>
        strategy
        contextTokens
        outputTokens
        +sendsOptions() boolean
        +acceptsRuntime(carriesInstruction) boolean
    }
    class Qualification {
        <<record>>
        status
        runtimeDigest
        minimumEngineVersion
        +runsDigest(digest) boolean
        +runsEngine(version) boolean
    }
    class ProfileStatus {
        <<enumeration>>
        DESIGN
        EXPERIMENTAL
        CANDIDATE
        STABLE
        DEPRECATED
        RETIRED
    }
    class EngineVersion {
        <<record>>
        +parse(text)$ EngineVersion
        +atLeast(minimum) boolean
    }
    class RuntimeCheck {
        +require(profile, deadline)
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
    ModelProfile --> RuntimeRule : porte
    RuntimeRule --> PromptStrategy : déclare
    ModelProfile ..> ChatMessage : construit
    ModelProfile --> Qualification : porte, ou aucune
    Qualification --> ProfileStatus : déclare
    Qualification --> EngineVersion : exige au moins
    OllamaAdapter --> RuntimeCheck : fait vérifier le runtime
    RuntimeCheck ..> Qualification : applique
    OllamaAdapter --> ModelProfile : applique
```

La règle vit dans `ModelProfile` et dans sa `RuntimeRule`, que porte aussi la route d'un usage ; l'adaptateur l'applique sans tester lui-même le nom d'un profil. `read` rend le verdict commun avec Watchtower ; `readServed` exige en plus le condensé du runtime.

## Preuves

[`ManifestReaderTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestReaderTest.java), [`PromptStrategyTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/PromptStrategyTest.java), [`EmbeddedProfileContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbeddedProfileContractTest.java), [`ProfileIdentityTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ProfileIdentityTest.java), [`ManifestContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestContractTest.java), [`InputBoundTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InputBoundTest.java), [`InstructionMeterTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InstructionMeterTest.java), [`OllamaInstructionProbeTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ollama/OllamaInstructionProbeTest.java), [`InstructionCountContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InstructionCountContractTest.java), [`InstructionRetryContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InstructionRetryContractTest.java), [rapport H-20](../../benchmarks/h20/rapport.md), [rapport H-35](../../benchmarks/h35/rapport.md), [rapport H-43](../../benchmarks/h43/rapport.md).

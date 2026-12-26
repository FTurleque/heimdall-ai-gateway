# Design

**Profil** : complet

## Context

[Existant vérifié] `GenerationRoute.requireRoom` et `OllamaAdapter.summarize` additionnent les octets de l'instruction, ceux du texte, 64 jetons de gabarit, 32 par tour supplémentaire et la sortie réservée. Au-delà du contexte, la demande reçoit 422 `CONTEXT_LIMIT` avant inférence.

[Existant vérifié] La passerelle lit la longueur de l'instruction dans la réponse de `/api/show` et compare le condensé du runtime à celui du manifeste avant chaque appel (`RuntimeCheck`, PID-02). Tout autre runtime est refusé : un compte mesuré sur le runtime qualifié reste donc valable jusqu'à l'arrêt du service.

[Existant vérifié] La réponse finale d'Ollama porte `prompt_eval_count`. Six demandes de suite sur la même instruction rapportent chacune de 1 720 à 1 761 jetons (`docs/benchmarks/h39/bornes-reel.json`) : le compte ne tombe pas quand l'instruction a déjà servi. La passerelle ne lit pas ce champ.

Exigences : `openspec/changes/compte-des-jetons/specs/prompt-strategy/spec.md`. Décisions en vigueur : ARCH-005, ARCH-008 et ARCH-011 (acceptés).

## Goals / Non-Goals

**Goals:**

- servir un profil à longue instruction sans jamais laisser le moteur tronquer une demande ;
- ne rien coûter aux profils dont l'instruction est courte.

**Non-Goals:**

- compter exactement les jetons d'une demande ;
- charger d'avance le modèle d'un usage de génération (R-16, R-17).

## Composants et contrats

| Bloc | Paquet | Responsabilité | Change |
| --- | --- | --- | --- |
| `InputBound` | `domain` | Règle unique de la borne : tient, ne tient pas, ou mesure requise ; partagée par le résumé et la génération | Nouveau |
| `InstructionCounts` | `domain` | Port : rend le compte mesuré d'un profil, ou demande sa mesure | Nouveau |
| `InstructionProbe` | `domain` | Port : fait compter l'instruction par le moteur | Nouveau |
| `InstructionMeter` | `application` | Réalise `InstructionCounts` : une mesure à la fois, dans la place active, hors quota ; garde le compte en mémoire | Nouveau |
| `OllamaInstructionProbe` | `ollama` | Réalise `InstructionProbe` : appel de mesure et lecture de `prompt_eval_count` | Nouveau |
| `GenerationRoute`, `OllamaAdapter` | `domain`, `ollama` | Appliquent `InputBound` | Modifié |
| `ModelKeeper` | `application` | Attend la mesure que demande un préchauffage refusé, puis le reprend | Modifié |
| `GatewayFactory`, `Lifecycle` | `rest` | Assemblent la mesure et l'arrêtent avec le service | Modifié |

Aucune clé nouvelle : la mesure est bornée par `heimdall.engine.load-timeout`, qui borne déjà le chargement et le préchauffage. Le contrat HTTP ne change pas.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs mesurent et emploient le compte ? | Identité et admission ; Moteur et disponibilité | PRS-07 à PRS-09 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Que reçoit une demande avant et après la mesure ? | Identité et admission ; Moteur et disponibilité | PRS-08, PRS-09 | `docs/architecture/diagrams/prompt-strategy.md` |
| Classes | UML | Quels types portent la règle ? | Identité et admission ; Moteur et disponibilité | PRS-08, PRS-09 | `docs/architecture/diagrams/prompt-strategy.md` |
| États | UML | Par quels états passe le compte d'un profil ? | Moteur et disponibilité | PRS-08, PRS-09 | `docs/architecture/diagrams/prompt-strategy.md` |
| Activité | flowchart, adaptation UML | Comment une demande est-elle acceptée, refusée ou différée ? | Identité et admission | PRS-07 à PRS-09 | `docs/architecture/diagrams/prompt-strategy.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change, `domain` ne connaît que le JDK (ARCH-007) | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucune relation externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : le compte vit en mémoire, la passerelle ne stocke rien | — | — | — |

### Quels blocs mesurent et emploient le compte ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : PRS-07 à PRS-09

```mermaid
C4Component
    title Compte des jetons — parties touchées

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux et rapporte leurs jetons")

    Container_Boundary(passerelle, "Passerelle") {
        Component(modelKeeper, "ModelKeeper", "Java", "Existant : charge et préchauffe le modèle des résumés")
        Component(ollamaAdapter, "«adapter» OllamaAdapter", "Java", "Existant : borne et transmet une demande")
        Component(inputBound, "InputBound", "Java", "Cible : décide si une demande tient")
        Component(instructionMeter, "InstructionMeter", "Java", "Cible : mesure une instruction et garde son compte")
        Component(ollamaInstructionProbe, "«adapter» OllamaInstructionProbe", "Java", "Cible : fait compter l'instruction par le moteur")
        Component(admissionGate, "AdmissionGate", "Java", "Existant : place active unique")
    }

    Rel(modelKeeper, instructionMeter, "Attend le compte qui manque à l'échauffement")
    Rel(ollamaAdapter, inputBound, "Demande si le texte tient")
    Rel(ollamaAdapter, instructionMeter, "Lit le compte ou demande la mesure")
    Rel(instructionMeter, admissionGate, "Prend la place active")
    Rel(instructionMeter, ollamaInstructionProbe, "Lance une mesure")
    Rel(ollamaInstructionProbe, ollama, "Envoie un texte fixe", "HTTP/JSON, boucle locale")
    Rel(ollamaAdapter, ollama, "Demande une inférence", "HTTP/JSON, boucle locale")
```

La règle est dans `InputBound`, une seule fois pour le résumé et la génération. La mesure est un appel distinct de celui d'une demande.

### Que reçoit une demande avant et après la mesure ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible, génération ; le résumé suit la même règle · **Exigences** : PRS-08, PRS-09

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
        probe->>ollama: Condensé et version, texte fixe sans option, puis condensé
        alt Compte rapporté, condensé inchangé
            ollama-->>probe: prompt_eval_count
            probe-->>instructionMeter: Jetons de l'instruction
        else Panne, échéance, compte absent ou runtime remplacé
            probe-->>instructionMeter: Échec, rien n'est retenu
        end
        Note over instructionMeter: Rend la place active
    else Compte présent et la demande tient
        ollamaAdapter->>ollama: Texte seul, sans system ni option
        ollama-->>ollamaAdapter: Sortie
        ollamaAdapter-->>client: 200
    else La demande dépasse le contexte
        ollamaAdapter-->>client: 422 CONTEXT_LIMIT, aucune inférence
    end
```

La demande qui déclenche la mesure n'attend pas son résultat : elle tient la place active, et un chargement à froid peut durer plus que son échéance.

### Quels types portent la règle ?

**Type** : `classDiagram` (UML) · **Portée** : cible · **Exigences** : PRS-08, PRS-09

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
    class InstructionMeter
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
    InstructionProbe <|.. OllamaInstructionProbe : implémente
```

`NEEDS_COUNT` sépare un refus définitif d'un refus temporaire : sans lui, l'application recevrait 422 et abandonnerait une demande valable.

### Par quels états passe le compte d'un profil ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : PRS-08, PRS-09

```mermaid
stateDiagram-v2
    state "Absent" as absent
    state "En mesure" as enMesure
    state "Mesuré" as mesure
    [*] --> absent
    absent --> enMesure: demande qui en a besoin, ou préchauffage du résumé
    enMesure --> mesure: compte rapporté, condensé inchangé
    enMesure --> absent: panne, échéance, compte absent ou runtime remplacé
    mesure --> [*]: arrêt du service
```

L'état « Mesuré » ne se périme pas : un autre condensé que celui du manifeste est refusé avant tout calcul de borne.

### Comment une demande est-elle acceptée, refusée ou différée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible, profil `EMBEDDED` · **Exigences** : PRS-07 à PRS-09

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
    sans -->|Oui| differe(["503 UNAVAILABLE, mesure lancée"])
```

Un profil à instruction courte, comme Alfred, suit la branche des octets et ne déclenche une mesure que pour un texte long.

## Decisions

- **D1 — Le moteur compte l'instruction** (PRS-08) [Décision du propriétaire, 26 décembre 2026]. Écartés : un ratio d'octets par jeton, qui peut sous-estimer et laisser le moteur tronquer ; un tokeniseur embarqué, dépendance à garder identique à celui de chaque modèle ; un compte déclaré par Watchtower, qui change le manifeste d'un autre dépôt et se croit sans preuve. Demander à Watchtower une instruction plus courte ou un contexte plus grand reste possible, mais ne règle que ce profil.
- **D2 — Le compte entier de l'appel de mesure sert de borne à l'instruction.** Il peut donc dépasser de quelques jetons les octets d'une instruction très courte. Il comprend l'instruction, le gabarit et le texte fixe de la mesure : il la majore. Le gabarit de 64 jetons et les 32 par tour s'y ajoutent sans changement.
- **D3 — La mesure n'envoie aucune option** (ARCH-005). Limiter la sortie à un jeton la raccourcirait, mais ARCH-005 interdit toute option à un profil `EMBEDDED`. Elle dure donc au plus la sortie du profil, une fois par démarrage. Sa sortie est ignorée, même tronquée : seul le compte est lu.
- **D4 — Mesure à la demande pour un usage, au préchauffage pour le résumé.** Mesurer chaque profil au démarrage chargerait des modèles que personne n'emploie et pourrait évincer celui des résumés (R-17). Le résumé charge déjà son modèle : sans mesure, un profil à longue instruction ne serait jamais prêt. Son préchauffage est tenté d'abord ; refusé faute de compte, il attend la mesure qu'il a demandée, puis reprend. Une mesure échouée n'est relancée qu'à la période suivante.
- **D5 — 503 tant que la mesure manque** (PRS-09). 422 dirait à l'application que sa demande est trop longue, ce qui est faux.
- **D6 — Le compte reste en mémoire.** Un redémarrage coûte une mesure ; aucun fichier ne s'ajoute.
- **D7 — La mesure demande au moteur de refuser au lieu de tronquer** (PRS-08-S5) [Décision du propriétaire, 26 décembre 2026]. Le corps porte `truncate: false` ; un 400 est un échec de mesure, donc aucun compte n'est retenu et l'application garde 503. Constaté sur Ollama 0.40.25 ([mesure](../../../docs/benchmarks/h43/rapport.md)). Ce champ n'est ni un message `system`, ni un `template`, ni une option de génération : ARCH-005 (accepté) ne l'interdit pas. Écarté : reconnaître un compte tronqué à sa valeur, qu'une instruction entière peut aussi avoir. Contrepartie : une instruction réellement trop longue donne 503 à chaque demande, et une mesure à chaque fois ; la ligne de journal de l'échec en donne la cause.

## Sécurité et confidentialité

Le texte de la mesure est fixe et synthétique. L'instruction n'est ni lue pour être gardée, ni journalisée ; seul un nombre de jetons est conservé. L'appel suit les mêmes contrôles qu'une demande : boucle locale, cloud désactivé, condensé (SEC-001, ARCH-011, acceptés). Une application ne peut provoquer qu'une mesure à la fois, et son quota borne les relances.

## Concurrence et admission

La mesure prend la place active, hors quota, comme le préchauffage : le moteur n'exécute jamais deux inférences. Les autres demandes attendent ou expirent pendant sa durée. Deux demandes simultanées lancent une seule mesure. L'arrêt du service l'interrompt ; la place est rendue dans tous les cas.

## Observabilité

Une ligne de journal au succès, avec le profil, sa version et le nombre de jetons ; une ligne au changement d'état en cas d'échec, avec le code. Les demandes différées comptent parmi les 503 des compteurs (H-37). L'état publié par `/health/ready` ne change pas.

## Vérification

| Exigence | Preuve prévue |
| --- | --- |
| PRS-07 | `EmbeddedProfileContractTest`, scénarios inchangés |
| PRS-08 | `InputBoundTest` à la borne exacte et un octet au-delà ; `OllamaInstructionProbeTest` et `InstructionCountContractTest` sur moteur simulé pour S1 à S5 |
| PRS-09 | `InstructionMeterTest` pour l'unicité, l'échec et la place rendue ; `InstructionCountContractTest` pour les codes |
| Mutation | `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation` détecte la suppression de chaque refus |
| Moteur réel | Essai avec Brainiac et son contexte publié de 8 192 : compte relevé, demandes servies, rapport sans texte |

Ce qui ne sera pas prouvé : le comportement du runtime que Watchtower a qualifié. Celui du poste porte le même nom et un autre condensé ; l'essai emploie un manifeste d'essai et le dit.

## Migration Plan

Aucun réglage à changer. Pour revenir en arrière, réinstaller la version précédente : aucun état n'est laissé. Une application garde son fournisseur direct (T10).

## Risks / Trade-offs

- [Le moteur rapporte un compte trop bas] → 64 jetons de gabarit et le texte fixe de la mesure restent en marge ; l'essai réel compare le compte mesuré à celui de demandes de longueurs connues ; sans compte, la borne en octets s'applique.
- [La première demande d'un usage reçoit 503] → documenté pour l'exploitant, qui peut envoyer une demande d'essai après le démarrage.
- [La mesure occupe le moteur] → une fois par profil et par démarrage, au plus `heimdall.engine.load-timeout`.
- [Une instruction plus longue que le contexte réel] → le moteur la tronque, répond 200 et rapporte environ la moitié du contexte ([mesure](../../../docs/benchmarks/h43/rapport.md)). Sans parade, la borne accepterait des demandes sur une instruction coupée : D7.

## Open Questions

- [Hypothèse à valider] Une version d'Ollama qui ignorerait `truncate` rapporterait un compte tronqué. Preuve nécessaire : le même essai sur la version minimale que déclare le manifeste.

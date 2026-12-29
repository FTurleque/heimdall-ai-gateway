# Design

**Profil** : complet

## Context

[Existant vérifié] `OllamaAdapter` compte 441 lignes et réalise le résumé, la génération et son flux. Son constructeur exige déjà que le gabarit contienne `{text}` une seule fois. La balise `article` apparaît aussi dans l'instruction et dans le gabarit par défaut d'`application.properties`.

[Existant vérifié] `SummaryReferenceTest` compare le corps envoyé pour un résumé à un corps de référence ; `ContractBoundsTest` compare des bornes du code au contrat ; `ArchitectureTest` contrôle les dépendances d'ARCH-007.

Exigences : `openspec/changes/structurer-adaptateur/specs/`.

## Goals / Non-Goals

**Goals:** une règle, un endroit, un nom commun ; un adaptateur qui ne fait que traduire vers le moteur.

**Non-Goals:** changer un octet envoyé au moteur, ou une réponse rendue.

## Composants et contrats

| Bloc | Paquet | Change |
| --- | --- | --- |
| `SummaryPrompt` | `domain` | Nouveau : gabarit, balise, neutralisation ; refuse un gabarit sans balises, ou dont un chevron ouvert touche au texte |
| `RuntimeRule` | `domain` | Nouveau : stratégie, contexte, sortie ; `sendsOptions` et `acceptsRuntime` une seule fois |
| `ModelProfile`, `GenerationRoute` | `domain` | Portent une `RuntimeRule` |
| `Answer.Text` | `domain` | Composant `text` ; la réponse HTTP garde ses champs `summary` et `text` |
| `OutputCheck` | `domain` | Nouveau : longueur et sortie blanche, pour une réponse entière comme pour un flux ; porte la seule constante de la borne commune de sortie |
| `ChatBody` | `ollama` | Nouveau : corps de `/api/chat` pour les deux opérations |
| `OllamaAdapter` | `ollama` | Ne garde que l'enchaînement des appels et la lecture |
| `ClientSettings`, `UsageSettings` | `rest` | Nouveaux : lisent les clients et les usages, avec leurs refus |
| `ProfileSettings` | `rest` | Nouveau : lit le modèle ou le profil de chaque opération et les statuts admis, que `UsageSettings` partage avec le résumé et les vecteurs |
| `GatewayFactory` | `rest` | Ne garde que l'assemblage |
| `HttpSupport` | `rest` | Porte la borne du schéma, commune aux opérations |

Aucun port ne s'ajoute. `InferencePort`, `GenerationPort` et `EmbeddingPort` ont été examinés : leurs signatures restent.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Où va chaque responsabilité ? | Moteur et disponibilité ; Résumé ; Assemblage et configuration | Consignes parasites | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Quelles lectures précèdent une inférence ? | Moteur et disponibilité | PID-02, LOC-02 | `docs/architecture/diagrams/local-generation.md` |
| Classes | UML | Quels types portent les règles communes ? | Résumé ; Profils et instruction ; Moteur et disponibilité | Consignes parasites, PRS-07 | `docs/architecture/arc42/05-vue-blocs.md` |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Quand un gabarit est-il refusé ? | Résumé ; Assemblage et configuration | INJ-05, INJ-06 | `docs/architecture/diagrams/local-summary.md` |
| Paquets | flowchart, adaptation UML | Les dépendances d'ARCH-007 tiennent-elles ? | Moteur et disponibilité ; Assemblage et configuration | — | `docs/architecture/arc42/05-vue-blocs.md` |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port réseau, conteneur ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Où va chaque responsabilité ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : Consignes parasites

```mermaid
C4Component
    title Adaptateur et assemblage — blocs après le changement

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    Container_Boundary(passerelle, "Passerelle") {
        Component(factory, "GatewayFactory", "Java, paquet rest", "Modifié : assemble seulement")
        Component(clientSettings, "ClientSettings", "Java, paquet rest", "Nouveau : lit les applications")
        Component(usageSettings, "UsageSettings", "Java, paquet rest", "Nouveau : lit les usages et leurs bornes")
        Component(profileSettings, "ProfileSettings", "Java, paquet rest", "Nouveau : lit les profils")
        Component(prompt, "SummaryPrompt", "Java, paquet domain", "Nouveau : gabarit et balises")
        Component(rule, "RuntimeRule", "Java, paquet domain", "Nouveau : règles du runtime")
        Component(output, "OutputCheck", "Java, paquet domain", "Nouveau : longueur et sortie blanche")
        Component(adapter, "OllamaAdapter", "Java, paquet ollama", "Modifié : enchaîne les appels")
        Component(body, "ChatBody", "Java, paquet ollama", "Nouveau : corps de l'appel")
    }

    Rel(factory, clientSettings, "Fait lire")
    Rel(factory, usageSettings, "Fait lire")
    Rel(factory, profileSettings, "Fait lire")
    Rel(usageSettings, profileSettings, "Demande le profil d'un usage")
    Rel(factory, prompt, "Construit, ou refuse le gabarit")
    Rel(adapter, prompt, "Demande le message")
    Rel(adapter, body, "Construit la demande")
    Rel(adapter, output, "Fait contrôler la sortie")
    Rel(body, rule, "Lit les options permises")
    Rel(adapter, ollama, "Demande une inférence", "HTTP/JSON, boucle locale")
```

### Quelles lectures précèdent une inférence ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant, à mesurer · **Exigences** : PID-02, LOC-02

```mermaid
sequenceDiagram
    autonumber
    participant useCase as GenerateUseCase
    participant adapter as OllamaAdapter
    participant ollama as Ollama

    useCase->>adapter: Demande, place active tenue
    adapter->>ollama: GET /api/status
    alt Cloud désactivé
        opt Route qui nomme un profil
            adapter->>ollama: GET /api/tags
            break Modèle absent ou condensé différent
                adapter-->>useCase: UNAVAILABLE
            end
            opt Manifeste avec une version minimale du moteur
                adapter->>ollama: GET /api/version
                break Moteur trop ancien
                    adapter-->>useCase: UNAVAILABLE
                end
            end
        end
        adapter->>ollama: POST /api/show
        alt Modèle absent, ou runtime contraire à la stratégie
            adapter-->>useCase: UNAVAILABLE
        else Demande sans place dans le contexte
            adapter-->>useCase: CONTEXT_LIMIT, ou UNAVAILABLE si seul le compte manque
        else Runtime attendu
            adapter->>ollama: GET /api/ps, puis chargement si besoin
            adapter->>ollama: POST /api/chat
            adapter-->>useCase: Sortie
        end
    else Cloud actif ou état illisible
        adapter-->>useCase: UNAVAILABLE
    end
```

La tâche 4.1 vérifie cette suite dans le journal du moteur simulé et publie la durée de chaque lecture sur un Ollama réel.

### Quels types portent les règles communes ?

**Type** : `classDiagram` (UML) · **Portée** : cible · **Exigences** : Consignes parasites, PRS-07

```mermaid
classDiagram
    class RuntimeRule {
        <<record>>
        +strategy PromptStrategy
        +contextTokens int
        +outputTokens int
        +sendsOptions() boolean
        +acceptsRuntime(carriesInstruction) boolean
    }
    class ModelProfile {
        <<record>>
    }
    class GenerationRoute {
        <<record>>
    }
    class OutputCheck {
        +COMMON_OUTPUT_LENGTH int
        +add(piece) void
        +requireContent() void
    }
    class SummaryPrompt {
        <<record>>
        +message(text) String
    }
    class Text {
        <<record>>
        +text String
    }
    class Answer {
        <<interface>>
    }
    class ChatBody
    class OllamaAdapter {
        <<adapter>>
    }
    ModelProfile --> RuntimeRule
    GenerationRoute --> RuntimeRule
    Text ..|> Answer
    ChatBody --> RuntimeRule : options permises
    OllamaAdapter --> ChatBody
    OllamaAdapter --> SummaryPrompt
    OllamaAdapter --> OutputCheck
    OllamaAdapter --> Answer : renvoie
```

### Quand un gabarit est-il refusé ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : INJ-05, INJ-06

```mermaid
flowchart TD
    debut(["Gabarit réglé"]) --> texte{"Contient le texte<br/>une seule fois ?"}
    texte -->|Non| refus(["Arrêt, clé nommée"])
    texte -->|Oui| ouvre{"Dernière balise article<br/>avant le texte ouvrante ?"}
    ouvre -->|Non| refus
    ouvre -->|Oui| ferme{"Première balise après<br/>le texte fermante ?"}
    ferme -->|Non| refus
    ferme -->|Oui| chevron{"Chevron laissé ouvert<br/>contre le texte ?"}
    chevron -->|Oui| refus
    chevron -->|Non| accepte(["Démarrage"])
```

### Les dépendances d'ARCH-007 tiennent-elles ?

**Type** : `flowchart`, adaptation du diagramme de paquets UML · **Portée** : cible · **Exigences** : aucune, structure

```mermaid
flowchart TD
    subgraph gateway["io.heimdall.gateway"]
        rest["rest<br/>ClientSettings, UsageSettings, ProfileSettings"]
        application["application"]
        ollama["ollama<br/>ChatBody"]
        watchtower["watchtower"]
        domain["domain<br/>RuntimeRule, SummaryPrompt, OutputCheck"]
    end
    rest --> application
    rest --> ollama
    rest --> watchtower
    rest --> domain
    application --> domain
    ollama --> domain
    watchtower --> domain
```

Aucune flèche ne s'ajoute : les blocs nouveaux suivent les dépendances que contrôle `ArchitectureTest`.

## Decisions

- **D1 — Prouver l'identité avant de déplacer.** Les corps de référence couvrent d'abord la génération et son flux, comme `SummaryReferenceTest` le fait pour le résumé.
- **D2 — Refuser un gabarit sans balises.** Écarté : déduire la balise du gabarit, une règle de plus à tester pour un réglage que seul le banc emploie, avec un gabarit sans balises qu'il remplace par `<article>{text}</article>`.
- **D3 — Une valeur commune plutôt qu'un héritage.** Les records restent des records ; `RuntimeRule` porte la règle partagée.
- **D4 — Garder le contrat HTTP.** `Answer.Text` change de composant, pas la réponse.
- **D5 — Mesurer les lectures sans les réduire.** Chaque lecture protège une exigence. Le rapport donne le coût ; le propriétaire décide ensuite.
- **D6 — Mécanisme.** Cherché dans le JDK et le code : `record` et `String.indexOf` suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

La neutralisation de la balise change de paquet avec ses tests. Au passage, les expressions de `domain` et `ollama` qui lisent un texte de client évitent tout retour arrière coûteux (AUD-SEC-22, information).

## Concurrence et admission

Aucun changement : l'ordre des contrôles, de l'admission et des appels reste celui de la vue de séquence.

## Observabilité

Aucun changement de journal ni de compteur.

## Vérification

| Constat ou exigence | Preuve |
| --- | --- |
| INJ-05, INJ-06 | Test de `SummaryPrompt`, puis démarrage refusé dans une application lancée |
| AUD-ARC-11, AUD-ARC-12 | Corps de référence inchangés pour les deux opérations et le flux ; `ContractBoundsTest` compare la borne commune au contrat |
| AUD-ARC-13 | `ClientSettingsTest`, `GenerationSettingsTest` et `VectorSettingsTest` inchangés dans leurs attentes |
| AUD-ARC-14 | `ArchitectureTest` ; aucun usage de `SummaryResource` hors du résumé |
| AUD-PER-11 | Rapport : durée de chaque lecture, médiane et 95e centile, moteur réel ; sinon indéterminée |

## Migration Plan

Une extraction à la fois, tests verts à chaque pas. Un exploitant qui a réglé `heimdall.engine.message-template` vérifie ses balises. Retour : redéployer la version antérieure. Retour au fournisseur direct : chaque application rétablit son fournisseur, sans lien avec ce changement.

## Risks / Trade-offs

- [Remaniement qui change une demande au moteur] → D1 ; toute différence de corps arrête la tâche.
- [Plus de quarante fichiers touchés] → les renommages de la tâche 3.3 se font en dernier, et la relecture les lit à part.
- [Conflit avec H-48 et H-49] → ce changement passe après eux.

## Open Questions

Aucune.

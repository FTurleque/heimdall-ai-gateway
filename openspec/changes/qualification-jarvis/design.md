# Design

**Profil** : complet

## Context

Contrats actuels de JARVIS : `docs/etude/integration.md` (vecteurs `nomic-embed-text` en 768 dimensions, lots de 32). Contrat vectoriel : `docs/api/heimdall.yaml`, exigences `openspec/specs/local-embeddings/spec.md`, conception `openspec/changes/archive/2026-12-23-contrat-vectoriel/`.

## Goals / Non-Goals

**Goals:** isoler la migration des vecteurs de tout le reste.

**Non-Goals:** changer les réponses de JARVIS.

## Composants et contrats

| Bloc | Emplacement | Responsabilité |
| --- | --- | --- |
| Option de vecteurs | JARVIS | Choisir le fournisseur, indépendamment du texte |
| Collection parallèle | Qdrant de JARVIS | Porter la signature de son espace |
| Contrôle de lot | JARVIS | Nombre, ordre, dimension, valeurs finies |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs l'intégration ajoute-t-elle ? | Vecteurs ; JARVIS | JAR-01, JAR-02, JAR-05 | `docs/etude/integration.md` |
| Séquence | UML | Que devient un lot de documents ? | Vecteurs ; JARVIS | JAR-01, JAR-02, JAR-05 | `docs/architecture/diagrams/local-embeddings.md` |
| Classes | UML | Quels types JARVIS ajoute-t-il ? | JARVIS | JAR-01, JAR-02, JAR-03, JAR-05 | documentation de JARVIS |
| États | UML | Dans quel ordre basculer ? | JARVIS | JAR-01, JAR-04 | `docs/etude/integration.md` |
| Activité | flowchart, adaptation UML | Un point peut-il être lu ou écrit ? | JARVIS | JAR-02, JAR-05 | `docs/etude/integration.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun paquet de HEIMDALL ne change ; ceux de JARVIS se décrivent dans son dépôt | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : JARVIS figure déjà dans `docs/architecture/diagrams/local-embeddings.md` ; retirer sa mention « cible » à la livraison | — | — | — |
| Déploiement | C4 | Où s'exécute l'intégration ? | Déploiement ; JARVIS | JAR-01, JAR-03 | `docs/architecture/arc42/07-vue-deploiement.md` |
| Contexte | C4 | Non applicable : JARVIS figure déjà dans la vue d'arc42 §3 ; seuls les vecteurs y passent par HEIMDALL dans ce changement | — | — | — |
| Stockage | entité-relation | Que garde chaque collection ? | JARVIS | JAR-01, JAR-05 | documentation de JARVIS |

### Quels blocs l'intégration ajoute-t-elle ?

**Type** : `C4Component` · **Portée** : cible dans JARVIS, existant dans HEIMDALL · **Exigences** : JAR-01, JAR-02, JAR-05

```mermaid
C4Component
    title JARVIS — blocs ajoutés

    Container_Boundary(jarvis, "JARVIS") {
        Component(indexation, "Indexation et recherche", "Java", "Existant : découpe, écrit et cherche")
        Component(fournisseurActuel, "EmbeddingService", "Java", "Existant : appelle Ollama, inchangé")
        Component(fournisseur, "Fournisseur HEIMDALL", "Java", "Cible : destination approuvée, jeton et lot")
        Component(controle, "Contrôle de compatibilité", "Java", "Cible : compare lot et signature avant tout accès")
        ComponentDb(initial, "Collection initial", "Qdrant", "Existant : jamais réécrit")
        ComponentDb(parallele, "Collection parallèle", "Qdrant", "Cible : porte la signature de son espace")
    }
    System_Ext(heimdall, "HEIMDALL", "Contrôle l'accès des applications au moteur")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(indexation, fournisseurActuel, "Par défaut")
    Rel(indexation, fournisseur, "Si activé")
    Rel(fournisseurActuel, ollama, "Demande un vecteur", "HTTP/JSON")
    Rel(fournisseur, heimdall, "POST /v1/vectors", "HTTP/JSON, boucle locale")
    Rel(fournisseur, controle, "Remet vecteurs et signature")
    Rel(controle, parallele, "Lit et écrit si compatible")
    Rel(indexation, initial, "Lit et écrit par défaut")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

La génération de texte ne figure pas ici : elle garde son propre client vers Ollama et sa propre option.

### Que devient un lot de documents ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible dans JARVIS, existant dans HEIMDALL · **Exigences** : JAR-01, JAR-02, JAR-05

```mermaid
sequenceDiagram
    autonumber
    participant worker as Indexation
    participant fournisseur as Fournisseur HEIMDALL
    participant heimdall as HEIMDALL
    participant ollama as Ollama
    participant collection as Collection parallèle

    worker->>fournisseur: Lot de textes
    fournisseur->>heimdall: POST /v1/vectors
    heimdall->>ollama: POST /api/embed
    alt Refus ou panne
        heimdall-->>fournisseur: 4xx, 502, 503 ou 504 et code stable
        fournisseur-->>worker: Lot en échec, aucun point écrit
    else Vecteurs et signature
        heimdall-->>fournisseur: 200, vectors et signature
        fournisseur->>fournisseur: Autant de vecteurs que de textes ?
        alt Vecteur manquant
            fournisseur-->>worker: Lot en échec, aucun point écrit
        else Signature différente de la collection
            fournisseur-->>worker: Refus, aucun point lu ni écrit
        else Lot complet et compatible
            fournisseur->>collection: Écrit tous les points du lot
            fournisseur-->>worker: Lot indexé
        end
    end
```

HEIMDALL refuse déjà un résultat incomplet du moteur (VEC-02). JARVIS vérifie quand même : le défaut existe aussi avec son fournisseur actuel.

### Quels types JARVIS ajoute-t-il ?

**Type** : `classDiagram` (UML) · **Portée** : cible dans JARVIS, noms ajoutés proposés ; le code réel se lit dans son dépôt (tâche 1.2) · **Exigences** : JAR-01, JAR-02, JAR-03, JAR-05

```mermaid
classDiagram
    class EmbeddingService {
        <<service>>
    }
    class VectorSource {
        <<interface>>
    }
    class OllamaVectorSource {
        <<adapter>>
    }
    class HeimdallVectorSource {
        <<adapter>>
    }
    class CompleteBatch {
        <<record>>
    }
    class SpaceSignature {
        <<record>>
        id
    }
    class OllamaClient {
        <<adapter>>
    }
    EmbeddingService --> VectorSource : demande
    VectorSource <|.. OllamaVectorSource : implémente
    VectorSource <|.. HeimdallVectorSource : implémente
    EmbeddingService ..> CompleteBatch : exige
    HeimdallVectorSource ..> SpaceSignature : reçoit
    note for OllamaClient "Génération de texte, inchangée"
```

`CompleteBatch` vaut pour les deux sources : la correction de JAR-02 ne dépend pas de HEIMDALL.

### Dans quel ordre basculer ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : JAR-01, JAR-04

```mermaid
stateDiagram-v2
    state "Collection initiale lue" as Initiale
    state "Collection parallèle en réindexation" as Reindexation
    state "Collection parallèle qualifiée" as Qualifiee
    state "Collection parallèle lue" as Active
    [*] --> Initiale
    Initiale --> Reindexation: créer et signer la collection
    Reindexation --> Initiale: lots en échec ou écart inexpliqué
    Reindexation --> Qualifiee: réponses de référence comparées
    Qualifiee --> Active: option activée
    Active --> Initiale: option désactivée
```

La collection initiale reste lue jusqu'à la bascule, et n'est jamais réécrite.

### Un point peut-il être lu ou écrit ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : JAR-02, JAR-05

```mermaid
flowchart TD
    debut(["Réponse de HEIMDALL"]) --> nombre{"Autant de vecteurs que de textes ?"}
    nombre -->|Non| echec["Lot entier en échec, visible au suivi"]
    nombre -->|Oui| signature{"Signature de la collection connue et égale ?"}
    signature -->|Non| refus["Refus, collection inchangée"]
    signature -->|Oui| acces(["Lecture ou écriture du lot entier"])
```

Le contrôle du nombre vient en premier : il évite de décaler textes et métadonnées.

### Où s'exécute l'intégration ?

**Type** : `C4Deployment` · **Portée** : cible · **Exigences** : JAR-01, JAR-03

```mermaid
C4Deployment
    title JARVIS et HEIMDALL sur le poste

    Deployment_Node(poste, "PC Windows", "Docker Desktop") {
        Deployment_Node(conteneurJarvis, "Conteneurs JARVIS", "Docker, jeton lu dans l'environnement") {
            Container_Ext(jarvis, "JARVIS", "Application cliente", "Recherche documentaire et conversation")
            ContainerDb_Ext(qdrant, "Qdrant", "Base vectorielle", "Collections initiale et parallèle")
        }
        Deployment_Node(jvm, "Processus HEIMDALL", "JVM 21, politique vectorielle configurée") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
        Deployment_Node(moteur, "Moteurs", "Ollama") {
            Container_Ext(ollama, "Ollama", "Serveur natif", "Calcule les vecteurs")
            Container_Ext(ollamaJarvis, "Ollama de JARVIS", "Conteneur", "Génère le texte, inchangé")
        }
    }

    Rel(jarvis, passerelle, "Demande des vecteurs", "HTTP 8085, jeton porteur")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")
    Rel(jarvis, ollamaJarvis, "Génère un texte", "HTTP/JSON")
    Rel(jarvis, qdrant, "Lit et écrit", "HTTP")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

Depuis un conteneur Docker Desktop, la passerelle native se joint par `host.docker.internal`, nom qu'elle accepte ; l'essai avec JARVIS reste à faire.

### Que garde chaque collection ?

**Type** : `erDiagram` · **Portée** : cible, collections réelles à lire dans JARVIS (tâche 1.2) · **Exigences** : JAR-01, JAR-05

```mermaid
erDiagram
    COLLECTION ||--o{ POINT : contient
    COLLECTION {
        string nom "initiale ou parallele"
        string signature_id "remplace embedding_version"
        int dimension
        string distance
    }
    POINT {
        string document
        vector vecteur
    }
```

L'identité de l'espace est portée par la collection : deux modèles de même dimension donnent deux collections.

## Decisions

- **D1 — Collection parallèle** : la collection initiale n'est jamais réécrite (DATA-001, proposé).
- **D2 — La signature remplace la version constante** comme identité de l'espace.
- **D3 — Deux options séparées** pour les vecteurs et le texte : une bascule n'entraîne pas l'autre.
- **D4 — Corriger le vecteur ignoré avant la bascule.** Ce défaut existe sans HEIMDALL : sa correction profite à JARVIS dans tous les cas.

## Sécurité et confidentialité

Les documents restent sur le poste. Les requêtes de référence utilisent des documents synthétiques.

## Concurrence et admission

La réindexation est un lot long, soumis à la file de JARVIS (ISO-02). [Existant vérifié] Le contrat accepte 32 textes par lot, la taille que JARVIS utilise, dans 262 144 octets et 30 s ; une page entière par texte peut atteindre la borne en octets avant 32. Sur processeur seul, un lot maximal dépasse l'échéance (`docs/benchmarks/m2/essai-reel-vecteurs.md`).

## Observabilité

Nombre de points par collection, signature, lots échoués.

## Vérification

| Exigence | Preuve |
| --- | --- |
| JAR-01, JAR-02, JAR-03, JAR-05 | Tests dans le dépôt JARVIS |
| JAR-04 | Essai T10, questions rejouées avant et après |

## Migration Plan

Créer la collection parallèle, réindexer, comparer les réponses, puis changer la collection lue. Retour au fournisseur direct : désactiver l'option et relire la collection initiale.

## Risks / Trade-offs

- [Durée de la réindexation] → mesurer sur un échantillon avant de tout lancer.
- [Documents ajoutés pendant la migration] → écrire dans les deux collections, ou rejouer les ajouts.

## Open Questions

- [Question] JARVIS borne-t-il ses lots en octets, ou faut-il l'ajouter ? Réponse par lecture de son code.
- [Question] Quel modèle qualifier ? `nomic-embed-text` est celui de JARVIS ; la politique vectorielle n'en approuve qu'un pour toute la passerelle, donc le même que MINOS.

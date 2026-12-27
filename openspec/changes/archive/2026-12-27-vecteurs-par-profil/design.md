# Design

**Profil** : complet

## Context

[Existant vérifié] `GatewayFactory.embed` construit une `VectorPolicy` à partir de `heimdall.vectors.*` et un `OllamaEmbeddings` pour ce modèle. `EmbedUseCase` appelle `VectorBatch.checked(vectors, texts.size())`, qui exige une dimension commune au lot, puis `VectorSignature.of` avec la dimension constatée.

[Existant vérifié] `ManifestReader.read` exige `generation.num_ctx` et `generation.num_predict` : il refuse aujourd'hui un manifeste de type `embedding`, qui n'en a pas. Le jeu de contrat de Watchtower marque ce cas `watchtower`, hors des cas communs, pour cette raison (`manifests/contract/cases.json`).

[Existant vérifié] Le catalogue de Watchtower écrit `vector_dimension: 768` dans l'entrée de Cerebro.

Exigences : `openspec/changes/vecteurs-par-profil/specs/local-embeddings/spec.md`.

## Goals / Non-Goals

**Goals:**

- faire entrer le modèle de vecteurs dans le cycle de qualification de Watchtower ;
- détecter un runtime qui ne rend pas la dimension qualifiée.

**Non-Goals:**

- changer l'espace servi : un manifeste qui désigne le modèle déjà servi rend la même signature ;
- servir deux espaces.

## Composants et contrats

| Bloc | Paquet | Responsabilité | Change |
| --- | --- | --- | --- |
| `ManifestReader` | `watchtower` | Lit un manifeste `embedding` : modèle et dimension, sans bornes de génération | Étendu |
| `VectorPolicy` | `domain` | Porte la dimension déclarée et la qualification du profil, quand il y en a une | Étendu |
| `VectorBatch` | `domain` | Compare la dimension du lot à la dimension déclarée | Étendu |
| `EmbedUseCase` | `application` | Vérifie condensé et version avant l'inférence, puis passe la dimension déclarée au contrôle du lot | Modifié |
| `GatewayConfig`, `GatewayFactory` | `rest` | Clé du manifeste ; refus au démarrage | Modifié |

Clé proposée : `heimdall.vectors.profile-manifest`, exclusive de `heimdall.vectors.model`. Le contrat HTTP ne change pas.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | D'où vient la politique vectorielle ? | Vecteurs ; Profils et instruction ; Assemblage et configuration | VEC-10, VEC-11 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Comment un lot est-il contrôlé contre le profil ? | Vecteurs ; Moteur et disponibilité | VEC-10, VEC-11, VEC-12 | `docs/architecture/diagrams/local-embeddings.md` |
| Classes | UML | Quels types portent la dimension déclarée ? | Vecteurs | VEC-10, VEC-11 | `docs/architecture/diagrams/local-embeddings.md` |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | La politique vectorielle est-elle recevable ? | Assemblage et configuration | VEC-11, VEC-12 | `docs/architecture/diagrams/local-embeddings.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change ; `rest` assemble déjà `watchtower` et `domain` | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni secret ne s'ajoute ; le manifeste est un fichier désigné par le serveur, comme pour une route | — | — | — |
| Contexte | C4 | Non applicable : Watchtower fournit déjà des manifestes à la passerelle | — | — | — |
| Stockage | entité-relation | Non applicable : la passerelle ne lit ni n'écrit aucun index | — | — | — |

### D'où vient la politique vectorielle ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : VEC-10, VEC-11

```mermaid
C4Component
    title Vecteurs par profil — blocs touchés

    System_Ext(watchtower, "Watchtower", "Publie le manifeste de Cerebro")
    System_Ext(ollama, "Ollama", "Calcule les vecteurs")

    Container_Boundary(passerelle, "Passerelle") {
        Component(factory, "GatewayFactory", "Quarkus CDI", "Modifié : modèle ou manifeste, jamais les deux")
        Component(reader, "ManifestReader", "Jackson YAML", "Étendu : manifeste de type embedding")
        Component(policy, "VectorPolicy", "Java, paquet domain", "Étendu : dimension déclarée")
        Component(useCase, "EmbedUseCase", "Java, paquet application", "Modifié : contrôle la dimension")
        Component(batch, "VectorBatch", "Java, paquet domain", "Étendu : dimension attendue")
        Component(adapter, "OllamaEmbeddings", "Java, paquet ollama", "Existant : appelle le modèle de la politique")
    }

    Rel(watchtower, reader, "Fournit un manifeste", "Fichier YAML")
    Rel(factory, reader, "Lit le manifeste nommé")
    Rel(factory, policy, "Construit")
    Rel(useCase, policy, "Applique")
    Rel(useCase, batch, "Contrôle le lot")
    Rel(useCase, adapter, "Demande identité et vecteurs")
    Rel(adapter, ollama, "POST /api/embed", "HTTP/JSON, boucle locale")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Le chemin d'une demande ne change pas : seul l'assemblage lit le manifeste, une fois, au démarrage.

### Comment un lot est-il contrôlé contre le profil ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : VEC-10, VEC-11, VEC-12

```mermaid
sequenceDiagram
    autonumber
    participant app as Application
    participant resource as VectorResource
    participant useCase as EmbedUseCase
    participant adapter as OllamaEmbeddings
    participant ollama as Ollama

    app->>resource: POST /v1/vectors, lot de textes
    resource->>useCase: Autorise, valide, admet
    alt Refus avant inférence
        useCase-->>resource: Refus typé
        resource-->>app: 400, 401, 403 ou 429, aucune inférence
    else Lot admis
        useCase->>adapter: Identité du moteur et du modèle
        alt Condensé ou version hors du profil
            resource-->>app: 503 UNAVAILABLE, aucune inférence
        else Dimension égale à la dimension déclarée
            adapter->>ollama: POST /api/embed, modèle du manifeste
            ollama-->>adapter: Vecteurs
            resource-->>app: 200, vectors et signature
        else Dimension différente
            adapter->>ollama: POST /api/embed, modèle du manifeste
            ollama-->>adapter: Vecteurs
            resource-->>app: 502 BAD_RESPONSE, aucun vecteur
        else Panne ou échéance
            ollama--xadapter: Échec
            resource-->>app: 502, 503 ou 504, sans répétition
        end
        useCase->>useCase: Rend la place d'admission
    end
```

Le contrôle de la dimension s'ajoute aux contrôles existants du lot (VEC-02) : même code, même absence de vecteur rendu.

### Quels types portent la dimension déclarée ?

**Type** : `classDiagram` (UML) · **Portée** : existant et cible · **Exigences** : VEC-10, VEC-11

```mermaid
classDiagram
    class VectorPolicy {
        <<record>>
        model
        referenceVersion
        equivalentVersions
        declaredDimension
        qualification
        +engine(identity) String
    }
    class VectorBatch {
        <<record>>
        vectors
        dimension
        +checked(vectors, count, declaredDimension) VectorBatch
    }
    class EmbedUseCase {
        +execute(client, texts, receivedAtNanos) Embedding
    }
    class EmbeddingPort {
        <<interface>>
        +identity(remaining) EngineIdentity
        +embed(texts, remaining) List
    }
    EmbedUseCase --> VectorPolicy : applique
    EmbedUseCase ..> VectorBatch : contrôle
    EmbedUseCase --> EmbeddingPort : demande
```

`EmbeddingPort` ne change pas : la dimension déclarée est une règle du domaine, pas une propriété de l'adaptateur.

### La politique vectorielle est-elle recevable ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : VEC-11, VEC-12

```mermaid
flowchart TD
    debut(["Démarrage"]) --> quoi{"La politique nomme..."}
    quoi -->|ni modèle ni manifeste| aucune(["Aucune politique : 503 à chaque lot, comme avant"])
    quoi -->|un modèle et un manifeste| arret(["Arrêt : les deux clés nommées"])
    quoi -->|un modèle| modele(["Politique sans dimension déclarée, comme avant"])
    quoi -->|un manifeste| type{"Type embedding, dimension déclarée ?"}
    type -->|Non| arret
    type -->|Oui| statut{"Statut admis, condensé déclaré ?"}
    statut -->|Non| arret
    statut -->|Oui| profil(["Politique tirée du profil"])
```

Les deux formes restent admises : un poste sans manifeste de Cerebro garde sa configuration.

## Decisions

- **D1 — Un manifeste facultatif, pas obligatoire.** Cerebro n'est pas publié ; exiger un manifeste rendrait les vecteurs indisponibles. Écarté : retirer `heimdall.vectors.model`.
- **D2 — Un seul espace servi.** ARCH-009 (accepté) vise un même modèle pour MINOS et JARVIS. Écarté : une politique par application, sans application qui la demande aujourd'hui ; ARIANE, qui emploie un autre modèle, n'a pas de jalon.
- **D3 — Dimension lue dans `vector_dimension`, à la racine du manifeste** (ARCH-013, accepté). [Existant vérifié] C'est le champ du cas `embedding-sans-generation` du jeu de contrat de Watchtower. À relire quand Cerebro est publié.
- **D4 — Versions du moteur dans la configuration du serveur.** L'équivalence de deux versions d'Ollama se qualifie sur le poste : ce n'est pas une propriété du profil publié.
- **D6 — Même identité qu'un profil de génération** (ARCH-013, accepté). `EmbedUseCase` lit déjà l'identité du moteur avant le lot : la comparaison n'ajoute aucun appel. `prompt_strategy` n'est pas lu : un modèle de vecteurs n'a pas d'instruction.
- **D5 — Signature inchangée.** Ajouter l'identifiant du profil à la signature changerait `format` et tous les identifiants déjà relevés.

## Sécurité et confidentialité

Sans objet nouveau : mêmes destinations, mêmes journaux. Un refus de démarrage nomme une clé, un type ou un champ, jamais une valeur du manifeste.

## Concurrence et admission

Sans objet : la file, le quota et l'ordre des demandes ne changent pas.

## Observabilité

Le profil et sa version s'ajoutent à la ligne de journal d'un lot quand la politique vient d'un manifeste.

## Vérification

| Exigence | Preuve |
| --- | --- |
| VEC-10 | `VectorBatchTest` à la dimension exacte et à une composante de plus, puis `VectorContractTest` |
| VEC-11 | `ManifestReaderTest` sur un manifeste `embedding` synthétique, test de démarrage, `VectorContractTest` qui lit le corps reçu |
| VEC-12 | Test de démarrage pour le statut et le condensé absent ; `VectorContractTest` pour le condensé et la version |
| Signature conservée | Essai sur Ollama réel : même `signature.id` par la clé du modèle et par le manifeste du même modèle |

## Migration Plan

Activation : remplacer `heimdall.vectors.model` par `heimdall.vectors.profile-manifest`. Retour : rétablir la clé du modèle. Retour au fournisseur direct : chaque application rétablit son fournisseur Ollama et son index d'origine, jamais réécrit (MIN-04, JAR-04).

## Risks / Trade-offs

- [Le manifeste désigne un autre modèle que celui déjà servi] → `signature.id` change et chaque application refuse d'écrire (MIN-01, JAR-05) ; l'essai de la tâche 4.1 compare les deux signatures avant toute bascule.
- [Cerebro non publié] → tant que Watchtower n'a pas de manifeste `embedding`, seul un manifeste synthétique prouve le changement.

## Open Questions

- [Question] Le manifeste d'un profil `embedding` doit-il déclarer la préparation attendue des textes ? La signature porte `raw-1` ; certains modèles attendent un préfixe de tâche, que l'application ajoute aujourd'hui.

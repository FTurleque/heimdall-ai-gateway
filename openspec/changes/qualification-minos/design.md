# Design

**Profil** : complet

## Context

Contrat actuel de MINOS : `docs/etude/integration.md`. Contrat vectoriel : `docs/api/heimdall.yaml`, exigences `openspec/specs/local-embeddings/spec.md`, conception `openspec/changes/archive/2026-12-23-contrat-vectoriel/`. [Existant vérifié] L'index de MINOS enregistre le fournisseur, le modèle, la dimension et une version de documents ; ni le condensé du modèle ni la version du moteur n'y figurent (`docs/etude/integration.md`).

[Existant vérifié] `EmbeddingProvider` de MINOS calcule un texte par appel, sans méthode par lot. `SemanticIndexService` garde les vecteurs en mémoire et écrit l'index en une fois à la fin de la passe. Un fournisseur d'un autre identifiant que celui de l'index le rend périmé.

## Goals / Non-Goals

**Goals:** une bascule réversible, prouvée sur copie.

**Non-Goals:** améliorer la pertinence de MINOS.

## Composants et contrats

| Bloc | Emplacement | Responsabilité |
| --- | --- | --- |
| Fournisseur HEIMDALL | MINOS | Jeton, destination approuvée, lots bornés et signature |
| Repli lexical | MINOS | Résultats sans signal sémantique quand la passerelle manque |
| Contrôle de signature | MINOS | Comparaison avant lecture ou écriture |
| Essais de compatibilité | HEIMDALL, banc | Corpus synthétique et rapport |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs l'intégration ajoute-t-elle ? | Vecteurs ; MINOS | MIN-01, MIN-03, MIN-04, MIN-05 | `docs/etude/integration.md` |
| Séquence | UML | Que fait MINOS de chaque réponse ? | Vecteurs ; MINOS | MIN-01, MIN-02, MIN-03, MIN-06, MIN-07 | `docs/architecture/diagrams/local-embeddings.md` |
| Classes | UML | Quels types MINOS ajoute-t-il ? | MINOS | MIN-01, MIN-02, MIN-03 | documentation de MINOS |
| États | UML | Dans quel ordre basculer ? | MINOS | MIN-01, MIN-02, MIN-04 | `docs/etude/integration.md` |
| Activité | flowchart, adaptation UML | La bascule est-elle permise ? | MINOS | MIN-01, MIN-02 | `docs/etude/integration.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun paquet de HEIMDALL ne change ; ceux de MINOS se décrivent dans son dépôt | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : MINOS figure déjà dans `docs/architecture/diagrams/local-embeddings.md` ; retirer sa mention « cible » à la livraison | — | — | — |
| Déploiement | C4 | Où s'exécute l'intégration ? | Déploiement ; MINOS | MIN-03 | `docs/architecture/arc42/07-vue-deploiement.md` |
| Contexte | C4 | Non applicable : MINOS figure déjà dans la vue d'arc42 §3, avec la même relation | — | — | — |
| Stockage | entité-relation | Que garde l'index ? | MINOS | MIN-01, MIN-02 | documentation de MINOS |

### Quels blocs l'intégration ajoute-t-elle ?

**Type** : `C4Component` · **Portée** : cible dans MINOS, existant dans HEIMDALL · **Exigences** : MIN-01, MIN-03, MIN-04

```mermaid
C4Component
    title MINOS — blocs ajoutés

    Container_Boundary(minos, "MINOS") {
        Component(indexation, "Indexation et recherche", "Java", "Existant : découpe, écrit et cherche")
        Component(fournisseurActuel, "OllamaEmbeddingProvider", "Java", "Existant : appelle Ollama, inchangé")
        Component(fournisseur, "Fournisseur HEIMDALL", "Java", "Cible : destination approuvée, jeton et lot")
        Component(controle, "Contrôle de compatibilité", "Java", "Cible : compare lot et signature avant tout accès")
        ComponentDb(initial, "Index initial", "pgvector", "Existant : jamais réécrit")
        ComponentDb(parallele, "Index parallèle", "pgvector", "Cible : porte la signature de son espace")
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

Le fournisseur existant garde sa liste de destinations : HEIMDALL a le sien, et désactiver l'un ne touche pas l'autre.

### Que fait MINOS de chaque réponse ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible dans MINOS, existant dans HEIMDALL · **Exigences** : MIN-01, MIN-02, MIN-03, MIN-06, MIN-07

```mermaid
sequenceDiagram
    autonumber
    participant fournisseur as Fournisseur HEIMDALL
    participant controle as Contrôle de compatibilité
    participant index as Index parallèle
    participant heimdall as HEIMDALL
    participant ollama as Ollama

    fournisseur->>fournisseur: Destination approuvée ?
    alt Hôte non approuvé
        fournisseur->>fournisseur: Refuse de démarrer, rien envoyé
    else Hôte approuvé
        fournisseur->>heimdall: POST /v1/vectors, lot d'extraits
        heimdall->>ollama: POST /api/embed
        alt Refus ou panne
            heimdall-->>fournisseur: 4xx, 502, 503 ou 504 et code stable
            fournisseur->>fournisseur: Diagnostic qui nomme le code, index précédent conservé
        else Vecteurs et signature
            heimdall-->>fournisseur: 200, vectors et signature
            fournisseur->>controle: Remet le lot
            controle->>index: Lit la signature de l'index
            alt Signature égale
                controle->>index: Écrit ou cherche
            else Signature absente ou différente
                controle-->>fournisseur: Refus, signatures nommées
            end
        end
    end
```

HEIMDALL signe, MINOS compare : la passerelle ne connaît pas l'index et ne peut pas bloquer seule une écriture. Pour une requête, le même refus mène au repli lexical (MIN-06).

### Quels types MINOS ajoute-t-il ?

**Type** : `classDiagram` (UML) · **Portée** : cible dans MINOS, noms ajoutés proposés ; l'interface réelle se lit dans son dépôt (tâche 1.2) · **Exigences** : MIN-01, MIN-02, MIN-03

```mermaid
classDiagram
    class EmbeddingProvider {
        <<interface>>
    }
    class OllamaEmbeddingProvider {
        <<adapter>>
    }
    class HeimdallEmbeddingProvider {
        <<adapter>>
    }
    class ApprovedDestination
    class SpaceSignature {
        <<record>>
        id
    }
    class SpaceGuard {
        +requireSame(expected, received) void
    }
    EmbeddingProvider <|.. OllamaEmbeddingProvider : implémente
    EmbeddingProvider <|.. HeimdallEmbeddingProvider : implémente
    HeimdallEmbeddingProvider --> ApprovedDestination : vérifie
    HeimdallEmbeddingProvider ..> SpaceSignature : reçoit
    SpaceGuard ..> SpaceSignature : compare
```

L'interface a deux adaptateurs réels : elle est justifiée au sens d'ARCH-007 (accepté).

### Dans quel ordre basculer ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : MIN-01, MIN-02, MIN-04

```mermaid
stateDiagram-v2
    state "Index initial, fournisseur initial" as Initial
    state "Copie en qualification" as Copie
    state "Index parallèle en réindexation" as Parallele
    state "Copie ou index parallèle qualifié" as Qualifiee
    state "Couple HEIMDALL actif" as Active
    [*] --> Initial
    Initial --> Copie: copier l'index, relever la signature
    Copie --> Parallele: signature inconnue ou différente
    Parallele --> Qualifiee: index réindexé et signé, résultats comparés
    Parallele --> Initial: écart inexpliqué
    Copie --> Initial: écart inexpliqué
    Copie --> Qualifiee: signature égale et résultats comparés
    Qualifiee --> Active: bascule du couple lecteur et index
    Active --> Initial: retour par configuration
```

Le couple lecteur et index bascule ensemble : jamais l'un sans l'autre. Un index existant n'enregistre pas de quoi reconstituer sa signature (`docs/etude/integration.md`) : le passage par l'index parallèle réindexé est donc le cas attendu pour MINOS.

### La bascule est-elle permise ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : MIN-01, MIN-02

```mermaid
flowchart TD
    debut(["Activer le fournisseur"]) --> connue{"Signature de l'index connue ?"}
    connue -->|Non| parallele["Index initial inchangé,<br/>réindexer un index parallèle signé"]
    connue -->|Oui| egale{"Égale à la signature reçue ?"}
    egale -->|Non| parallele
    egale -->|Oui| compare["Comparer les dix premiers résultats"]
    parallele --> compare
    compare --> explique{"Chaque écart expliqué ?"}
    explique -->|Non| bloque(["Bascule refusée"])
    explique -->|Oui| bascule(["Bascule du couple"])
```

Une signature inconnue ne se devine pas : ni la dimension ni le nom du modèle ne suffisent.

### Où s'exécute l'intégration ?

**Type** : `C4Deployment` · **Portée** : cible, passerelle native et MINOS natif ; la variante en conteneur est décrite sous le diagramme · **Exigences** : MIN-03

```mermaid
C4Deployment
    title MINOS et HEIMDALL sur le poste

    Deployment_Node(poste, "PC Windows", "Boucle locale 127.0.0.1") {
        Deployment_Node(processusMinos, "Processus MINOS", "Java, jeton lu dans l'environnement") {
            Container_Ext(minos, "MINOS", "Application cliente", "Recherche sémantique dans le code")
        }
        Deployment_Node(jvm, "Processus HEIMDALL", "JVM 21, politique vectorielle configurée") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
        Deployment_Node(moteur, "Processus Ollama", "GPU NVIDIA") {
            Container_Ext(ollama, "Ollama", "Serveur natif", "Exécute les modèles locaux")
        }
        ContainerDb_Ext(index, "Index de MINOS", "pgvector", "Vecteurs et signature")
    }

    Rel(minos, passerelle, "Demande des vecteurs", "HTTP 8085, jeton porteur")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434")
    Rel(minos, index, "Lit et écrit", "SQL")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="2")
```

MINOS en conteneur : `minos-mcp` joint la passerelle par `host.docker.internal` et par un réseau de sortie que son dépôt ajoute ; l'hôte approuvé du fournisseur HEIMDALL est alors ce nom, et lui seul.

HEIMDALL n'atteint jamais l'index. Le déploiement doit porter `heimdall.vectors.model`, `heimdall.vectors.reference-version` et un client doté du droit `vectors` : sans eux, chaque lot reçoit 503.

### Que garde l'index ?

**Type** : `erDiagram` · **Portée** : cible, schéma réel à lire dans MINOS (tâche 1.2) · **Exigences** : MIN-01, MIN-02

```mermaid
erDiagram
    INDEX_VECTORIEL ||--o{ FRAGMENT : contient
    INDEX_VECTORIEL {
        string signature_id "absente des index anciens"
        string modele
        int dimension
        string distance
        string version_decoupage
    }
    FRAGMENT {
        string reference
        vector vecteur
    }
```

La signature appartient à l'index entier : un fragment d'un autre espace n'y a pas de place.

## Decisions

- **D1 — Fournisseur dédié**, à côté de l'existant. Écarté : ajouter HEIMDALL aux destinations du fournisseur Ollama, qui affaiblirait son contrôle.
- **D2 — Copie de l'index, pas réécriture** (DATA-001, proposé).
- **D4 — Un identifiant de fournisseur propre à HEIMDALL.** L'index de MINOS le tient pour un autre espace et se recalcule en entier : c'est l'index parallèle de D2, pas un effet de bord. Écarté : reprendre l'identifiant du fournisseur Ollama, qui mêlerait deux moteurs sous un même nom.
- **D5 — Des lots de 32 textes et 262 144 octets au plus** (MIN-05), bornes de VEC-01. L'interface de MINOS gagne un appel par lot ; son appel à un texte sert la requête.
- **D6 — Repli lexical quand la passerelle manque** (MIN-06). MINOS déclare déjà une limite quand l'index n'est pas prêt ; la même limite sert ici.
- **D3 — Comparer les dix premiers résultats** sur des requêtes de référence et expliquer chaque écart, comme le prévoit `docs/etude/integration.md`.

## Sécurité et confidentialité

Les extraits de code ne vont que vers une destination approuvée. Le jeton vient de l'environnement. Les rapports ne citent aucun extrait de code privé : les requêtes de référence portent sur un dépôt synthétique.

## Concurrence et admission

L'indexation complète est un travail long : elle passe par la file de MINOS et ne doit pas retarder les résumés d'ARGOS (ISO-02). Un lot compte au plus 32 textes et 262 144 octets ; sur processeur seul, un lot maximal dépasse l'échéance de 30 s.

[Existant vérifié] Une indexation de l'ordre de 25 000 documents donne près de 800 lots de 32 : elle dépasse le quota de 600 demandes par heure. L'exploitant relève `heimdall.clients.minos.hourly-quota` le temps de la passe, ou MINOS reçoit `QUOTA_EXHAUSTED` et s'arrête sans perte (MIN-07). La valeur durable se décide avec la charge relevée en 3.2.

## Observabilité

Nombre de vecteurs, signature, durée et issue, côté MINOS.

## Vérification

| Exigence | Preuve |
| --- | --- |
| MIN-01, MIN-02, MIN-03, MIN-05, MIN-07 | Tests dans le dépôt MINOS |
| MIN-06 | Essai T05, passerelle arrêtée, index prêt |
| MIN-04 | Essai T10, requêtes rejouées avant et après |

## Migration Plan

Copier l'index, qualifier, geler brièvement les écritures ou rattraper leur journal, puis basculer. Retour au fournisseur direct : rétablir la configuration et l'index initiaux, puis rejouer les écritures intervenues entre-temps.

## Risks / Trade-offs

- [Stockage doublé] → temporaire, jusqu'à la fin de la qualification.
- [Écritures pendant la bascule] → gel court ou journal rejoué.

## Open Questions

- [Question] Quel index réel qualifier ? Aucun projet inscrit connu n'en désigne un (`docs/etude/integration.md`).
- [Question] MINOS tourne-t-il en processus ou en conteneur lors de l'essai ? L'adresse approuvée en dépend : la boucle locale en natif, `host.docker.internal` en conteneur.
- [Question] Une installation tout en conteneurs synchronise-t-elle son index ? Non déterminé dans le code lu : l'indexation est refusée dans `minos-admin`.

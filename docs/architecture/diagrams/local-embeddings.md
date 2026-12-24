# Vues — vecteurs locaux

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-24  
> **But** : Détailler, en UML, le calcul d'un lot de vecteurs et la signature de son espace.

Capacité : [`local-embeddings`](../../../openspec/specs/local-embeddings/spec.md) (VEC-01 à VEC-09). Partie : Vecteurs. Composition de la signature : [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, vecteurs](../arc42/05-vue-blocs.md#vecteurs) |
| Séquence avec refus | [Chapitre 6.6](../arc42/06-vue-execution.md#66-calculer-des-vecteurs-réalisé-sur-moteur-simulé) |
| Classes | [Classes d'un lot signé](#classes-dun-lot-signé) |
| Activité | [Activité : jugement d'un lot](#activité--jugement-dun-lot), [Activité : comparaison de deux espaces](#activité--comparaison-de-deux-espaces) |
| Cas d'utilisation | [Cas d'utilisation](#cas-dutilisation) |
| États | Admission : [place d'admission](local-summary.md#états--place-dadmission) ; un lot n'a pas d'état propre, il réussit ou échoue en entier |
| Paquets | [Chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) |
| Contexte, déploiement | [Chapitre 3](../arc42/03-contexte-perimetre.md), [chapitre 7](../arc42/07-vue-deploiement.md) |
| Stockage | Non applicable : l'index appartient à l'application |

## Cas d'utilisation

**Question** : Qui utilise les vecteurs ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : existant dans HEIMDALL ; MINOS et JARVIS sont des clients visés (H-13, H-14), non adaptés · **Exigences** : VEC-01, VEC-03, VEC-05, VEC-07

```mermaid
flowchart LR
    minos["MINOS (cible)"]
    jarvis["JARVIS (cible)"]
    exploitant["Exploitant"]
    subgraph heimdall["HEIMDALL"]
        lot(["Calculer un lot de vecteurs"])
        droit(["Vérifier le droit « vectors »"])
        signer(["Signer l'espace vectoriel"])
        approuver(["Approuver un modèle et ses versions équivalentes"])
    end
    minos --- lot
    jarvis --- lot
    exploitant --- approuver
    lot -.->|inclut| droit
    lot -.->|inclut| signer
```

L'application ne choisit ni le modèle ni le moteur : seul l'exploitant les approuve. Elle compare la signature à celle de son index.

## Activité : jugement d'un lot

**Question** : Comment un lot est-il jugé ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, après la [réception](request-intake.md) et une fois la place obtenue · **Exigences** : VEC-01, VEC-02, VEC-03, VEC-04, VEC-06, VEC-08

```mermaid
flowchart TD
    debut(["Lot admis"]) --> avant["Lit condensé et version du moteur"]
    avant --> calcul{"Calcul du lot"}
    calcul -->|"Panne"| panne["503, 502 ou 504<br/>aucune répétition"]
    calcul -->|"Trop long"| cherche{"Soumet les textes un à un"}
    cherche -->|"Un texte refusé"| position["422 CONTEXT_LIMIT<br/>et sa position"]
    cherche -->|"Échéance"| delai["504 TIMEOUT<br/>sans position"]
    cherche -->|"Aucun refusé"| incomplet["502 BAD_RESPONSE"]
    calcul -->|"Vecteurs"| apres{"Même condensé et même<br/>version après calcul ?"}
    apres -->|Non| remplace["503 UNAVAILABLE"]
    apres -->|Oui| controle{"Nombre, dimension, finitude<br/>et norme corrects ?"}
    controle -->|Non| incomplet
    controle -->|Oui| fin(["200 : vecteurs et signature"])
```

L'identité du moteur se lit avant et après le calcul : un modèle remplacé sous le même nom ne peut pas signer les vecteurs d'un autre. La recherche de position ne sert qu'à nommer le texte, ses vecteurs sont jetés.

## Classes d'un lot signé

**Question** : Quelles valeurs composent un lot signé ?

**Type** : `classDiagram` (UML) · **Portée** : existant, paquets `domain` et `application` · **Exigences** : VEC-02, VEC-03

```mermaid
classDiagram
    class EmbedUseCase {
        +authorize(token) Client
        +execute(texts, receivedAtNanos) Embedding
    }
    class Embedding {
        <<record>>
        signature
        vectors
    }
    class VectorSignature {
        <<record>>
        id
        format
        model
        dimension
        normalization
        preparation
        engine
        +of(model, dimension, engine)$ VectorSignature
    }
    class VectorBatch {
        <<record>>
        vectors
        dimension
        +checked(vectors, expectedCount)$ VectorBatch
    }
    class EngineIdentity {
        <<record>>
        product
        version
        modelDigest
    }
    class VectorPolicy {
        <<record>>
        model
        referenceVersion
        equivalentVersions
        +engine(identity) String
    }
    EmbedUseCase --> Embedding : renvoie
    Embedding --> VectorSignature : porte
    EmbedUseCase --> VectorBatch : contrôle
    VectorPolicy ..> EngineIdentity : nomme le moteur
    VectorSignature ..> EngineIdentity : reprend le condensé
    VectorSignature ..> VectorBatch : reprend la dimension
```

`id` est le condensé des six autres champs, dans l'ordre fixé par le contrat.

## Activité : comparaison de deux espaces

**Question** : Deux espaces se comparent-ils ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant pour la signature ; comparaison dans l'application, cible (H-13, H-14) · **Exigences** : VEC-03, VEC-05

```mermaid
flowchart TD
    version(["Version annoncée par le moteur"]) --> connue{"Référence ou version<br/>déclarée équivalente ?"}
    connue -->|Oui| reference["Signature au nom de la référence"]
    connue -->|Non| propre["Signature au nom de cette version"]
    reference --> compare{"Même signature.id<br/>que l'index ?"}
    propre --> compare
    compare -->|Oui| permis(["Lecture et écriture permises"])
    compare -->|Non| bloque(["Index inchangé, application en échec"])
```

Une version non qualifiée change la signature : l'incompatibilité est supposée, jamais ignorée.

## Preuves

[`VectorContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorContractTest.java), [`EmbedUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbedUseCaseTest.java), [`VectorBatchTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorBatchTest.java), [`VectorSignatureTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorSignatureTest.java), sur moteur simulé ; [essai sur Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md). Comparaison par une application : non exécutée.

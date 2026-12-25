# Design

**Profil** : complet

## Context

[Existant vérifié] `scripts/foundation/verify.mjs` lit déjà des versions à leur source : celle de Maven, depuis H-31, et les variables documentées (`verify --only=configuration`). `verify --only=openapi` valide 112 exemples contre le contrat, ceux de `docs/api/exemples.json` et ceux du contrat lui-même.

[Existant vérifié] `.github/workflows/controles.yml` construit le service et l'image à chaque pull request ; le job « Prototype » attend que l'image soit saine. Sept contrôles sont obligatoires sur `main`. Aucun workflow ne réagit à une étiquette.

[Existant vérifié] Le banc possède un moteur simulé d'Ollama (`benchmarks/src/`), que la recette lance par le profil `simulateur` du Compose. Il simule le moteur, pas la passerelle.

[Existant vérifié] ARCH-007 (accepté) décrit « un module Maven et cinq paquets ».

Exigences : `openspec/changes/publication-versionnee/specs/gateway-release/spec.md`.

## Goals / Non-Goals

**Goals:**

- une version unique, lisible dans le contrat et dans le binaire ;
- un client qui épargne à chaque application de redécouvrir les règles du contrat.

**Non-Goals:**

- publier un binaire ou une étiquette : `publication-artefacts` (H-42) ;
- promettre une compatibilité entre versions : le contrat est encore en `0.x`.

## Composants et contrats

| Bloc | Emplacement | Responsabilité | Change |
| --- | --- | --- | --- |
| Contrôle `versions` | `scripts/foundation/verify.mjs` | Compare la version du contrat à celle du `pom.xml` | Nouveau |
| Client de référence | second module Maven, à côté du service | `HeimdallClient`, refus typés, garde de signature | Nouveau |
| Serveur d'essai du client | tests du client | Rend les exemples du contrat | Nouveau |

Le client lit le contrat ; il ne le redéfinit pas. Ses types suivent les schémas de réponse et de refus des trois opérations du contrat.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Qui produit et qui consomme une version ? | Contrôles et CI ; Client de référence | REL-01, REL-03, REL-04 | `docs/developer/versions.md` |
| Séquence | UML | Non applicable : le service ne change pas ; chaque appel du client est une demande unique, déjà décrite par les vues d'exécution de `docs/architecture/arc42/06-vue-execution.md` | — | — | — |
| Classes | UML | Quels types le client offre-t-il ? | Client de référence | REL-03, REL-04 | `docs/developer/versions.md` |
| États | UML | Non applicable : une version publiée n'a pas d'état ; elle existe ou non | — | — | — |
| Activité | flowchart, adaptation UML | Non applicable : le contrôle compare deux valeurs, sans autre décision | — | — | — |
| Paquets | flowchart, adaptation UML | Quelle dépendance le second module crée-t-il ? | Client de référence | REL-03, REL-04 | `docs/developer/versions.md` |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : aucun acteur ni aucune opération de la passerelle ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni conteneur ne change | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucun stockage | — | — | — |

### Qui produit et qui consomme une version ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : REL-01, REL-03, REL-04

```mermaid
C4Component
    title Publication versionnée — blocs touchés

    System_Ext(app, "Application cliente", "MINOS, JARVIS ou une application à venir")

    Container_Boundary(depot, "Dépôt heimdall-ai-gateway") {
        Component(contrat, "Contrat", "docs/api/heimdall.yaml", "Existant : porte la version")
        Component(service, "Service", "Module Maven existant", "Modifié : prend la version du contrat")
        Component(client, "Client de référence", "Second module Maven", "Cible : applique les règles du contrat")
        Component(verify, "Contrôle versions", "scripts/foundation/verify.mjs", "Cible : compare contrat et pom.xml")
    }

    Rel(verify, contrat, "Lit la version")
    Rel(verify, service, "Lit la version")
    Rel(client, contrat, "Lit les exemples dans ses tests")
    Rel(app, client, "Reprend")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Le contrat est la source de la version : le service s'y conforme, et non l'inverse.

### Quels types le client offre-t-il ?

**Type** : `classDiagram` (UML) · **Portée** : cible · **Exigences** : REL-03, REL-04

```mermaid
classDiagram
    class HeimdallClient {
        +summarize(text) Summary
        +summarize(text, responseSchema) StructuredSummary
        +generate(usage, instruction, text) Generation
        +embed(texts, expected) Vectors
    }
    class ExpectedSpace {
        <<sealed>>
        +known(signatureId) ExpectedSpace
        +firstReading() ExpectedSpace
    }
    class Vectors {
        <<record>>
        signatureId
        vectors
    }
    class HeimdallRefusal {
        <<exception>>
        code
        textIndex
    }
    class UnknownOutcome {
        <<exception>>
    }
    class SpaceMismatch {
        <<exception>>
        expected
        received
    }
    HeimdallClient ..> ExpectedSpace : exige
    HeimdallClient ..> Vectors : rend
    HeimdallClient ..> HeimdallRefusal : lève pour un refus
    HeimdallClient ..> UnknownOutcome : lève sans répéter
    HeimdallClient ..> SpaceMismatch : lève sans vecteurs
```

`ExpectedSpace` oblige l'appelant à dire ce qu'il attend : il n'existe pas d'appel vectoriel qui ignore la signature par omission.

### Quelle dépendance le second module crée-t-il ?

**Type** : `flowchart`, adaptation du diagramme de paquets UML · **Portée** : existant en trait plein, cible en pointillé · **Exigences** : REL-03, REL-04

```mermaid
flowchart TD
    subgraph service["Module du service, io.heimdall.gateway"]
        rest["rest"]
        application["application"]
        domain["domain"]
    end
    subgraph clientModule["Module du client, cible"]
        client["io.heimdall.client"]
    end
    contrat["docs/api/heimdall.yaml et exemples.json"]
    rest --> application
    application --> domain
    client -.->|lit dans ses tests| contrat
    rest -->|contrôlé par ses tests de contrat| contrat
```

Le client ne dépend d'aucun paquet du service, et le service ne dépend pas du client : ils ne se rejoignent que par le contrat.

## Decisions

- **D1 — La version du contrat est la version du service.** Écarté : deux numérotations, qui obligent à tenir une table de correspondance. Décision structurante, portée par ARCH-012 (accepté).
- **D2 — Client dans un second module du même dépôt, sous `prototypes/java-client/`, en Java 21.** MINOS et JARVIS compilent en Java 21 (`maven.compiler.release`). Il évolue avec le contrat et se teste contre ses exemples. Écarté : un dépôt distinct, qui laisserait le client dériver ; un client généré, qui ne porterait ni la règle de non-répétition ni la garde de signature. ARCH-012 (accepté) le place hors du découpage d'ARCH-007 (accepté).
- **D3 — Aucune répétition dans le client.** `docs/etude/integration.md` l'interdit à chaque adaptateur ; le client en fait une propriété testée.
- **D4 — Code laissé sous `prototypes/`.** Le déplacer toucherait plus d'une quarantaine de fichiers par leurs liens ; ce serait un changement à part.

## Sécurité et confidentialité

Le client ne journalise ni texte, ni vecteur, ni jeton ; son erreur de signature ne nomme que deux identifiants. Le serveur d'essai ne sert que les exemples synthétiques du contrat.

## Concurrence et admission

Sans objet : aucun comportement du service ne change. Le client n'ajoute ni file ni reprise ; il laisse l'admission à la passerelle.

## Observabilité

Le contrôle des fondations écrit la version lue, ou les deux versions qui diffèrent. Le client ne journalise rien.

## Vérification

| Exigence | Preuve |
| --- | --- |
| REL-01 | Test négatif des fondations, de même nature que `scripts/foundation/tests/negative.test.mjs` : versions égales, différentes, illisible |
| REL-03, REL-04 | Tests du client contre le serveur d'essai, exemples lus depuis `docs/api/exemples.json` |

## Migration Plan

Activation : aligner la version du `pom.xml` sur le contrat. Retour : retirer le contrôle et le module du client ; le service se construit sans eux. Retour au fournisseur direct : sans objet, aucune route ne change. Une application qui a repris le client revient à son adaptateur par configuration, comme pour tout fournisseur.

## Risks / Trade-offs

- [Un second module alourdit le build] → le client n'a pas de dépendance d'exécution hors du JDK et de Jackson ; sa construction s'ajoute au job « Prototype ».
- [Le client dérive du contrat] → ses tests lisent les exemples du contrat ; un exemple ajouté sans support échoue.

## Open Questions

Aucune.

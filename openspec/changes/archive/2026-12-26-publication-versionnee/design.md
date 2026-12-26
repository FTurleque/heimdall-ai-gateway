# Design

**Profil** : complet

## Context

[Existant vérifié] `scripts/foundation/verify.mjs` lit déjà des versions à leur source : celle de Maven, depuis H-31, et les variables documentées (`verify --only=configuration`). `verify --only=openapi` valide des exemples contre le contrat : ceux de `docs/api/exemples.json` et ceux du contrat lui-même.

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
| Contrôle `versions` | `scripts/foundation/verify.mjs` | Compare la version du contrat à celle des deux `pom.xml` | Nouveau |
| Client de référence | second module Maven, à côté du service | `HeimdallClient`, échecs typés, lecture d'un flux, garde de signature | Nouveau |
| Serveur d'essai du client | tests du client | Rend les exemples du contrat ; coupe, retarde ou tronque une réponse | Nouveau |
| Essai d'un adaptateur | `benchmarks/` | Lance la passerelle devant le moteur simulé, sans GPU ni Docker | Nouveau |

Le client lit le contrat ; il ne le redéfinit pas. Ses types suivent les schémas de réponse et de refus de chaque opération du contrat qui rend un corps : résumé, vecteurs, génération entière ou au fil de l'eau, compteurs d'usage et état des opérations. `GET /health/live` reste hors du client : il ne rend ni corps ni refus, le contrat n'en porte aucun exemple, et il sert à l'hôte du service, pas à une application.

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
        Component(verify, "Contrôle versions", "scripts/foundation/verify.mjs", "Cible : compare le contrat et les deux pom.xml")
    }

    Rel(verify, contrat, "Lit la version")
    Rel(verify, service, "Lit la version")
    Rel(verify, client, "Lit la version")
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
        +summarize(text) TextAnswer
        +summarize(text, responseSchema) StructuredAnswer
        +generate(request) TextAnswer
        +generate(request, responseSchema) StructuredAnswer
        +stream(request, onFragment) TextAnswer
        +embed(texts, expected) Vectors
        +readiness() OperationStates
        +metrics() Metrics
    }
    class ExpectedSpace {
        +known(signatureId) ExpectedSpace
        +firstReading() ExpectedSpace
    }
    class Vectors {
        +signature() VectorSignature
        +get(index) double[]
    }
    class HeimdallException {
        <<sealed>>
    }
    class HeimdallRefusal {
        +code() ErrorCode
        +requestId() UUID
        +textIndex() int
        +retryAfter() Duration
    }
    class GatewayUnreachable
    class UnknownOutcome
    class UnexpectedAnswer {
        +status() int
    }
    class SpaceMismatch {
        +expected() String
        +received() String
    }
    HeimdallClient ..> ExpectedSpace : exige
    HeimdallClient ..> Vectors : rend
    HeimdallClient ..> HeimdallException : lève sans répéter
    HeimdallException <|-- HeimdallRefusal : refus ou panne du contrat
    HeimdallException <|-- GatewayUnreachable : rien n'est parti
    HeimdallException <|-- UnknownOutcome : demande peut-être servie
    HeimdallException <|-- UnexpectedAnswer : réponse hors contrat
    HeimdallException <|-- SpaceMismatch : autre espace, sans vecteurs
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
- **D4 — La version du client est contrôlée comme celle du service** (REL-01-S4). Une application cite un seul numéro. Écarté : une version propre au client, qui rouvrirait la table de correspondance que D1 écarte.
- **D5 — Une connexion neuve par appel, et un corps qui ne part qu'une fois.** Le `HttpClient` du JDK 21 renvoie seul une demande `GET` dont la connexion se ferme avant le premier octet de réponse, même neuve, et toute demande sous `jdk.httpclient.enableAllMethodRetry` ; aucun réglage du client ne l'interdit. Le corps refuse donc d'être lu une seconde fois (`SingleSend`), avant qu'un octet parte. Une connexion gardée ferait, elle, échouer un appel sur une fermeture normale du serveur. Coût : une connexion TCP par appel, négligeable devant une inférence en boucle locale.
- **D6 — Le délai se déclare comme l'échéance de la passerelle, et le client ajoute sa marge.** L'appelant ne peut pas régler par mégarde un délai plus court que l'usage. Écarté : un délai brut, qui laisse ce calcul à chaque application.
- **D7 — Le flux est pris en charge.** Fin par événement, `TIMEOUT` après des fragments et rupture sans événement final font partie des règles qu'une application ne devrait pas réécrire. Le texte complet n'est rendu qu'après `done`.
- **D8 — Un hôte hors boucle locale se nomme** (`allowHost`), par analogie avec SEC-001, qui vise la passerelle et son moteur et non ses clients : le jeton et le texte partent sinon en clair vers une adresse mal réglée. Aucune redirection n'est suivie.
- **D9 — Code laissé sous `prototypes/`.** Le déplacer toucherait plus d'une quarantaine de fichiers par leurs liens ; ce serait un changement à part.

## Sécurité et confidentialité

Le client ne journalise ni texte, ni vecteur, ni jeton ; son erreur de signature ne nomme que deux identifiants. Ses messages sont constants, aucune cause n'est attachée (celle d'un analyseur JSON cite le texte), et `toString` d'un résultat omet son contenu. Une réponse est bornée en octets. Le serveur d'essai ne sert que les exemples synthétiques du contrat.

## Concurrence et admission

Sans objet : aucun comportement du service ne change. Le client n'ajoute ni file ni reprise ; il laisse l'admission à la passerelle. Un appelant interrompu ferme sa connexion, ce qui rend la place.

## Observabilité

Le contrôle des fondations écrit la version lue, ou les deux versions qui diffèrent. Le client ne journalise rien.

## Vérification

| Exigence | Preuve |
| --- | --- |
| REL-01 | `scripts/foundation/tests/negative.test.mjs` : versions égales, différentes, illisible, client différent |
| REL-03, REL-04 | Tests du client contre le serveur d'essai, exemples lus depuis `docs/api/exemples.json` et le contrat ; mutation du module |

## Migration Plan

Activation : aligner la version des `pom.xml` sur le contrat. Retour : retirer le contrôle et le module du client ; le service se construit sans eux. Retour au fournisseur direct : sans objet, aucune route ne change. Une application qui a repris le client revient à son adaptateur par configuration, comme pour tout fournisseur.

## Risks / Trade-offs

- [Un second module alourdit le build] → le client n'a pas de dépendance d'exécution hors du JDK et de Jackson ; sa construction s'ajoute au job « Prototype », sa mutation au job « Mutation ».
- [Le client dérive du contrat] → ses tests lisent les exemples du contrat ; un exemple ajouté sans support échoue.

## Open Questions

Aucune.

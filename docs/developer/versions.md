# Version et client de référence

Une application cite un seul numéro : la version du [contrat](../api/heimdall.yaml), que portent aussi le service et le client de référence ([ARCH-012](../architecture/adr/ARCH-012-version-et-client-de-reference.md)).

## Règle de version

| Fichier | Champ | Rôle |
| --- | --- | --- |
| [`docs/api/heimdall.yaml`](../api/heimdall.yaml) | `info.version` | Fait foi |
| [`prototypes/quarkus-gateway/pom.xml`](../../prototypes/quarkus-gateway/pom.xml) | `version` du projet | Égale au contrat |
| [`prototypes/java-client/pom.xml`](../../prototypes/java-client/pom.xml) | `version` du projet | Égale au contrat |

Changer les trois dans le même commit. `verify --only=versions` compare les trois valeurs et échoue si l'une diffère ou ne se lit pas. Une version se lit `x.y.z`, écrite en toutes lettres : une variable Maven, ou la version d'un parent, d'un plugin ou d'une dépendance, ne compte pas. Le banc lit la version de la passerelle dans le contrat ; les relevés publiés gardent celle de leur date.

La version ne promet aucune compatibilité tant que le contrat est en `0.x`. Aucune étiquette, aucun jar ni aucune image n'est publié : `publication-artefacts` (H-42) en décidera.

**Type** : `C4Component` · **Portée** : ce qui produit et ce qui consomme une version

```mermaid
C4Component
    title Version unique — blocs du dépôt et application

    System_Ext(app, "Application cliente", "Appelle la passerelle avec son jeton")

    Container_Boundary(depot, "Dépôt heimdall-ai-gateway") {
        Component(contrat, "Contrat", "docs/api/heimdall.yaml", "Porte la version qui fait foi")
        Component(service, "Service", "Module Maven heimdall-gateway", "Réalise le contrat, à la même version")
        Component(client, "Client de référence", "Module Maven heimdall-client", "Applique les règles d'appel du contrat")
        Component(verify, "Contrôle versions", "scripts/foundation/verify.mjs", "Compare le contrat et les deux pom.xml")
    }

    Rel(verify, contrat, "Lit la version")
    Rel(verify, service, "Lit la version")
    Rel(verify, client, "Lit la version")
    Rel(client, contrat, "Lit les exemples dans ses tests")
    Rel(app, client, "Reprend")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

## Client de référence

[`prototypes/java-client/`](../../prototypes/java-client/pom.xml), Java 21, sans dépendance d'exécution hors du JDK et de Jackson. Un appel envoie une demande, une seule fois. Il rend un résultat complet ou lève une exception dont le type dit ce que la demande est devenue. [Le reprendre dans une application](../etude/integration.md#reprendre-le-client-java).

**Type** : `classDiagram` (UML) · **Portée** : types publics du client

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

| Type levé | Ce que l'application sait |
| --- | --- |
| `HeimdallRefusal` | La passerelle a répondu par un code du contrat. `retryAfter()` accompagne le seul `QUOTA_EXHAUSTED` |
| `GatewayUnreachable` | Aucune connexion n'a pu s'ouvrir : rien n'est parti |
| `UnknownOutcome` | La demande a pu être servie : connexion rompue, délai dépassé ou flux clos sans événement final |
| `UnexpectedAnswer` | Réponse hors du contrat connu : code, forme ou taille inattendus, redirection. Seul le statut HTTP est gardé |
| `SpaceMismatch` | Vecteurs d'un autre espace, non remis ; les deux identifiants sont donnés |

Règles de construction :

- **Une seule demande.** Le `HttpClient` du JDK 21 renvoie de lui-même un `GET` dont la connexion se ferme sans réponse, et toute demande sous `jdk.httpclient.enableAllMethodRetry`. `SingleSend` arrête ce second envoi avant qu'un octet parte. Les tests s'exécutent avec cette option activée.
- **Une connexion par appel**, fermée à la fin de l'appel : la passerelle libère la place d'un appelant interrompu ou parti.
- **Aucun contenu exposé.** Les messages sont constants, aucune cause n'est attachée, et `toString` d'un résultat omet le texte. Le client ne journalise rien.
- **Réponse bornée**, 4 Mio par défaut (`maxAnswerBytes`).
- `GET /health/live` n'est pas dans le client : la sonde sert à l'hôte du service et ne rend aucun corps.

**Type** : `flowchart`, adaptation du diagramme de paquets UML · **Portée** : dépendances des deux modules

```mermaid
flowchart TD
    subgraph service["Module du service, io.heimdall.gateway"]
        rest["rest"]
        application["application"]
        domain["domain"]
    end
    subgraph clientModule["Module du client"]
        client["io.heimdall.client"]
    end
    contrat["docs/api/heimdall.yaml et exemples.json"]
    rest --> application
    application --> domain
    client -->|lit dans ses tests| contrat
    rest -->|contrôlé par ses tests de contrat| contrat
```

Les deux modules ne se rejoignent que par le contrat. `ArchitectureTest` du client et `maven-enforcer-plugin` refusent toute autre dépendance.

## Vérifier le client

```powershell
mvn -f prototypes/java-client/pom.xml verify
mvn -f prototypes/java-client/pom.xml verify -Pmutation
```

`ContractExamplesTest` rejoue chaque exemple de réponse et de refus d'[`exemples.json`](../api/exemples.json) et du contrat. Il échoue quand un exemple n'est lu par aucune opération, ou quand une opération qui rend un corps n'en lit aucun. `LiveGatewayTest` ne s'exécute que sur demande, contre la vraie passerelle : [essayer une application sans GPU](../benchmarks/essai-application.md).

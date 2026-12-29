# Vues — réception d'une demande

> **Version** : 1.3.0  
> **LastUpdate** : 2026-12-29  
> **But** : Détailler, en UML, la réception commune à toute opération.

Capacité : [`request-intake`](../../../openspec/specs/request-intake/spec.md) (ENT-01, ENT-02). Partie : Réception HTTP. Code : `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/rest/`.

| Vue | Où |
| --- | --- |
| Composants (C4) | [Chapitre 5, réception d'une demande](../arc42/05-vue-blocs.md#réception-dune-demande) |
| Séquence avec refus | [Chapitre 6.7](../arc42/06-vue-execution.md#67-borner-la-lecture-dune-demande) et [6.2](../arc42/06-vue-execution.md#62-scénario-derreur--demande-refusée-avant-inférence) |
| Classes | [Classes de la réception](#classes-de-la-réception) |
| États | [États : lecture d'un corps](#états--lecture-dun-corps) |
| Activité | [Activité : ordre des refus](#activité--ordre-des-refus) |
| Cas d'utilisation | [Cas d'utilisation](#cas-dutilisation) |
| Paquets | [Chapitre 5.3](../arc42/05-vue-blocs.md#53-niveau-3--code) |
| Contexte, déploiement | [Chapitre 3](../arc42/03-contexte-perimetre.md), [chapitre 7](../arc42/07-vue-deploiement.md) |
| Stockage | Non applicable : rien n'est conservé |

## Cas d'utilisation

**Question** : Qui déclenche une réception ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : existant · **Exigences** : ENT-01, ENT-02

```mermaid
flowchart LR
    application["Application cliente"]
    exploitant["Exploitant"]
    subgraph heimdall["HEIMDALL"]
        resume(["Demander un résumé"])
        vecteurs(["Demander des vecteurs"])
        generation(["Demander une génération"])
        mesures(["Lire les compteurs"])
        recevoir(["Recevoir une demande"])
        borner(["Borner taille et durée de lecture"])
        delais(["Régler les délais au démarrage"])
    end
    application --- resume
    application --- vecteurs
    application --- generation
    exploitant --- mesures
    exploitant --- delais
    resume -.->|inclut| recevoir
    vecteurs -.->|inclut| recevoir
    generation -.->|inclut| recevoir
    mesures -.->|inclut| recevoir
    recevoir -.->|inclut| borner
```

Les opérations partagent la même réception : une opération ajoutée la reprend sans écrire ses propres refus.

## Activité : ordre des refus

**Question** : Dans quel ordre une demande est-elle refusée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant · **Exigences** : ENT-01, ENT-02

```mermaid
flowchart TD
    debut(["En-têtes reçus"]) --> annonce{"Longueur annoncée<br/>au plus 262 144 octets ?"}
    annonce -->|Non| tropGrand["413 TOO_LARGE<br/>jeton non lu"]
    annonce -->|Oui| complet{"Corps complet<br/>en 10 s ?"}
    complet -->|Non| ferme["Connexion fermée<br/>sans réponse"]
    complet -->|Oui| jeton{"Jeton reconnu ?"}
    jeton -->|Non| inconnu["401 UNAUTHENTICATED"]
    jeton -->|Oui| droit{"Droit accordé ?"}
    droit -->|Non| interdit["403 FORBIDDEN"]
    droit -->|Oui| borne{"Corps dans la borne<br/>de l'opération ?"}
    borne -->|Non| tropGrand2["413 TOO_LARGE"]
    borne -->|Oui| lisible{"Objet JSON conforme ?"}
    lisible -->|Non| invalide["400 INVALID_INPUT"]
    lisible -->|Oui| fin(["Opération exécutée"])
```

Le droit se vérifie avant la borne propre à l'opération : un client inconnu n'apprend rien d'elle. Aucun de ces refus ne prend de place d'admission. Un type de média inattendu reçoit 415 avant la lecture du jeton.

Deux refus du serveur HTTP précèdent ou coupent ce parcours : un `Host` non admis reçoit 400, et un corps sans longueur annoncée qui dépasse 262 144 octets reçoit 413 sans corps.

## États : lecture d'un corps

**Question** : Par quels états passe la lecture d'un corps ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant · **Exigences** : ENT-02

```mermaid
stateDiagram-v2
    state "Lecture bornée" as lecture
    state "Corps reçu" as recu
    state "Refusé 413, reste en lecture" as refuse
    state "Connexion fermée" as ferme
    [*] --> lecture: en-têtes terminés, délai armé
    lecture --> recu: dernier octet, délai désarmé
    lecture --> refuse: longueur annoncée trop grande
    lecture --> ferme: 10 s écoulées
    refuse --> ferme: plus de 4 Mio lus ou 10 s écoulées
    refuse --> [*]: fin du corps
    recu --> [*]: demande traitée
    ferme --> [*]: une ligne de journal, avec la seule raison
```

Le délai porte sur le corps entier : un client qui envoie un octet de temps en temps ne le repousse pas. Il ne court plus pendant l'inférence.

## Classes de la réception

**Question** : Quels types reçoivent une demande ?

**Type** : `classDiagram` (UML) · **Portée** : existant, paquet `rest` · **Exigences** : ENT-01, ENT-02

```mermaid
classDiagram
    class SummaryResource {
        <<resource>>
    }
    class VectorResource {
        <<resource>>
    }
    class GenerationResource {
        <<resource>>
    }
    class MetricsResource {
        <<resource>>
    }
    class RequestIntake {
        +receive(header, routing, authorization, operation) Response
        +ended(recognised, written, outcome, figures) void
    }
    class RequestMetrics
    class Cancellation
    class HttpSupport
    class FailureResponses
    class GatewayFailure {
        +code() Code
        +textIndex() OptionalInt
        +retryAfterSeconds() OptionalLong
        +recognised() Optional~Recognised~
    }
    class BodyDeadline {
        <<filter>>
    }
    class OversizedBody {
        <<filter>>
    }
    class RequestCut
    class Lifecycle
    SummaryResource --> RequestIntake : confie la réception
    VectorResource --> RequestIntake : confie la réception
    GenerationResource --> RequestIntake : confie la réception
    MetricsResource --> RequestIntake : confie la réception
    RequestIntake --> RequestMetrics : compte l'issue
    RequestIntake --> Cancellation : suit le départ du client
    RequestIntake --> HttpSupport : lit le jeton
    SummaryResource --> HttpSupport : lit le corps
    VectorResource --> HttpSupport : lit le corps
    GenerationResource --> HttpSupport : lit le corps et le schéma
    RequestIntake --> FailureResponses : traduit un refus
    FailureResponses --> GatewayFailure : lit le code
    RequestIntake --> GatewayFailure : lit le client refusé, pour le journal
    BodyDeadline --> RequestCut : ferme et journalise
    OversizedBody --> RequestCut : ferme et journalise
    Lifecycle ..> BodyDeadline : refuse des délais contradictoires
```

`ended` écrit la ligne de journal et le compteur d'une demande : les deux concordent ([mesures](service-observability.md)). Une ressource ne porte que la lecture et la réponse propres à son opération. `Lifecycle` compare des réglages : la flèche pointillée désigne le délai qu'il contrôle, pas un appel.

## Preuves

[`BodyLimitTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/BodyLimitTest.java), [`SlowClientTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SlowClientTest.java), [`RequestLogTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestLogTest.java), [rapport H-25](../../benchmarks/h25/rapport.md).

# Design

**Profil** : complet

## Context

[Existant vérifié] `Admitter` reçoit `maxTotal` à sa construction et calcule l'échéance d'une demande à partir de l'instant de réception. `Lifecycle` exige que cette durée reste sous le délai d'inactivité du serveur HTTP (`quarkus.http.idle-timeout`, 5 min), qui court pendant une inférence muette ; le délai de lecture ne porte que sur le corps de la demande. `OllamaAdapter` compare la sortie à une constante, pour une réponse complète (`read`) et pour un flux (`relay`), et borne la réponse du moteur à 1 Mio.

[Existant vérifié] `GenerationRoute` porte le modèle, la stratégie, le contexte et la sortie réservée d'un usage ; `GatewayFactory.route` la construit depuis `GatewayConfig.Usage`. `GenerationResource` refuse déjà tout champ inconnu du corps.

Exigences : `openspec/changes/bornes-par-usage/specs/usage-bounds/spec.md`. Décisions en vigueur : ARCH-002, ARCH-008 et ARCH-009 (acceptés).

## Goals / Non-Goals

**Goals:**

- servir un usage long sans relever les bornes des usages courts ;
- garder un plafond unique, que l'exploitant règle en connaissance de l'attente qu'il impose aux autres.

**Non-Goals:**

- prédire la durée d'une génération ;
- changer les bornes du résumé, publiées par son contrat.

## Composants et contrats

| Bloc | Paquet | Responsabilité | Change |
| --- | --- | --- | --- |
| `GenerationRoute` | `domain` | Porte l'échéance et la longueur de sortie de l'usage | Étendu |
| `GenerateUseCase` | `application` | Passe l'échéance de la route à l'admission | Modifié |
| `Admitter` | `application` | Accepte une échéance par demande, bornée par le plafond | Modifié |
| `Deadline`, `Admission` | `application` | Portent l'échéance d'une demande admise et le temps qui lui reste | Nouveau, étendu |
| `OllamaAdapter` | `ollama` | Compare la sortie à la longueur de la route ; borne les octets du moteur selon cette longueur | Modifié |
| `GatewayConfig`, `GatewayFactory`, `Lifecycle` | `rest` | Deux clés par usage, deux plafonds, refus au démarrage | Modifié |

Clés : `heimdall.clients.<alias>.generation.<usage>.max-total` et `.max-output-length` ; plafonds `heimdall.generation.max-total-ceiling` et `heimdall.generation.max-output-length-ceiling`. Dans le contrat HTTP, `GenerationResult.text` ne porte pas de longueur maximale : une valeur fixe de 4 000 serait fausse pour un usage réglé plus haut. Sa description dit qui règle cette longueur ; le contrat passe en 0.8.0. Aucun autre schéma ne change.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs portent les bornes d'un usage ? | Identité et admission ; Moteur et disponibilité ; Assemblage et configuration | BRN-01 à BRN-03 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Où l'échéance et la longueur de l'usage s'appliquent-elles ? | Identité et admission ; Moteur et disponibilité | BRN-01, BRN-02, BRN-04 | `docs/architecture/diagrams/local-generation.md` |
| Classes | UML | Quels types portent les deux bornes ? | Identité et admission | BRN-01 à BRN-03 | `docs/architecture/diagrams/local-generation.md` |
| États | UML | Non applicable : la place d'admission et le flux gardent leurs cycles de vie ; seule la durée change | — | — | — |
| Activité | flowchart, adaptation UML | Un usage est-il recevable au démarrage ? | Assemblage et configuration | BRN-03 | `docs/architecture/diagrams/local-generation.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change (ARCH-007) | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucune relation externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : la passerelle ne stocke rien | — | — | — |

### Quels blocs portent les bornes d'un usage ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : BRN-01 à BRN-03

```mermaid
C4Component
    title Bornes par usage — blocs touchés

    System_Ext(app, "Application", "Nomme un usage, jamais une borne")
    System_Ext(ollama, "Ollama", "Produit la sortie")

    Container_Boundary(passerelle, "Passerelle") {
        Component(factory, "GatewayFactory", "Quarkus CDI", "Modifié : lit les bornes d'un usage, refuse au-delà du plafond")
        Component(route, "GenerationRoute", "Java, paquet domain", "Étendu : échéance et longueur de sortie")
        Component(useCase, "GenerateUseCase", "Java, paquet application", "Modifié : échéance de la route")
        Component(admitter, "Admitter", "Java, paquet application", "Modifié : échéance par demande")
        Component(adapter, "OllamaAdapter", "Java, paquet ollama", "Modifié : longueur de la route")
        Component(resource, "GenerationResource", "Jakarta REST", "Existant : refuse tout champ inconnu")
    }

    Rel(app, resource, "Usage et texte", "HTTP/JSON")
    Rel(resource, useCase, "Exécute")
    Rel(factory, route, "Construit au démarrage")
    Rel(useCase, route, "Lit les bornes")
    Rel(useCase, admitter, "Demande une place jusqu'à l'échéance")
    Rel(useCase, adapter, "Demande une sortie")
    Rel(adapter, ollama, "POST /api/chat", "HTTP/JSON, boucle locale")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Les deux bornes voyagent avec la route, comme le contexte et la sortie réservée : aucun bloc n'apprend à lire la configuration d'un usage.

### Où l'échéance et la longueur de l'usage s'appliquent-elles ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : BRN-01, BRN-02, BRN-04

```mermaid
sequenceDiagram
    autonumber
    participant app as Application
    participant resource as GenerationResource
    participant useCase as GenerateUseCase
    participant admitter as Admitter
    participant adapter as OllamaAdapter
    participant ollama as Ollama

    app->>resource: POST /v1/generations, usage et texte
    alt Corps avec un champ de borne
        resource-->>app: 400 INVALID_INPUT, aucune inférence
    else Corps conforme
        resource->>useCase: Autorise, lit la route de l'usage
        useCase->>admitter: Place, jusqu'à l'échéance de la route
        alt Attente dépassée, file pleine ou quota épuisé
            admitter-->>useCase: BUSY ou QUOTA_EXHAUSTED
            resource-->>app: 429, aucune inférence
        else Place obtenue
            useCase->>adapter: generate(route, demande, temps restant)
            adapter->>ollama: POST /api/chat
            alt Sortie complète, dans la longueur de la route
                ollama-->>adapter: Sortie
                resource-->>app: 200
            else Sortie plus longue que la longueur de la route
                ollama-->>adapter: Sortie
                resource-->>app: 502 BAD_RESPONSE, sans sortie
            else Échéance de la route atteinte
                ollama--xadapter: Appel coupé
                resource-->>app: 504 TIMEOUT, sans répétition
            end
            useCase->>admitter: Rend la place
        end
    end
```

L'attente en file reste bornée par `max-wait`, commun : un usage long n'attend pas plus longtemps sa place, il dispose de plus de temps une fois servi.

### Quels types portent les deux bornes ?

**Type** : `classDiagram` (UML) · **Portée** : existant et cible · **Exigences** : BRN-01 à BRN-03

```mermaid
classDiagram
    class GenerationRoute {
        <<record>>
        model
        strategy
        contextTokens
        outputTokens
        maxTotal
        maxOutputLength
        +withMaxTotal(declared, ceiling) GenerationRoute
        +withMaxOutputLength(declared, ceiling) GenerationRoute
    }
    class Admission {
        +remaining() Duration
    }
    class Deadline {
        <<record>>
        receivedAtNanos
        maxTotal
        +remaining() Duration
    }
    class GenerateUseCase {
        +execute(client, request, receivedAtNanos) Generation
    }
    class Admitter {
        +admit(client, operation, receivedAtNanos, maxTotal) Admission
    }
    GenerateUseCase --> GenerationRoute : lit les bornes
    GenerateUseCase --> Admitter : passe l'échéance
    Admitter --> Admission : délivre
    Admission --> Deadline : porte
```

La règle du plafond vit dans le domaine : elle se teste sans configuration ni moteur. Une méthode par borne, plutôt qu'un seul type pour les deux plafonds : `GatewayFactory` ajoute ainsi au refus la clé de l'usage et celle du plafond en cause. Aucun port ne change de nature ; `GenerationPort` reçoit déjà la route.

### Un usage est-il recevable au démarrage ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : BRN-03

```mermaid
flowchart TD
    debut(["Usage lu dans la configuration"]) --> declare{"Déclare une échéance ou une longueur ?"}
    declare -->|Non| communes(["Bornes communes"])
    declare -->|Oui| positive{"Valeur strictement positive ?"}
    positive -->|Non| arret(["Arrêt : clé de l'usage nommée"])
    positive -->|Oui| plafond{"Au plus égale au plafond ?"}
    plafond -->|Non| arret2(["Arrêt : clé de l'usage et clé du plafond nommées"])
    plafond -->|Oui| serveur{"Plafond d'échéance sous le délai d'inactivité HTTP ?"}
    serveur -->|Non| arret3(["Arrêt : clé du plafond et délai HTTP nommés"])
    serveur -->|Oui| ok(["Usage servi avec ses bornes"])
```

Le contrôle de `Lifecycle` sur le délai d'inactivité du serveur HTTP s'étend au plafond : une échéance d'usage ne peut pas dépasser ce que le serveur laisse vivre.

## Decisions

- **D1 — Bornes portées par la route.** Écarté : une échéance par application, trop large pour ARGOS, dont les usages sont courts ; une échéance par profil lue dans le manifeste, que Watchtower ne publie pas encore (son changement `contrat-de-service` cadre des durées observées, pas des limites).
- **D2 — Un plafond, pas une liberté.** Une inférence à la fois (ARCH-008, accepté) : la plus longue échéance admise est l'attente la plus longue qu'une autre application peut subir derrière une demande. L'exploitant la règle en un seul endroit.
- **D3 — Valeurs communes par défaut.** Un usage qui ne déclare rien garde 30 s et 4 000 points de code : aucune configuration existante ne change de comportement.
- **D4 — Aucun plafond par défaut au-dessus des valeurs communes.** Sans mesure d'un usage long, le plafond proposé par défaut égale les valeurs communes : relever une borne demande de régler le plafond. Écarté : un plafond par défaut plus haut, qui serait un seuil sans source.
- **D5 — L'attente en file ne s'allonge pas.** `max-wait` reste commun : la borne d'un usage porte sur son temps de moteur, pas sur son droit à attendre.
- **D6 — Un plafond sous la valeur commune est refusé.** Il contredirait l'usage qui ne déclare rien. Le plafond d'échéance livré vaut `${heimdall.admission.max-total}` : relever l'échéance commune ne demande pas de le régler.
- **D7 — Octets du moteur.** 1 Mio jusqu'à 4 000 points de code, puis 256 octets de plus par point de code : un flux écrit une ligne JSON par fragment, et 1 Mio coupait un flux de 8 000 points de code. La réponse reste bornée : des lignes qui n'ajoutent aucun point de code, comme une réflexion du modèle ou les blancs de bord, peuvent atteindre la borne d'octets avant la longueur et donnent aussi `BAD_RESPONSE`.

## Sécurité et confidentialité

Les bornes viennent du serveur ; une demande qui en porte une est refusée (BRN-04). Une longueur de sortie plus grande élargit ce qu'un modèle peut produire en réponse à un texte hostile : la sortie reste soumise au schéma demandé et n'est jamais journalisée.

## Concurrence et admission

Une échéance plus longue occupe la place active plus longtemps. Derrière un usage au plafond, une application voisine attend jusqu'à `max-wait`, puis reçoit `BUSY` : c'est le coût que D2 rend visible. L'ordre de service et les quotas ne changent pas.

## Observabilité

La ligne de journal d'une génération porte déjà l'usage et ses durées. Aucune borne n'y est ajoutée : elle se lit dans la configuration.

## Vérification

| Exigence | Preuve |
| --- | --- |
| BRN-01 | Tests de contrat sur moteur simulé à délai réglé, de même nature que `GenerationContractTest` et les tests de flux de H-34 |
| BRN-02 | Tests à la longueur exacte et à un point de code de plus, en réponse complète et en flux |
| BRN-03 | Tests du domaine sur `GenerationRoute`, tests de démarrage de même nature que `GenerationStartupTest` |
| BRN-04 | `GenerationContractTest`, exemples invalides du contrat |
| Usage long réel | Essai sur Ollama réel avec `jarvis-brainiac:0.1.0` : durées et longueurs, sans texte |

## Migration Plan

Activation : régler les plafonds, puis les bornes de l'usage. Retour : retirer les deux clés de l'usage. Retour au fournisseur direct : l'application rétablit son adaptateur Ollama par configuration (MOT-05).

## Risks / Trade-offs

- [Une application monopolise le moteur avec un usage long] → le plafond et le tour de rôle la bornent ; H-37 mesure l'attente infligée.
- [Client dont le délai est plus court que l'échéance de son usage] → il abandonne une demande encore servie ; `docs/etude/integration.md` doit donner la règle par usage.
- [Durée de Brainiac non mesurée] → l'essai réel la relève avant tout réglage.

## Open Questions

- [Question] Faut-il aussi régler `max-wait` par usage pour une demande interactive, qui préfère un refus rapide à une attente ?
- [Question] Le résumé doit-il recevoir la même possibilité, ou garder des bornes publiées par son contrat ?

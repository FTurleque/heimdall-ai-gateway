# Design

**Profil** : complet

## Context

[Existant vérifié] `ClientPolicy` reçoit une table d'un jeton vers un `Client`, refuse un jeton vide, et compare le condensé SHA-256 du jeton présenté à ceux de la table, en temps constant. `GatewayFactory` construit cette table depuis `heimdall.clients.<alias>.token` et refuse deux applications au même jeton.

[Existant vérifié] `RequestIntake` journalise l'alias de l'application reconnue et l'issue ; un jeton inconnu est journalisé sans alias. `Client` porte l'alias, les opérations et les limites.

Exigences : `openspec/changes/rotation-des-jetons/specs/token-rotation/spec.md`. Décisions en vigueur : ARCH-002, ARCH-008 et ARCH-009 (acceptés).

## Goals / Non-Goals

**Goals:**

- remplacer un jeton sans qu'une application reçoive 401 ;
- savoir, par les journaux, quand une application a basculé.

**Non-Goals:**

- éviter tout redémarrage : la configuration reste lue au démarrage ;
- gérer plus de deux jetons par application.

## Composants et contrats

| Bloc | Paquet | Responsabilité | Change |
| --- | --- | --- | --- |
| `ClientPolicy` | `domain` | Deux condensés au plus par application ; rend le rang du jeton reconnu | Étendu |
| `GatewayConfig`, `GatewayFactory` | `rest` | Clé du jeton suivant ; refus des doublons | Modifié |
| `RequestIntake` | `rest` | Rang du jeton dans la ligne de journal | Modifié |

Clé proposée : `heimdall.clients.<alias>.next-token`, facultative. Le contrat HTTP ne change pas.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs connaissent le second jeton ? | Identité et admission ; Assemblage et configuration | JET-01 à JET-04 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Comment un remplacement se déroule-t-il sans refus ? | Identité et admission ; Déploiement | JET-01, JET-02 | `docs/etude/exploitation.md` |
| Classes | UML | Quels types portent le rang d'un jeton ? | Identité et admission | JET-01, JET-03, JET-04 | `docs/architecture/arc42/05-vue-blocs.md` |
| États | UML | Par quels états passe le jeton d'une application ? | Identité et admission | JET-01, JET-02 | `docs/etude/exploitation.md` |
| Activité | flowchart, adaptation UML | Non applicable : la seule décision ajoutée, le refus d'un doublon au démarrage, tient en une règle déjà dessinée pour le jeton unique | — | — | — |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change (ARCH-007) | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute ; l'exploitant règle déjà les clients | — | — | — |
| Déploiement | C4 | Non applicable : le second jeton vient de la source protégée qui porte déjà le premier ; aucun secret d'une autre nature ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucune relation externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : la passerelle ne stocke aucun jeton ; elle n'en garde que le condensé en mémoire | — | — | — |

### Quels blocs connaissent le second jeton ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : JET-01 à JET-04

```mermaid
C4Component
    title Rotation des jetons — blocs touchés

    System_Ext(app, "Application", "Présente son jeton, courant ou suivant")

    Container_Boundary(passerelle, "Passerelle") {
        Component(factory, "GatewayFactory", "Quarkus CDI", "Modifié : lit le jeton suivant, refuse un doublon")
        Component(policy, "ClientPolicy", "Java, paquet domain", "Étendu : deux condensés par application, rang reconnu")
        Component(intake, "RequestIntake", "Java, paquet rest", "Modifié : journalise le rang")
        Component(useCases, "Cas d'usage", "Java, paquet application", "Existant : autorisent par ClientPolicy")
    }

    Rel(app, intake, "Demande avec jeton porteur", "HTTP")
    Rel(intake, useCases, "Demande l'autorisation")
    Rel(useCases, policy, "Résout le jeton")
    Rel(factory, policy, "Construit au démarrage")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

Les trois opérations autorisent par le même bloc : le second jeton vaut pour toutes sans que les cas d'usage changent.

### Comment un remplacement se déroule-t-il sans refus ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : JET-01, JET-02

```mermaid
sequenceDiagram
    autonumber
    actor exploitant as Exploitant
    participant passerelle as Passerelle
    participant app as Application

    exploitant->>passerelle: Ajoute le jeton suivant, redémarre
    app->>passerelle: Demande avec le jeton courant
    passerelle-->>app: 200, rang courant journalisé
    exploitant->>app: Règle le jeton suivant
    app->>passerelle: Demande avec le jeton suivant
    passerelle-->>app: 200, rang suivant journalisé
    exploitant->>passerelle: Fait du suivant le jeton, retire l'ancien, redémarre
    alt Demande avec le jeton conservé
        app->>passerelle: Demande
        passerelle-->>app: 200
    else Demande avec l'ancien jeton
        app->>passerelle: Demande
        passerelle-->>app: 401 UNAUTHENTICATED, aucune inférence
    end
```

Pendant un redémarrage, l'application traite l'absence de la passerelle comme toute indisponibilité, sans répétition (MOT-04) : le remplacement n'ajoute aucun cas à son adaptateur.

### Quels types portent le rang d'un jeton ?

**Type** : `classDiagram` (UML) · **Portée** : existant et cible · **Exigences** : JET-01, JET-03, JET-04

```mermaid
classDiagram
    class ClientPolicy {
        +ClientPolicy(tokens)
        +authorize(token, operation) Recognised
    }
    class DeclaredToken {
        <<record>>
        key
        value
        client
        rank
    }
    class Recognised {
        <<record>>
        client
        rank
    }
    class TokenRank {
        <<enumeration>>
        CURRENT
        NEXT
    }
    class Client {
        <<record>>
        alias
        operations
        limits
    }
    ClientPolicy ..> DeclaredToken : garde son condensé
    ClientPolicy ..> Recognised : rend
    DeclaredToken --> Client
    DeclaredToken --> TokenRank
    Recognised --> Client
    Recognised --> TokenRank
```

Le rang ne sert qu'au journal : les droits, la file et le quota viennent du `Client`, identique pour les deux jetons. `DeclaredToken` porte la clé de configuration que nomme un refus ; sa valeur n'est jamais imprimée. Un refus 403 garde le `Recognised` dans `GatewayFailure`, pour le journal seulement.

### Par quels états passe le jeton d'une application ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : JET-01, JET-02

```mermaid
stateDiagram-v2
    state "Un jeton" as Seul
    state "Deux jetons valides" as Deux
    [*] --> Seul: application déclarée
    Seul --> Deux: jeton suivant ajouté, redémarrage
    Deux --> Seul: suivant devenu jeton, ancien retiré, redémarrage
    Deux --> Seul: jeton suivant abandonné, redémarrage
```

L'abandon ramène à l'état de départ : un remplacement commencé se défait sans effet pour l'application.

## Decisions

- **D1 — Deux jetons, pas une liste.** Un remplacement n'a besoin que de l'ancien et du nouveau. Écarté : une liste libre, qui inviterait à garder des jetons oubliés.
- **D2 — Configuration lue au démarrage.** Écarté pour ce changement : un rechargement sans arrêt, qui demanderait de définir le sort des demandes en cours et d'une politique invalide. Deux redémarrages courts de la passerelle suffisent, et aucun ne produit de 401.
- **D3 — Même `Client` pour les deux jetons.** Le quota et la file se comptent par alias (`ClientQuota`, `AdmissionGate` ; ARCH-008, accepté) : les deux jetons les partagent. Écarté : une entrée par jeton, dont les droits et les limites pourraient diverger pour une même application.
- **D4 — Rang dans le journal.** Sans lui, l'exploitant ne sait pas quand retirer l'ancien jeton.

## Sécurité et confidentialité

La comparaison reste faite sur des condensés, en temps constant, pour chaque condensé déclaré. Aucun message de démarrage ni aucun journal n'écrit un jeton : un doublon se signale par ses clés (JET-03). Deux jetons valides doublent la surface pendant le remplacement : la procédure demande de retirer l'ancien dès que le rang suivant apparaît seul dans les journaux.

## Concurrence et admission

Sans objet : la file, le quota et l'ordre de service se lisent sur l'alias, que les deux jetons partagent (JET-01-S2).

## Observabilité

Une ligne par demande porte `token=current` ou `token=next` à côté de l'alias, refus 403 compris : le jeton y est reconnu. Rien pour un jeton inconnu.

## Vérification

| Exigence | Preuve |
| --- | --- |
| JET-01, JET-03 | `ClientPolicyTest` sans moteur, `ClientSettingsTest` pour les refus de démarrage, `NextTokenStartupTest` pour le refus par une application lancée |
| JET-01-S2 | `ClientIsolationContractTest` : quota épuisé avec un jeton, refus avec l'autre |
| JET-02 | Test de contrat sur deux configurations successives |
| JET-04 | `RequestLogTest` pour le rang, `TokenRotationContractTest` pour les sentinelles |

## Migration Plan

Aucune action pour une configuration existante. Retour : retirer la clé du jeton suivant. Retour au fournisseur direct : sans objet, aucune route d'inférence ne change.

## Risks / Trade-offs

- [Ancien jeton laissé en place] → le rang dans les journaux le rend visible ; aucune expiration ne le retire à la place de l'exploitant.
- [Deux redémarrages de la passerelle par remplacement] → chacun interrompt les trois applications quelques secondes ; D2 l'accepte.

## Open Questions

- [Question] Faut-il refuser de démarrer quand un jeton suivant reste déclaré au-delà d'une durée ? Aucune durée n'a de source.

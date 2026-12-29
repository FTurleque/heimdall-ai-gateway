# Design

**Profil** : complet

## Context

[Existant vérifié] `Lifecycle.requirePositive` refuse une durée nulle ou négative en nommant sa clé et sa valeur. `ClientPolicy` refuse un jeton vide, de moins de 32 caractères ou répété, en nommant ses clés ; `ClientSettings` lui donne le nom de chaque clé.

Exigences : `openspec/changes/refus-reglages-demarrage/specs/`.

## Goals / Non-Goals

**Goals:** qu'une attente sans effet et un jeton qu'un en-tête ne transporte pas tel quel arrêtent le démarrage.

**Non-Goals:** corriger la valeur à la place de l'exploitant, par exemple en retirant une espace finale.

## Composants et contrats

| Bloc | Paquet | Change |
| --- | --- | --- |
| `Lifecycle` | `rest` | Contrôle le signe de l'attente maximale |
| `ClientPolicy` | `domain` | Refuse un caractère hors de `!` (0x21) à `~` (0x7E) |

Aucune clé, aucun port ni aucune signature ne change.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs refusent ces réglages ? | Assemblage et configuration ; Identité et admission | CFG-01, JET-06 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Non applicable : aucune demande n'atteint une passerelle qui ne démarre pas ; la vue d'activité montre les refus | — | — | — |
| Classes | UML | Non applicable : aucun type ni aucune signature ne change | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Dans quel ordre un jeton et une attente sont-ils refusés ? | Assemblage et configuration ; Identité et admission | CFG-01, JET-05, JET-06 | `docs/architecture/arc42/08-concepts-transverses.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port réseau, conteneur ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Quels blocs refusent ces réglages ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : CFG-01, JET-06

```mermaid
C4Component
    title Refus de réglages au démarrage — blocs touchés

    Person(exploitant, "Exploitant", "Règle les clients et les durées")
    Container_Boundary(passerelle, "Passerelle") {
        Component(lifecycle, "Lifecycle", "Quarkus CDI", "Modifié : attente maximale strictement positive")
        Component(gatewayFactory, "GatewayFactory", "Quarkus CDI", "Assemble les blocs au démarrage")
        Component(clientSettings, "ClientSettings", "Java", "Lit les applications : jetons, droits et part")
        Component(clientPolicy, "ClientPolicy", "Java", "Modifié : caractères admis d'un jeton")
    }

    Rel(exploitant, lifecycle, "Démarre avec sa configuration")
    Rel(lifecycle, gatewayFactory, "Reçoit les blocs assemblés")
    Rel(gatewayFactory, clientSettings, "Fait lire les applications")
    Rel(clientSettings, clientPolicy, "Déclare les jetons")
```

Chaque règle rejoint le bloc qui tient déjà la règle voisine.

### Dans quel ordre un jeton et une attente sont-ils refusés ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : CFG-01, JET-05, JET-06

```mermaid
flowchart TD
    debut(["Jeton déclaré"]) --> vide{"Vide ?"}
    vide -->|Oui| refus(["Arrêt, clé nommée"])
    vide -->|Non| ascii{"ASCII visible seulement ?"}
    ascii -->|Non| refus
    ascii -->|Oui| longueur{"32 caractères au moins ?"}
    longueur -->|Non| refus
    longueur -->|Oui| distinct{"Différent des autres ?"}
    distinct -->|Non| refus
    distinct -->|Oui| attente{"Attente maximale<br/>au-dessus de zéro ?"}
    attente -->|Non| refus
    attente -->|Oui| suite(["Contrôles suivants"])
```

## Decisions

- **D1 — Refuser, sans corriger.** [Décision] du propriétaire, 30 décembre 2026. Écarté : retirer les espaces autour du jeton ; la passerelle et l'application n'auraient plus la même valeur sous les yeux.
- **D2 — De `!` à `~`.** La règle du client Java. Écarté : le jeu `b64token` de la RFC 6750, plus étroit, qui refuserait des jetons qu'un en-tête transporte.
- **D3 — Vide, caractères, longueur, doublon.** Un jeton vide garde son message. Les caractères passent avant la longueur : allonger un jeton ne corrige pas un caractère refusé, et l'exploitant ne corrige qu'une fois. Une fois les caractères admis, chacun occupe une unité : `String.length()` compte juste, sans point de code.
- **D4 — Ne dire ni le caractère ni sa position.** Le message nomme la clé et la règle. Une position renseignerait un lecteur du journal sur le jeton.
- **D5 — Attente au-dessus de zéro, sans minimum d'une milliseconde.** `AdmissionGate` la compte en nanosecondes : aucune conversion ne la ramène à zéro.
- **D6 — Mécanisme.** `Duration.isPositive` et `String.chars` du JDK 21 suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Le message de refus porte la clé, jamais le jeton, un caractère ou sa position.

## Concurrence et admission

Aucun changement : `AdmissionGate` garde sa règle d'attente.

## Observabilité

Aucun changement : un refus de démarrage paraît dans le journal par son message.

## Vérification

| Exigence | Preuve |
| --- | --- |
| CFG-01 | `LifecycleTest`, attente à 0, à −1 ms et à une nanoseconde |
| JET-06 | `ClientPolicyTest`, voisins de chaque borne, caractères invisibles, jetons courant et suivant, chaque caractère admis ; `ClientSettingsTest` par les clés de configuration |

## Migration Plan

Avant la mise à jour, le propriétaire contrôle les caractères de chaque jeton en service sans l'afficher, remplace un jeton refusé par la procédure à deux jetons, et vérifie l'attente maximale (`docs/etude/exploitation.md`, « Avant la mise à jour »). Retour : redéployer la version antérieure, qui accepte la même configuration. Retour au fournisseur direct : aucune route ne change, chaque application rétablit son fournisseur comme avant.

## Risks / Trade-offs

- [Passerelle qui ne démarre plus après la mise à jour] → le message nomme la clé ; le contrôle préalable passe avant.
- [Attente à zéro employée pour refuser toute attente] → `heimdall.admission.queued=0` donne ce comportement.

## Open Questions

Aucune.

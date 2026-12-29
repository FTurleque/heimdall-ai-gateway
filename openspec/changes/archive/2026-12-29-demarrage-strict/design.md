# Design

**Profil** : complet

## Context

[Existant vérifié] `Lifecycle` refuse déjà au démarrage une durée au-dessus des délais de Quarkus, et `GatewayFactory` un usage sans modèle, un plafond dépassé ou un statut non admis. Le message nomme la clé.

[Existant vérifié] `EngineModels.requireCloudDisabled` lit `/api/status` par `EngineHttp.tree`, qui rend `BAD_RESPONSE` sur un JSON illisible. Un état absent rend déjà `UNAVAILABLE`.

[Existant vérifié] Les jetons fictifs des tests et du banc comptent moins de 32 caractères, comme `test-token-argos` ou `jeton-fictif-essai`.

Exigences : `openspec/changes/demarrage-strict/specs/`.

## Goals / Non-Goals

**Goals:** qu'aucune valeur de configuration sans effet utile ne laisse démarrer la passerelle, et qu'aucune sortie ne porte une valeur que JSON n'admet pas.

**Non-Goals:** mesurer l'entropie d'un jeton ; la longueur n'en est qu'un indice.

## Composants et contrats

| Bloc | Paquet | Change |
| --- | --- | --- |
| `Lifecycle` | `rest` | Contrôle le signe des durées, avant leur borne haute |
| `Operations` | `domain` | Donne l'ensemble des opérations offertes |
| `GatewayFactory` | `rest` | Refuse une opération hors de cet ensemble, en nommant la clé |
| `ClientPolicy` | `domain` | Refuse un jeton sous la longueur minimale |
| `ManifestReader` | `watchtower` | Garde l'écriture exacte de la version, à prouver par un test avant le code |
| `OutputSchema` | `domain` | N'admet qu'un nombre fini |
| `EngineModels` | `ollama` | Traduit un état illisible en `UNAVAILABLE` |

Aucune clé ni aucun port ne s'ajoute. `/api/show`, `/api/tags`, `/api/version` et `/api/ps` illisibles gardent 502 : hors périmètre. `heimdall.admission.max-wait` garde sa règle : hors périmètre.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs refusent une configuration ? | Assemblage et configuration ; Identité et admission ; Profils et instruction ; Moteur et disponibilité | CFG-01, CFG-02, JET-05, PID-06 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Que reçoit une application quand l'état du cloud est illisible ? | Moteur et disponibilité ; Identité et admission | LOC-03, SCH-06, GNR-02-S5 | `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Quels types portent les règles ? | Identité et admission ; Résumé | CFG-02, JET-05, SCH-06 | `docs/architecture/arc42/05-vue-blocs.md` |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Dans quel ordre le démarrage refuse-t-il ? | Assemblage et configuration | CFG-01, CFG-02, JET-05, PID-06 | `docs/architecture/arc42/08-concepts-transverses.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port réseau, conteneur ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Quels blocs refusent une configuration ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : CFG-01, CFG-02, JET-05, PID-06

```mermaid
C4Component
    title Démarrage strict — blocs touchés

    Person(exploitant, "Exploitant", "Règle les clients et les durées")
    Container_Boundary(passerelle, "Passerelle") {
        Component(lifecycle, "Lifecycle", "Java, paquet rest", "Modifié : durées strictement positives")
        Component(factory, "GatewayFactory", "Java, paquet rest", "Modifié : opérations connues")
        Component(operations, "Operations", "Java, paquet domain", "Modifié : ensemble des opérations offertes")
        Component(policy, "ClientPolicy", "Java, paquet domain", "Modifié : longueur minimale d'un jeton")
        Component(reader, "ManifestReader", "Java, paquet watchtower", "Modifié : version telle qu'écrite")
    }

    Rel(exploitant, lifecycle, "Démarre", "fichier local")
    Rel(factory, operations, "Compare les droits")
    Rel(factory, policy, "Déclare les jetons")
    Rel(factory, reader, "Lit les profils")
```

Chaque règle reste avec la donnée qu'elle protège ; `rest` ajoute le nom de la clé.

### Que reçoit une application quand l'état du cloud est illisible ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible · **Exigences** : LOC-03, SCH-06, GNR-02-S5

```mermaid
sequenceDiagram
    autonumber
    participant app as Application
    participant useCase as Cas d'usage
    participant adapter as OllamaAdapter
    participant ollama as Ollama

    app->>useCase: Demande autorisée et valide
    useCase->>useCase: Prend la place active
    useCase->>adapter: Demande un résultat
    adapter->>ollama: GET /api/status
    alt État lisible, cloud désactivé
        adapter->>ollama: POST /api/chat
        ollama-->>adapter: Sortie
        alt Sortie conforme
            useCase-->>app: 200
        else Nombre non fini
            useCase-->>app: 502 BAD_RESPONSE
        end
    else État illisible, absent ou cloud actif
        adapter-->>useCase: UNAVAILABLE, aucun texte envoyé
        useCase-->>app: 503 UNAVAILABLE
    end
    useCase->>useCase: Rend la place active
```

Un moteur dont l'état ne se lit pas est traité comme un moteur au cloud actif : le doute vaut refus.

### Quels types portent les règles ?

**Type** : `classDiagram` (UML) · **Portée** : cible · **Exigences** : CFG-02, JET-05, SCH-06

```mermaid
classDiagram
    class Operations {
        +SUMMARY String
        +VECTORS String
        +GENERATION String
        +METRICS String
        +OFFERED Set~String~
    }
    class Client {
        <<record>>
        +mayRun(operation) boolean
    }
    class ClientPolicy {
        +MIN_TOKEN_LENGTH int
        +authorize(token, operation) Recognised
    }
    class DeclaredToken {
        <<record>>
    }
    class OutputSchema {
        +definition() Map
    }
    ClientPolicy --> DeclaredToken : contrôle la longueur
    ClientPolicy --> Client : reconnaît
    Client ..> Operations : droits choisis parmi
```

`OutputSchema` change de règle, pas de signature.

### Dans quel ordre le démarrage refuse-t-il ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : CFG-01, CFG-02, JET-05, PID-06

```mermaid
flowchart TD
    debut(["Démarrage"]) --> resume{"Profil des résumés<br/>lisible et admis ?"}
    resume -->|Non| refus(["Arrêt, clé nommée"])
    resume -->|Oui| droits{"Opérations offertes ?"}
    droits -->|Non| refus
    droits -->|Oui| jetons{"Jetons distincts,<br/>de 32 caractères au moins ?"}
    jetons -->|Non| refus
    jetons -->|Oui| vecteurs{"Politique vectorielle<br/>lisible et admise ?"}
    vecteurs -->|Non| refus
    vecteurs -->|Oui| usages{"Durée totale positive,<br/>usages complets et sous leurs plafonds ?"}
    usages -->|Non| refus
    usages -->|Oui| durees{"Autres durées positives,<br/>sous leur borne haute ?"}
    durees -->|Non| refus
    durees -->|Oui| pret(["Passerelle démarrée"])
```

`GatewayFactory` construit les blocs, et y contrôle la durée totale, avant que `Lifecycle` ne contrôle les autres durées. L'ordre dit seulement quel message paraît en premier : une configuration refusée n'accepte aucune demande.

## Decisions

- **D1 — Refuser au démarrage, sans corriger.** Écarté : remplacer une durée nulle par la valeur par défaut, qui cache la faute.
- **D2 — Un état illisible vaut 503.** [Décision] du propriétaire, 27 décembre 2026. Écarté : 502, qui dit « sortie inexploitable » alors qu'aucune inférence n'a eu lieu.
- **D3 — 32 caractères au moins.** [Décision] du propriétaire, 27 décembre 2026. Une procédure donne un jeton tiré de 32 octets aléatoires : 43 caractères en base64url, 64 en hexadécimal, au-dessus de la borne. Écarté : une mesure d'entropie, peu sûre.
- **D4 — Garder l'écriture exacte de la version.** Cherché dans Jackson, déjà présent : lire le scalaire tel que le manifeste l'écrit ; la lecture d'un nombre en décimal exact peut retirer le zéro final, le test de PID-06-S1 tranche. Écarté : refuser une version sans guillemets, qui arrêterait un manifeste publié valide.
- **D5 — Mécanisme.** `Duration.isPositive` (JDK 18 et suivants) et `Double.isFinite` suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Un message de refus nomme la clé et la longueur exigée, jamais le jeton. LOC-03 renforce SEC-001 : un état inconnu n'autorise aucun envoi. Aucun moteur ne reçoit de texte avant ce contrôle.

## Concurrence et admission

La place prise avant la lecture de l'état se rend comme pour toute panne. Aucun autre changement.

## Observabilité

La ligne de journal d'une demande porte `UNAVAILABLE` au lieu de `BAD_RESPONSE` pour un état illisible ; les compteurs d'OBS-01 suivent.

## Vérification

| Exigence | Preuve |
| --- | --- |
| CFG-01 | `LifecycleTest` et `GenerationSettingsTest`, chaque clé à zéro, sous zéro et à sa plus petite valeur ; `ZeroDelayStartupTest` pour l'application lancée |
| CFG-02 | `ClientSettingsTest`, et `Operations` comparé aux constantes déclarées |
| JET-05 | `ClientPolicyTest` à 31 et 32 caractères ; `ShortTokenStartupTest` pour l'application lancée |
| PID-06 | `ManifestReaderTest`, puis `GenerationContractTest` pour l'en-tête |
| SCH-06, GNR-02-S5 | `OutputSchemaTest`, `SummaryContractTest`, `GenerationContractTest` |
| LOC-03 | Les trois tests qui acceptent 502 ou 503 n'acceptent plus que 503, pour les trois opérations |

Un Ollama réel ne rend pas un état illisible sur commande : LOC-03 se prouve sur moteur simulé seulement.

## Migration Plan

Avant la mise à jour : relever la longueur de chaque jeton sans l'écrire, et remplacer un jeton court par la procédure à deux jetons (`docs/etude/exploitation.md`, « Remplacer le jeton d'une application »). Retour : redéployer la version antérieure, qui accepte la même configuration. Retour au fournisseur direct : chaque application rétablit son fournisseur, sans lien avec ce changement.

## Risks / Trade-offs

- [Passerelle qui ne démarre plus après la mise à jour] → le message nomme la clé ; la procédure de migration passe avant.
- [Jetons fictifs du banc et des recettes] → les remplacer dans le même changement, sans quoi aucune campagne ne démarre.
- [Jeton long mais prévisible] → non détecté ; la procédure donne la commande de tirage.

## Open Questions

Aucune.

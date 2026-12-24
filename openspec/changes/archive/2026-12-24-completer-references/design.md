# Design

**Profil** : complet

## Context

Besoin et preuves : `proposal.md`. Seul le propriétaire accepte ou remplace un ADR. Un ADR accepté garde son texte ; seul son statut passe à « Remplacé par ». La seule exception est la mise au gabarit autorisée le 22 décembre 2026 (`proposal.md`).

## Goals / Non-Goals

**Goals:** configurer la passerelle et rejouer une mesure sans lire le code ; un registre conforme à sa propre décision.

**Non-Goals:** créer un nouvel espace documentaire.

## Composants et contrats

| Page | Ajout |
| --- | --- |
| Nouvel ADR (préfixe GEN) et ses règles | Contenu de GEN-001, avec l'exception `gabarit/` |
| `docs/architecture/arc42/09-decisions.md` | Ligne du nouvel ADR |
| `docs/etude/exploitation.md` | Référence de configuration : clé, variable, défaut, effet ; format du fichier des clients |
| `docs/benchmarks/README.md` | Titre général, section M2 |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quelles sources la référence de configuration suit-elle ? | Assemblage et configuration, Contrôles et CI | — | `docs/developer/controles.md` |
| Séquence | UML | Non applicable : remplacée par l'activité : le changement ajoute un contrôle | — | — | — |
| Classes | UML | Non applicable : aucun type de production ajouté | — | — | — |
| États | UML | Quelle décision régit le registre ? | Contrôles et CI | — | `docs/developer/archgate.md` |
| Activité | flowchart, adaptation UML | Une variable est-elle documentée ? | Contrôles et CI | — | `docs/developer/controles.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance modifiée | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ajoutés | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ou secret ajouté ; la référence décrit ceux qui existent | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe | — | — | — |
| Stockage | entité-relation | Non applicable : aucune donnée | — | — | — |

### Quelles sources la référence de configuration suit-elle ?

**Type** : `C4Component` · **Portée** : cible, sauf mention « existant » · **Constat** : AUD-DOC-12

```mermaid
C4Component
    title Référence de configuration — sources et contrôle

    Person(exploitant, "Exploitant", "Configure les clients et surveille l'état")

    Container_Boundary(depot, "Dépôt") {
        Component(proprietes, "application.properties", "Quarkus", "Existant : clés, variables HEIMDALL_* et défauts")
        Component(gatewayConfig, "GatewayConfig", "Java", "Existant : déclare les clés heimdall.*")
        Component(exploitation, "exploitation.md", "Markdown", "Modifié : clé, variable, défaut et effet")
        Component(couverture, "Test de couverture", "Contrôle", "Cible : compare les deux listes")
    }

    Rel(proprietes, gatewayConfig, "Fournit les valeurs, lues par Quarkus")
    Rel(couverture, proprietes, "Relève les variables")
    Rel(couverture, exploitation, "Relève les variables")
    Rel(exploitant, exploitation, "Consulte")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

Le fichier de propriétés reste la source ; la page l'explique et le test empêche l'écart.

### Une variable est-elle documentée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Constat** : AUD-DOC-12

```mermaid
flowchart TD
    debut(["Relever les variables HEIMDALL_*"]) --> vide{"Liste vide ?"}
    vide -->|Oui| echec(["Échec : le relevé ne lit rien"])
    vide -->|Non| manque{"Variable absente de la page ?"}
    manque -->|Oui| nomme(["Échec, variable nommée"])
    manque -->|Non| surplus{"Variable de la page<br/>inconnue du fichier ?"}
    surplus -->|Oui| nomme
    surplus -->|Non| conforme(["Conforme"])
```

Le premier test évite qu'un motif erroné donne une fausse réussite. Les variables des clients (`HEIMDALL_CLIENTS_*`) et celles du Compose ne sont pas dans `application.properties` : la page les décrit à part, hors de la comparaison.

### Quelle décision régit le registre ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Constat** : AUD-DOC-05

```mermaid
stateDiagram-v2
    state "GEN-001 en vigueur, avec ses règles" as gen001
    state "Nouvel ADR proposé, GEN-001 en vigueur" as propose
    state "Nouvel ADR en vigueur, règles transférées" as nouveau
    [*] --> gen001
    gen001 --> propose: rédaction
    propose --> gen001: rejet par le propriétaire
    propose --> nouveau: acceptation par le propriétaire
```

Dans chaque état, une décision et une seule porte les règles automatiques : aucune période sans contrôle.

## Decisions

- **D1 — Le nouvel ADR remplace GEN-001 en entier.** Son numéro se prend au registre à la rédaction. Deux décisions en vigueur sur le même registre obligeraient à les lire ensemble. Écarté : sortir les gabarits du registre, option non retenue par le propriétaire.
- **D2 — Les règles suivent la décision en vigueur.** À l'acceptation, le fichier de règles passe de GEN-001 au nouvel ADR. Avant, GEN-001 garde les siennes : aucune période sans contrôle.
- **D3 — L'index porte le statut courant.** Un ADR renvoie à `09-decisions.md` pour le statut des autres décisions au lieu de le recopier.
- **D4 — La référence de configuration rejoint la page d'exploitation**, qui décrit déjà le démarrage. Écarté : un README sous `prototypes/`, seconde source. Un test compare les variables `HEIMDALL_*` d'`application.properties` à celles de la page. [Existant vérifié] `ContractBoundsTest` compare déjà des constantes au contrat : il sert de modèle.
- **D5 — « Backlog », sans plage de numéros**, pour qu'un ajout ne périme aucun libellé.
- **D6 — Garder la mémoire `archgate-developer`** et dire dans `.claude/README.md` quel agent l'utilise. Écarté : la supprimer, comme le propose l'audit.

## Sécurité et confidentialité

Les exemples de configuration portent des valeurs fictives évidentes (`<jeton>`).

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-DOC-05, AUD-DOC-06 | `verify --only=registry,rules,links` |
| AUD-DOC-12 | Test de couverture des variables ; démarrage suivi pas à pas par un relecteur |
| AUD-DOC-11, AUD-DOC-13, AUD-DOC-14 | Recherche des formulations remplacées ; `verify --only=links` |

Le rendu des diagrammes sur GitHub se constate à l'œil : la page note la date et les vues lues.

## Migration Plan

Une PR documentaire ; le nouvel ADR peut attendre la décision du propriétaire sans bloquer le reste. Retour : annuler les commits. Le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Nouvel ADR rejeté] → la contradiction demeure ; revenir à l'option du déplacement.
- [Références à GEN-001 dans le dépôt] → les reprendre à l'acceptation ; la règle `adr-references-resolve` signale un identifiant inconnu, pas un ADR remplacé.

## Open Questions

- [Question] Le test de couverture vit-il dans `verify` ou dans les tests Maven ? Recommandé : dans `verify`, qui lit déjà `docs/`, avec son test négatif.

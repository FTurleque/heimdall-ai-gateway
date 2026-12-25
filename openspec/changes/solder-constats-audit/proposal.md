# Proposal

## Why

La vérification d'audit du 24 décembre 2026 (commit `d3e79ec`, synthèse hors dépôt) laisse trois constats qu'aucun changement ne porte.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-SEC-15 | Faible | `.claude/rules/gouvernance.md` fait valoir `"approved": true` comme accord du propriétaire pour pousser et fusionner. `docs/project/sprints/campaigns/` ne figure pas dans les chemins protégés de `.claude/hooks/_common.mjs` : un assistant écrit cet accord sans confirmation |
| AUD-DOC-19 | Faible | `docs/developer/controles.md` annonce Maven 3.9.16 ; `prototypes/quarkus-gateway/.mvn/wrapper/maven-wrapper.properties` installe 3.10.3 |
| AUD-DOC-20 | Faible | Six `docs/project/sprints/AUDIT-*/SUIVI.md` disent « CI et fusion non vérifiées » pour huit changements fusionnés (PR 75 à 78, 81, 83 et 85) |

Un quatrième défaut est apparu en préparant ce changement : `judgeAdr` de `.claude/hooks/rules-paths.mjs` lit l'ADR du dossier principal, même quand l'édition vise un worktree. L'acceptation d'un ADR qui n'existe que dans un worktree passe alors sans confirmation. Preuve : le test « an ADR of a linked worktree is compared with its own content ».

## What Changes

- Comparer un ADR d'un worktree à son propre contenu.
- Demander confirmation quand une écriture pose l'accord d'une campagne FURY.
- Lire la version de Maven dans le fichier du wrapper, sans la recopier.
- Relier chaque sprint livré à sa pull request, et dire ce qu'un suivi de sprint prouve.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Les hooks sont un outillage de développement ; aucun comportement de HEIMDALL ne change. Le comportement attendu est la table de décision de `design.md`.

### Modified Capabilities

Aucune.

## Hors périmètre

- Contrôler qui a répondu à la confirmation : l'application la présente au propriétaire.
- Suivre un script qui écrit le manifeste : limite commune à tous les chemins protégés.
- Modifier FURY, qui vit hors du dépôt.

## Impact

- **Type et jalon** : outillage et documentaire, audit
- **Parties touchées** : Garde-fous des assistants, Contrôles et CI (documentation)
- **Application et opérations** : aucune
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun
- **ADR** : GEN-002 (accepté) respecté ; aucun nouvel ADR nécessaire, la règle de livraison existe déjà dans `.claude/rules/gouvernance.md`
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-31. Sans dépendance
- **Documentation durable** : `.claude/README.md`, `docs/developer/controles.md`, `docs/project/sprints/README.md`

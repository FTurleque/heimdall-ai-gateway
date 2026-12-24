# Proposal

## Why

La campagne `audit-s6` (H-26 et H-27) a relevé cinq passages que leurs sources contredisent. Un lecteur y trouve une preuve qui n'existe pas, un classement faux ou une porte déjà franchie.

| Constat | [Existant vérifié] |
| --- | --- |
| 1 | `docs/architecture/quality/scenarios.md`, QS-01 : « aucune connexion non locale observée sur Windows et Compose, moteur actif puis arrêté ». Sous Compose, moteur arrêté, les connexions sont indéterminées (R-05 de `docs/architecture/risks/register.md`, `docs/benchmarks/h23/releve-connexions.md`) |
| 2 | R-09 : exposition « Moyen » dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md`, qui le classe après les expositions faibles. Les autres risques de probabilité et d'impact moyens portent « Moyenne » |
| 3 | `docs/ROADMAP.md` : le lien « Architecture » mène à l'étude, celui de `README.md` au dossier arc42 |
| 4 | `.claude/agents/heimdall-superviseur.md` et `.claude/skills/heimdall-routage-documentaire/SKILL.md` disent que seul le cadrage de H-12 avance, alors que H-12 est terminé. Le second réserve l'archivage à une demande du propriétaire, sans la campagne FURY approuvée qu'admet `.claude/rules/gouvernance.md` |
| 5 | `docs/project/STATUS.md` publie une exécution de CI à 12 contrôles ; `main` en compte 13 depuis H-27 |

## What Changes

- Limiter QS-01 à ce que les relevés prouvent.
- Écrire et classer l'exposition de R-09 comme les autres.
- Donner la même destination au lien « Architecture ».
- Renvoyer à `STATUS.md` et à `gouvernance.md` au lieu de recopier un état.
- Publier les chiffres d'une exécution de CI de `main` qui contient H-27.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Le changement corrige des documents.

### Modified Capabilities

Aucune.

## Hors périmètre

- Relever les connexions sous Compose avec le moteur arrêté : reste ouvert avec R-05 et D-05.
- Modifier un ADR, une règle automatique ou un changement archivé.
- Redessiner les vues de composants du chapitre 05, dont des libellés se chevauchent sur GitHub.

## Impact

- **Type et jalon** : documentaire, audit
- **Parties touchées** : Garde-fous des assistants (deux consignes) ; aucune partie exécutable
- **Application et opérations** : aucune
- **Contrats et clients** : aucun
- **ADR** : aucun modifié ; aucun nouvel ADR nécessaire
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-30. Dépend de H-26 et de H-27
- **Documentation durable** : les pages citées

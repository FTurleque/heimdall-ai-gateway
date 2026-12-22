# Proposal

## Why

L'audit du 19 décembre 2026 (commit `67ab1d2`, rapport hors dépôt) montre que les garde-fous des assistants diffèrent selon l'outil employé : une action refusée par l'outil d'édition passe par le shell. La menace est un assistant dérivé ou une consigne injectée sur un poste mono-utilisateur, pas une attaque réseau. Les permissions restent la première défense.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-SEC-01 | Faible | `.claude/hooks/rules-bash.mjs` ne juge que les écritures vers `docs/architecture/adr` : une redirection vers `.claude/settings.json` ou `.env`, un `sed -i` ou un `rm` sur un hook passent sans décision ; `cat .env` aussi, alors que `Read(./.env)` est refusé |
| AUD-SEC-03 | Faible | `judgeNetwork` ne lit que les adresses avec schéma : `curl exemple.org` passe ; `node -e`, `python -c`, `eval` et `gh api … -f` ne sont pas jugés |
| AUD-SEC-04 | Faible | `.claude/settings.json` autorise sans invite `node --test`, `verify` et `mvn verify`, qui exécutent le code de la branche courante ; `git diff --output=<fichier>` écrit un fichier sous une permission de lecture |
| AUD-ARC-07 | Faible | `h10State` lit la ligne H-10 du tableau de `docs/project/STATUS.md` ; un tableau reformaté donne `unknown` sans signal |

## What Changes

- Juger une écriture par le shell comme la même écriture par l'outil d'édition.
- Demander confirmation pour les appels réseau et les évaluations de code que le hook laisse passer.
- Demander confirmation avant de placer une branche de PR dans l'arbre de travail.
- Signaler en CI une page d'état que le hook ne sait pas lire.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Les hooks sont un outillage de développement ; aucun comportement de HEIMDALL ne change. Le comportement attendu est la table de décision de `design.md`.

### Modified Capabilities

Aucune.

## Hors périmètre

- Suivre les substitutions de commande, les alias, les variables et `xargs` : limite documentée.
- Faire échouer les hooks fermés : la règle du dépôt impose l'échec ouvert (`.claude/rules/configuration-assistants.md`).
- Les réglages personnels du poste.

## Impact

- **Contrats et clients** : aucun
- **ADR** : aucun ; les règles existantes s'appliquent à un second outil
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-22. Sans dépendance
- **Documentation durable** : `.claude/README.md`

---
name: heimdall-pr-ci
description: Livrer un travail de HEIMDALL — branche thématique, commits Conventional Commits en français, pull request avec le modèle du dépôt (contrôles exécutés, contrôles absents, retour arrière), lecture de la CI, sans jamais fusionner ni pousser sur main. À utiliser pour « ouvre la PR », « commite », « où en est la CI », « prépare la livraison ».
---

# Livraison : branche, commits, PR, CI

## Avant de commiter

1. Les contrôles de la portée sont passés (skill `heimdall-verification`) ; ceux qui n'ont pu être lancés sont notés « indéterminés ».
2. `git status --short` : seuls les fichiers du sujet sont ajoutés, nommés un par un (pas `git add -A`). Aucun fichier de `.claude/settings.local.json`, de `.cache/`, de `benchmarks/work/`.
3. Aucun jeton, chemin personnel, contenu métier ni résumé dans le diff (`verify --only=privacy`).

## Branche et commits

- Branche thématique : `docs/…`, `feat/…`, `fix/…`, `ci/…`, `chore/…`, `refactor/…`, `test/…`. Jamais de commit ni de push sur `main`.
- Message en français, `type(portée): verbe à l'infinitif…`, un sujet par commit ; corps pour le pourquoi. Types : `feat`, `fix`, `docs`, `chore`, `refactor`, `test`, `ci`, `build`, `perf`, `style`, `revert`.
- Terminer par les lignes d'attribution demandées par l'environnement. Pas de `--no-verify`.

## Pull request

Utiliser le modèle `.github/pull_request_template.md` : contrôles exécutés, contrôles absents, retour arrière. Ajouter : les ADR concernés avec leur statut, la tâche H-xx, les portes vérifiées (H-10, M3), les décisions du propriétaire attendues. Une PR par sujet ; les adaptations des clients (ARGOS, MINOS, JARVIS) vont dans leurs dépôts.

`git push` et `gh pr create` demandent une validation. **Ne jamais fusionner** : la fusion revient au porteur ; pas de `gh pr merge`, pas de `--admin`.

## Lire la CI

`gh pr checks <n>` puis, pour un échec, `gh run view <id> --log-failed`. Jobs exigés sur `main` : « Fondations (Windows) », « Fondations (Linux) », « Banc », « Prototype », « Mutation », « Dépendances », « Secrets ». SonarCloud commente la PR mais n'est pas exigé. Distinguer :

- échec du changement → corriger sur la branche (commit de correction, pas de force-push) ;
- échec externe (service GitHub, base de vulnérabilités, secret absent) → le dire, ne pas masquer le contrôle ;
- job en attente ou annulé → « indéterminé ».

Les contrôles planifiés (`planifie.yml`) ne tournent pas sur PR.

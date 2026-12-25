# Tasks

## 1. Accord de campagne

- [x] 1.1 H-31 — Reconnaître dans `.claude/hooks/_common.mjs` un manifeste de campagne et son accord, et demander confirmation dans `rules-paths.mjs` et `rules-bash.mjs` selon la table de `design.md` (AUD-SEC-15). Partie : Garde-fous des assistants. Fin : chaque ligne de la table a un cas ; la règle retirée fait échouer les cas « confirmation ». Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs), 37 tests réussis sur 37 le 25 décembre 2026 sous Windows ; motif des manifestes neutralisé, les deux tests de la règle échouent
- [x] 1.3 H-31 — Lire l'ADR visé dans son worktree avant de juger son statut. Partie : Garde-fous des assistants. Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs), test « an ADR of a linked worktree is compared with its own content », même exécution
- [x] 1.2 H-31 — Décrire la règle, sa limite et les deux vues dans `.claude/README.md`, et la citer dans la section Livraison de `.claude/rules/gouvernance.md` (AUD-SEC-15). Preuve : [garde-fous](../../../../.claude/README.md#garde-fous), [livraison](../../../../.claude/rules/gouvernance.md#livraison) ; `verify` conforme le 25 décembre 2026

## 2. Documentation

- [x] 2.1 H-31 — Renvoyer à `maven-wrapper.properties` pour la version de Maven dans `docs/developer/controles.md` (AUD-DOC-19). Partie : Contrôles et CI. Fin : la page ne contient aucun numéro de version de Maven recopié du wrapper et le lien mène au fichier. Preuve : [versions figées](../../../../docs/developer/controles.md#versions-figées) ; aucune occurrence de `3.9.16` hors d'`openspec/changes/`, `verify` conforme le 25 décembre 2026
- [x] 2.2 H-31 — Remplacer l'état des six suivis `AUDIT-*` par le lien de leur pull request (AUD-DOC-20). Fin : huit changements reliés, chaque numéro vérifié par `gh pr view`. Preuve : [AUDIT-S1](../../../../docs/project/sprints/AUDIT-S1/SUIVI.md) et les cinq autres ; sept PR à l'état `MERGED`, chacune contient l'archive du changement relié, relevé du 25 décembre 2026
- [x] 2.3 H-31 — Écrire `docs/project/sprints/README.md` : ce que prouve un suivi, où lire l'état livré (AUD-DOC-20). Preuve : [page des sprints](../../../../docs/project/sprints/README.md)

## 3. Clôture

- [x] 3.1 H-31 — Mettre à jour la ligne H-31 de `docs/etude/backlog.md` et `docs/project/STATUS.md` si un état y change. Preuve : [backlog](../../../../docs/etude/backlog.md#suivi-openspec), [état du projet](../../../../docs/project/STATUS.md)
- [x] 3.2 H-31 — Exécuter les tests des hooks et `scripts/foundation/verify`. Fin : sortie 0, décompte des tests non nul. Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs) 37 sur 37, [`verify.mjs`](../../../../scripts/foundation/verify.mjs) 13 contrôles conformes, sous Windows le 25 décembre 2026

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

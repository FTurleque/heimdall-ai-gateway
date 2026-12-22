# Tasks

## 1. Écritures et lectures par le shell

- [x] 1.1 H-22 — Placer les chemins de secrets et de configuration des assistants dans `.claude/hooks/_common.mjs`, lus par les deux hooks (AUD-SEC-01). Preuve : [`_common.mjs`](../../../../.claude/hooks/_common.mjs), [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs) : tests d'édition inchangés et réussis
- [x] 1.2 H-22 — Refuser l'écriture et la lecture d'un fichier de secret, confirmer l'écriture vers les hooks et les réglages (AUD-SEC-01). Dépend de : 1.1. Fin : les cinq commandes de l'audit et `cat .env` reçoivent une décision ; `.env.example` passe. Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs), 34 tests réussis sur 34 le 22 décembre 2026 sous Windows

## 2. Réseau, évaluation et GitHub

- [x] 2.1 H-22 — Juger les hôtes sans schéma, `node -e`, `python -c`, `nc`, `eval` et le POST implicite de `gh api` (AUD-SEC-03). Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs), un cas bloquant et un cas passant par règle, sous Bash et PowerShell
- [x] 2.2 H-22 — Confirmer `--output` de `git diff`, `git log` et `git show`, et `gh pr checkout` (AUD-SEC-04). Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs), mêmes tests
- [x] 2.3 H-22 — Écrire dans `.claude/rules/gouvernance.md` qu'une PR externe ou de Dependabot se lit par `gh pr diff` avant tout checkout (AUD-SEC-04). Preuve : [règle « Code reçu d'une PR »](../../../../.claude/rules/gouvernance.md#code-reçu-dune-pr)

## 3. Page d'état

- [x] 3.1 H-22 — Ajouter un test qui échoue quand `h10State` rend `unknown` sur le dépôt (AUD-ARC-07). Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs), test « Status page » : la page du dépôt est lue, une copie sans la ligne H-10 rend `unknown`

## 4. Clôture

- [x] 4.1 Mettre à jour la table des hooks et les limites dans `.claude/README.md` (AUD-SEC-03). Preuve : [garde-fous](../../../../.claude/README.md#garde-fous)
- [x] 4.2 Exécuter les tests des hooks et `scripts/foundation/verify`. Fin : sortie 0. Preuve : [`hooks.test.mjs`](../../../../.claude/hooks/tests/hooks.test.mjs) et [`verify.mjs`](../../../../scripts/foundation/verify.mjs), exécutés le 22 décembre 2026 sous Windows : hooks 34 sur 34, `verify` conforme, tests négatifs 41 sur 41

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

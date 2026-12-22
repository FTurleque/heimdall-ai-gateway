# Tasks

## 1. Écritures et lectures par le shell

- [ ] 1.1 H-22 — Placer les chemins de secrets et de configuration des assistants dans `.claude/hooks/_common.mjs`, lus par les deux hooks (AUD-SEC-01). Preuve : tests d'édition inchangés et réussis
- [ ] 1.2 H-22 — Refuser l'écriture et la lecture d'un fichier de secret, confirmer l'écriture vers les hooks et les réglages (AUD-SEC-01). Dépend de : 1.1. Fin : les cinq commandes de l'audit et `cat .env` reçoivent une décision ; `.env.example` passe. Preuve : `node --test ".claude/hooks/tests/*.test.mjs"`

## 2. Réseau, évaluation et GitHub

- [ ] 2.1 H-22 — Juger les hôtes sans schéma, `node -e`, `python -c`, `nc`, `eval` et le POST implicite de `gh api` (AUD-SEC-03). Preuve : un cas bloquant et un cas passant par règle
- [ ] 2.2 H-22 — Confirmer `--output` de `git diff`, `git log` et `git show`, et `gh pr checkout` (AUD-SEC-04). Preuve : mêmes tests
- [ ] 2.3 H-22 — Écrire dans `.claude/rules/gouvernance.md` qu'une PR externe ou de Dependabot se lit par `gh pr diff` avant tout checkout (AUD-SEC-04). Preuve : règle publiée

## 3. Page d'état

- [ ] 3.1 H-22 — Ajouter un test qui échoue quand `h10State` rend `unknown` sur le dépôt (AUD-ARC-07). Preuve : le test échoue sur une copie dont la ligne H-10 est retirée

## 4. Clôture

- [ ] 4.1 Mettre à jour la table des hooks et les limites dans `.claude/README.md` (AUD-SEC-03). Preuve : page mise à jour
- [ ] 4.2 Exécuter les tests des hooks et `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

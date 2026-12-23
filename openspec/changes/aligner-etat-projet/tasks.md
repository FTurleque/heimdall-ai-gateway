# Tasks

## 1. Contrôle

- [ ] 1.1 H-26 — Ajouter `.claude` à `documents()`, sans `worktrees/`, avec un test négatif (AUD-DOC-15). Preuve : `node --test scripts/foundation/tests/negative.test.mjs`

## 2. État du projet

- [ ] 2.1 H-26 — Aligner `STATUS.md`, `backlog.md`, `integration.md` et les chapitres arc42 03, 05, 06 et 08 sur l'essai du 18 décembre 2026 (AUD-DOC-02). Dépend de : H-25. Corriger aussi l'écart UTF-16 annoncé pour les vecteurs : `EmbedUseCase` compte en points de code. Preuve : aucune occurrence de « sans essai avec Ollama » hors archives
- [ ] 2.2 H-26 — Remplacer les chiffres de tests de `STATUS.md` par ceux d'une exécution datée et liée (AUD-DOC-04). Dépend de : H-21. Preuve : lien du job
- [ ] 2.3 H-26 — Écrire l'état de M1 et de M2 dans les mêmes termes dans `README.md`, `STATUS.md` et `docs/ROADMAP.md` (AUD-DOC-10). Preuve : relecture des trois pages
- [ ] 2.4 H-26 — Retirer l'état de H-10 et de M2 d'`openspec/config.yaml`, au profit d'un renvoi, et corriger `openspec/changes/archive/2026-12-23-contrat-vectoriel/proposal.md` (AUD-DOC-07). Preuve : `verify --only=schema,changes`

## 3. Risques et qualité

- [ ] 3.1 H-26 — Donner un état et une preuve à chaque entrée du registre, clore D-03, expliquer D-04, remplacer les échéances passées, et reporter le tout dans `docs/architecture/arc42/11-risques-dette.md` (AUD-DOC-08). Dépend de : H-25. Preuve : `verify --only=links`
- [ ] 3.2 H-26 — **(manuelle, propriétaire)** Valider les risques clos ou acceptés (AUD-DOC-08). Dépend de : 3.1. Preuve : approbation de la PR
- [ ] 3.3 H-26 — Passer QS-04 et QS-08 à « Partiel », avec leurs preuves et leur reste indéterminé (AUD-DOC-09). Preuve : `docs/architecture/quality/scenarios.md`

## 4. Clôture

- [ ] 4.1 Mettre à jour l'en-tête de version de chaque page arc42 touchée. Preuve : diff
- [ ] 4.2 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

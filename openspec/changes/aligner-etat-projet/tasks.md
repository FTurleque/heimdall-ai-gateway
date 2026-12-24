# Tasks

## 1. Contrôle

- [ ] 1.1 H-26 — Ajouter `.claude` à `documents()`, sans `worktrees/`, avec un test négatif (AUD-DOC-15). Parties : Contrôles et CI. Fin : un lien cassé dans `.claude/` fait échouer le contrôle, le même lien corrigé passe. Preuve : `node --test scripts/foundation/tests/negative.test.mjs`

## 2. État du projet

- [ ] 2.1 H-26 — Aligner les chapitres arc42 03, 05, 06 et 08 sur l'essai du 18 décembre 2026 (AUD-DOC-02). Fin : aucune occurrence de « sans essai avec Ollama », « moteur simulé seulement » ni « Comportement avec un Ollama réel : `Non déterminé` » hors archives et hors de ce changement, et chaque chapitre cite le rapport. Preuve : recherche et `verify --only=links`
- [ ] 2.2 H-26 — Remplacer les chiffres de tests de `STATUS.md` par ceux d'une exécution datée et liée (AUD-DOC-04). Preuve : lien du job
- [ ] 2.3 H-26 — Écrire l'état de M1 et de M2 dans les mêmes termes dans `README.md`, `STATUS.md` et `docs/ROADMAP.md` (AUD-DOC-10). Preuve : relecture des trois pages
- [ ] 2.4 H-26 — Remplacer par un renvoi à `STATUS.md` l'état de H-10 et de H-12 recopié dans `.claude/rules/gouvernance.md`, et confirmer qu'`openspec/config.yaml` n'en porte aucun (AUD-DOC-07). Preuve : recherche dans les deux fichiers, `verify --only=schema,changes` et `node --test ".claude/hooks/tests/*.test.mjs"`

## 3. Risques et qualité

- [ ] 3.1 H-26 — Donner un état et une preuve à chaque entrée du registre, clore D-03, expliquer D-04, remplacer les échéances passées, et reporter le tout dans `docs/architecture/arc42/11-risques-dette.md` (AUD-DOC-08). Preuve : `verify --only=links`
- [ ] 3.2 H-26 — **(manuelle, propriétaire)** Valider les risques clos ou acceptés (AUD-DOC-08). Preuve : réponse du propriétaire, consignée dans `decisions` de `docs/project/sprints/campaigns/audit-s6.json`
- [ ] 3.3 H-26 — Passer QS-04 et QS-08 à « Partiel », avec leurs preuves et leur reste indéterminé (AUD-DOC-09). Preuve : `docs/architecture/quality/scenarios.md`

## 4. Clôture

- [ ] 4.1 H-26 — Mettre à jour l'en-tête de version de chaque page arc42 touchée. Preuve : diff
- [ ] 4.2 H-26 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/developer/controles.md` et `docs/architecture/risks/register.md`. Preuve : `verify --only=mermaid,links`
- [ ] 4.3 H-26 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

# Tasks

## 1. Corrections

- [x] 1.1 H-30 — Limiter l'état de QS-01 à ce que les relevés prouvent (constat 1). Preuve : même fait que R-05 → [QS-01](../../../../docs/architecture/quality/scenarios.md#qs-01), [R-05](../../../../docs/architecture/risks/register.md#r-05)
- [x] 1.2 H-30 — Écrire « Moyenne » l'exposition de R-09 dans le registre et dans arc42 11, et le classer avec les expositions moyennes (constat 2). Preuve : relecture des deux tableaux → [R-09](../../../../docs/architecture/risks/register.md#r-09), [arc42 11](../../../../docs/architecture/arc42/11-risques-dette.md)
- [x] 1.3 H-30 — Faire mener le lien « Architecture » de `docs/ROADMAP.md` au dossier arc42 (constat 3). Preuve : `verify --only=links` → conforme le 24 décembre 2026, [feuille de route](../../../../docs/ROADMAP.md)
- [x] 1.4 H-30 — Retirer l'état recopié de H-12 et compléter la porte d'archivage dans les deux consignes d'assistants (constat 4). Partie : Garde-fous des assistants. Preuve : recherche de « Seul le cadrage » et tests des hooks → aucune occurrence dans `.claude/`, 34 tests sur 34 le 24 décembre 2026
- [x] 1.5 H-30 — Publier dans `docs/project/STATUS.md` les chiffres d'une exécution de CI de `main` qui contient H-27 (constat 5). Preuve : [exécution du 24 décembre 2026 sur `d5115b6`](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908)

## 2. Clôture

- [x] 2.1 H-30 — Ajouter H-30 au backlog et mettre à jour les en-têtes de version des pages arc42 touchées. Preuve : pages mises à jour → [backlog](../../../../docs/etude/backlog.md)
- [x] 2.2 H-30 — Exécuter `scripts/foundation/verify`. Fin : sortie 0 → `node scripts/foundation/verify.mjs`, sortie 0, 13 contrôles, sous Windows le 24 décembre 2026

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

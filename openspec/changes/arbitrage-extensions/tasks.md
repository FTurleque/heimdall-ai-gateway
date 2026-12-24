# Tasks

## 1. Préalable

- [ ] 1.1 H-18 — Livrer H-13 et H-14. Preuve : tâches closes de `qualification-minos` et `qualification-jarvis`
- [ ] 1.2 H-18 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui ouvre M3. Preuve : statut et date dans `docs/architecture/adr/`

## 2. Évaluations

- [ ] 2.1 H-18 — Relever les tâches d'exploitation réelles et leur durée pour juger l'interface web. Preuve : rapport dans `docs/benchmarks/`
- [ ] 2.2 H-18 — Essayer la compression sur une copie de contextes NEXUS. Fin : références comparées avant et après. Preuve : rapport
- [ ] 2.3 H-18 — Essayer l'aide à la rédaction hors des contrôles de MORPHEUS. Fin : sa règle `no-llm-client-dependency` reste verte. Preuve : rapport

## 3. Décisions

- [ ] 3.1 H-18 — **(manuelle, propriétaire)** Statuer sur chaque extension. Fin : trois réponses datées. Preuve : ADR pour chaque extension retenue, refus consignés dans `docs/etude/integration.md`

## 4. Clôture

- [ ] 4.1 H-18 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : aucune ligne ajoutée, ce changement n'a pas d'exigence. Preuve : `verify --only=traceability`
- [ ] 4.2 H-18 — Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 4.3 H-18 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/etude/integration.md`. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-18 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

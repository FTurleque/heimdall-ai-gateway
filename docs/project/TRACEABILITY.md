# Matrice de traçabilité

Une ligne par exigence des changements OpenSpec ouverts. Contrôle : `verify --only=traceability`.

- **prouvé** : la preuve liée couvre tous les scénarios ; **partiel** : elle n'en couvre qu'une partie, ou seulement le prototype M0 ; **à faire** : aucune preuve.
- « — » : sans objet. Les exigences du banc (`gateway-evaluation`) ne dépendent d'aucune décision acceptée.
- Les exigences de `local-summary` visent M1. Les essais du prototype les éclairent sans les satisfaire.

| Capacité | Changement | Exigence | Scénario | arc42 | ADR | Tâche | Test | Preuve | Statut |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-01 — Corpus et paramètres figés | EVAL-01-S1, EVAL-01-S2 | 10 | — | H-01 | `corpus.test.mjs`, `runner.test.mjs` | [manifeste](../benchmarks/m0/manifest.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-02 — Manifeste anonymisé | EVAL-02-S1 | 8 | — | H-01 | `controls.test.mjs`, `verify --only=privacy` | [manifeste](../benchmarks/m0/manifest.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-03 — Simulateur déterministe | EVAL-03-S1, EVAL-03-S2 | 4 | — | H-02 | `simulator.test.mjs` | [test](../../benchmarks/tests/simulator.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-04 — Séparation des mesures | EVAL-04-S1 | 10 | ADR-0001 | H-02 | `stats.test.mjs` | [test](../../benchmarks/tests/stats.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-05 — Statistiques vérifiables | EVAL-05-S1, EVAL-05-S2 | 10 | ADR-0001 | H-02 | `stats.test.mjs` | [test](../../benchmarks/tests/stats.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-06 — Absence de contenu dans les sorties | EVAL-06-S1 | 8 | — | H-02 | `runner.test.mjs` | [test](../../benchmarks/tests/runner.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-07 — Arrêt et reprise par série | EVAL-07-S1 | 4 | — | H-02 | `runner.test.mjs` | [test](../../benchmarks/tests/runner.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-08 — Équivalence des demandes | EVAL-08-S1 | 5 | ADR-0001 | H-03 | `run controles` | [contrôles](../benchmarks/m0/controls.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-09 — Contrôles éliminatoires | EVAL-09-S1, EVAL-09-S2 | 4 | ADR-0001 | H-03 | `run controles`, `controls.test.mjs` | [contrôles](../benchmarks/m0/controls.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-10 — Classement conditionné aux preuves | EVAL-10-S1 | 10 | ADR-0001 | H-03 | `stats.test.mjs` | [rapport](../benchmarks/m0/rapport-m0.md) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-11 — Exécution locale et gratuite | EVAL-11-S1 | 7 | ADR-0002 | H-02, H-03 | `runner.test.mjs` | [test](../../benchmarks/tests/runner.test.mjs) | prouvé |
| `local-summary` | resume-local | Résumé local | T01 | 6 | ADR-0001, ADR-0003 | H-04, H-07 | `SummaryContractTest` | [contrôles du prototype](../benchmarks/m0/controls.json) | partiel |
| `local-summary` | resume-local | Autorisation | T02 | 8 | ADR-0002 | H-05 | `ClientPolicyTest`, `SummaryContractTest` | [contrôles du prototype](../benchmarks/m0/controls.json) | partiel |
| `local-summary` | resume-local | Validation | T03 | 5 | ADR-0003 | H-04 | `SummaryContractTest` | [contrôles du prototype](../benchmarks/m0/controls.json) | partiel |
| `local-summary` | resume-local | Admission | T04 | 6 | ADR-0001 | H-06 | `AdmissionGateTest`, `SummaryContractTest` | [contrôles du prototype](../benchmarks/m0/controls.json) | partiel |
| `local-summary` | resume-local | Indisponibilité | T05 | 6 | ADR-0002 | H-07, H-08 | `SummaryContractTest` | [contrôles du prototype](../benchmarks/m0/controls.json) | partiel |
| `local-summary` | resume-local | Confidentialité | T06 | 8 | ADR-0002 | H-05 | `SummaryContractTest` | [contrôles du prototype](../benchmarks/m0/controls.json) | partiel |
| `local-summary` | resume-local | Réversibilité | T10 | 7 | ADR-0003 | H-08, H-10 | — | — | à faire |

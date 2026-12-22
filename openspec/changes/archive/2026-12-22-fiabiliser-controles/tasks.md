# Tasks

## 1. Tests

- [x] 1.1 H-21 — Ajouter les quatre classes vectorielles à `targetTests` et un test qui échoue si une classe de test sans `@QuarkusTest` manque à la liste (AUD-TST-04). Fin : seuil de 75 % tenu sans être abaissé. Preuve : [`MutationScopeTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MutationScopeTest.java) ; `verify -Pmutation` du 22 décembre 2026 sous Windows, JDK 21.0.12.1 : 143 tests, 233 mutants détectés sur 252 (92 %)
- [x] 1.2 H-21 — Injecter l'identité dans `personalData` et essayer le seuil de longueur à part (AUD-TST-02). Fin : le test passe avec un nom d'hôte de deux caractères. Preuve : [`controls.test.mjs`](../../../../benchmarks/tests/controls.test.mjs)
- [x] 1.3 H-21 — Faire attendre la fin du fil par `ModelKeeper.close()` et retirer les deux attentes de `EnginePolicyTest` (AUD-TST-06). Preuve : [`ModelKeeperTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelKeeperTest.java), [`EnginePolicyTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EnginePolicyTest.java) ; 50 exécutions réussies sur 50 le 22 décembre 2026
- [x] 1.4 H-21 — Remplacer l'attente de 20 ms d'`AdmissionGateTest.awaitQueued` par l'observation de l'état du fil (AUD-TST-06). Preuve : [`AdmissionGateTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AdmissionGateTest.java) ; 50 exécutions réussies sur 50 le 22 décembre 2026

## 2. Chaîne de build

- [x] 2.1 H-21 — Ajouter le Maven wrapper avec `distributionSha256Sum` et l'utiliser dans les deux workflows (AUD-DEP-06). Preuve : [job « Prototype » de la PR 54](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51063220502/job/157664702035), 143 tests ; `planifie.yml` non exécuté : indéterminé
- [x] 2.2 H-21 — Figer les images de runner et le correctif du JDK dans `controles.yml` et `planifie.yml`, sans renommer un job (AUD-DEP-06). Preuve : [contrôles de la PR 54](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51063220502) ; `planifie.yml` non exécuté : indéterminé
- [x] 2.3 H-21 — Fixer Node 24 comme minimum dans `tools/foundation/package.json`, `docs/developer/README.md`, `docs/benchmarks/README.md` et `.claude/rules/ci-et-scripts.md` (AUD-DEP-06). Preuve : [`setup.mjs`](../../../../scripts/foundation/setup.mjs), `setup --check` conforme

## 3. Confidentialité

- [x] 3.1 H-21 — Retirer l'exclusion `skills/` de `privacy` et ajouter les formats `github_pat_` et `xox…-` (AUD-SEC-10). Preuve : [`verify.mjs`](../../../../scripts/foundation/verify.mjs), `verify --only=privacy`
- [x] 3.2 H-21 — Ajouter deux tests négatifs (chemin personnel dans un skill, jeton fictif) et un test de parité avec les motifs du hook (AUD-SEC-10). Preuve : [`negative.test.mjs`](../../../../scripts/foundation/tests/negative.test.mjs), 41 tests réussis

## 4. Clôture

- [x] 4.1 Reporter les versions figées et le périmètre de la mutation dans `docs/developer/controles.md`. Preuve : [contrôles](../../../../docs/developer/controles.md)
- [x] 4.2 Exécuter `scripts/foundation/verify`, les tests du banc et ceux des hooks. Fin : sortie 0. Preuve : [contrôles](../../../../docs/developer/controles.md), exécutés le 22 décembre 2026 sous Windows : `verify` conforme, banc 63 sur 63, hooks 19 sur 19

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

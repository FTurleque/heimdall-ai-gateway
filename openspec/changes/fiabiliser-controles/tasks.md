# Tasks

## 1. Tests

- [ ] 1.1 H-21 — Ajouter les quatre classes vectorielles à `targetTests` et un test qui échoue si une classe de test sans `@QuarkusTest` manque à la liste (AUD-TST-04). Fin : seuil de 75 % tenu sans être abaissé. Preuve : rapport de `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`
- [ ] 1.2 H-21 — Injecter l'identité dans `personalData` et essayer le seuil de longueur à part (AUD-TST-02). Fin : le test passe avec un nom d'hôte de deux caractères. Preuve : `node --test benchmarks/tests/controls.test.mjs`
- [ ] 1.3 H-21 — Faire attendre la fin du fil par `ModelKeeper.close()` et retirer les deux attentes de `EnginePolicyTest` (AUD-TST-06). Preuve : 50 exécutions réussies
- [ ] 1.4 H-21 — Remplacer l'attente de 20 ms d'`AdmissionGateTest.awaitQueued` par l'observation de l'état du fil (AUD-TST-06). Preuve : 50 exécutions réussies

## 2. Chaîne de build

- [ ] 2.1 H-21 — Ajouter le Maven wrapper avec `distributionSha256Sum` et l'utiliser dans les deux workflows (AUD-DEP-06). Preuve : job « Prototype »
- [ ] 2.2 H-21 — Figer les images de runner et le correctif du JDK dans `controles.yml` et `planifie.yml`, sans renommer un job (AUD-DEP-06). Preuve : contrôles de PR
- [ ] 2.3 H-21 — Fixer Node 24 comme minimum dans `tools/foundation/package.json`, `docs/developer/README.md`, `docs/benchmarks/README.md` et `.claude/rules/ci-et-scripts.md` (AUD-DEP-06). Preuve : `setup --check`

## 3. Confidentialité

- [ ] 3.1 H-21 — Retirer l'exclusion `skills/` de `privacy` et ajouter les formats `github_pat_` et `xox…-` (AUD-SEC-10). Preuve : `verify --only=privacy`
- [ ] 3.2 H-21 — Ajouter deux tests négatifs (chemin personnel dans un skill, jeton fictif) et un test de parité avec les motifs du hook (AUD-SEC-10). Preuve : `node --test scripts/foundation/tests/negative.test.mjs`

## 4. Clôture

- [ ] 4.1 Reporter les versions figées et le périmètre de la mutation dans `docs/developer/controles.md`. Preuve : page mise à jour
- [ ] 4.2 Exécuter `scripts/foundation/verify`, les tests du banc et ceux des hooks. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

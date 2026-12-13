# Tasks

## 1. H-01 — Inventaire et corpus

- [x] 1.1 H-01 — Créer 12 articles synthétiques annotés, les demandes invalides et le prompt (EVAL-01). Fin : contrôle de composition. Preuve : `benchmarks/tests/corpus.test.mjs`
- [x] 1.2 H-01 — Générer le manifeste anonymisé du poste et geler les empreintes (EVAL-01, EVAL-02). Preuve : `docs/benchmarks/m0/manifest.json`
- [x] 1.3 H-01 — Relever les licences des candidats et des poids. Preuve : `docs/benchmarks/m0/licences.md`

## 2. H-02 — Simulateur et banc

- [x] 2.1 H-02 — Écrire le simulateur (EVAL-03). Preuve : `benchmarks/tests/simulator.test.mjs`
- [x] 2.2 H-02 — Écrire statistiques et synthèse (EVAL-04, EVAL-05, EVAL-10). Preuve : `benchmarks/tests/stats.test.mjs`
- [x] 2.3 H-02 — Écrire le banc avec reprise, refus des cibles distantes et absence de contenu (EVAL-06, EVAL-07, EVAL-11). Preuve : `benchmarks/tests/runner.test.mjs`
- [x] 2.4 H-02 — Documenter les commandes PowerShell et Linux. Preuve : `docs/benchmarks/README.md`

## 3. H-03 — Arbitrage expérimental

- [x] 3.1 H-03 — Construire le prototype Quarkus minimal. Dépend de 2.1. Fin : `mvn verify` réussi. Preuve : `prototypes/quarkus-gateway/`
- [x] 3.2 H-03 — Installer LiteLLM et Portkey en versions épinglées et isolées. Preuve : `benchmarks/candidates/`
- [x] 3.3 H-03 — Exécuter les contrôles éliminatoires et l'équivalence des demandes (EVAL-08, EVAL-09). Preuve : `docs/benchmarks/m0/controls.json`
- [x] 3.4 H-03 — Exécuter la campagne simulée puis réelle (EVAL-04, EVAL-11). Preuve : `docs/benchmarks/m0/`
- [ ] 3.5 H-03 — Juger à l'aveugle les résumés et les inventions critiques **(manuelle)**. Preuve : grille signée par le relecteur. Sans objet tant qu'ARCH-001 garde Ollama direct ; non exécutée
- [x] 3.6 H-03 — Renseigner la grille et proposer une conclusion pour ARCH-001 (EVAL-10). Preuve : `docs/benchmarks/m0/rapport-m0.md`
- [x] 3.7 H-03 — Statuer sur ARCH-001 **(manuelle, propriétaire)**. Preuve : statut et date dans l'ADR

## 4. Clôture

- [x] 4.1 Mettre à jour `docs/project/TRACEABILITY.md` ; preuves manquantes nommées
- [x] 4.2 Reporter les informations durables dans `docs/benchmarks/README.md`
- [x] 4.3 Exécuter `scripts/foundation/verify` ; sortie 0

## Workflow follow-up

- Archiver après décision du propriétaire sur ARCH-001.

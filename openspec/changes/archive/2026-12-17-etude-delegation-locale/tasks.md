# Tasks

## 1. Préparer la campagne

- [x] 1.1 H-19 — Obtenir l'autorisation de l'étude et les seuils du propriétaire (DEL-02). Fin : seuils datés. Preuve : [manifeste de campagne](../../../../docs/benchmarks/h19/manifeste.json)
- [x] 1.2 H-19 — Écrire les missions synthétiques et leurs références (DEL-01, DEL-03). Fin : empreinte figée. Preuve : `node --test "benchmarks/tests/*.test.mjs"`, [`delegation.test.mjs`](../../../../benchmarks/tests/delegation.test.mjs)
- [x] 1.3 H-19 — Écrire l'adaptateur de mesure et ses refus (DEL-04). Fin : moteur non conforme refusé. Preuve : test `DEL-04-S1` de [`delegation.test.mjs`](../../../../benchmarks/tests/delegation.test.mjs)

## 2. Mesurer et conclure

- [x] 2.1 H-19 — Mesurer les chemins A, B et C (DEL-01, DEL-03, DEL-05). Dépend de : 1.1 à 1.3. Preuve : [rapport H-19](../../../../docs/benchmarks/h19/rapport.md)
- [x] 2.2 H-19 — Mesurer la charge mixte avec la passerelle (DEL-06). Dépend de : 2.1. Preuve : [charge mixte](../../../../docs/benchmarks/h19/charge-mixte.json)
- [x] 2.3 H-19 — Conclure : poursuite ou arrêt, selon les seuils. Fin : décision du propriétaire ; une poursuite ouvre un ADR. Preuve : arrêt retenu par le propriétaire le 2026-12-17, [rapport H-19](../../../../docs/benchmarks/h19/rapport.md)

## 3. Clôture

- [x] 3.1 Mettre à jour `docs/project/TRACEABILITY.md` ; chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md)
- [x] 3.2 Reporter les informations durables du design dans la page indiquée par `## Purpose`. Preuve : [banc, section H-19](../../../../docs/benchmarks/README.md#mesurer-la-délégation-locale-h-19)
- [x] 3.3 Exécuter `scripts/foundation/verify` ; sortie 0. Preuve : `node scripts/foundation/verify.mjs`, « Fondations conformes » le 2026-12-17

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

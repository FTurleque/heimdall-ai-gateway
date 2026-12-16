# Tasks

## 1. Préparer la campagne

- [ ] 1.1 H-19 — Obtenir l'autorisation de l'étude et les seuils du propriétaire (DEL-02). Fin : seuils datés. Preuve : manifeste de campagne
- [ ] 1.2 H-19 — Écrire les missions synthétiques et leurs références (DEL-01, DEL-03). Fin : empreinte figée. Preuve : `node --test "benchmarks/tests/*.test.mjs"`
- [ ] 1.3 H-19 — Écrire l'adaptateur de mesure et ses refus (DEL-04). Fin : moteur non conforme refusé. Preuve : test dédié

## 2. Mesurer et conclure

- [ ] 2.1 H-19 — Mesurer les chemins A, B et C (DEL-01, DEL-03, DEL-05). Dépend de : 1.1 à 1.3. Preuve : rapport dans `docs/benchmarks/`
- [ ] 2.2 H-19 — Mesurer la charge mixte avec la passerelle (DEL-06). Dépend de : 2.1. Preuve : rapport dans `docs/benchmarks/`
- [ ] 2.3 H-19 — Conclure : poursuite ou arrêt, selon les seuils. Fin : décision du propriétaire ; une poursuite ouvre un ADR

## 3. Clôture

- [ ] 3.1 Mettre à jour `docs/project/TRACEABILITY.md` ; chaque exigence a une ligne, les preuves manquantes sont nommées
- [ ] 3.2 Reporter les informations durables du design dans la page indiquée par `## Purpose`
- [ ] 3.3 Exécuter `scripts/foundation/verify` ; sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

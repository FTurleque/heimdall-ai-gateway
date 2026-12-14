# Tasks

## 1. Préalable

- [ ] 1.1 H-16 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui remplace ARCH-001. Fin : deux applications utilisent un même moteur, relevé à l'appui. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.2 H-16 — **(manuelle, propriétaire)** Statuer sur SEC-001. Preuve : statut et date dans l'ADR
- [ ] 1.3 H-16 — Proposer l'ADR de stockage des budgets. Fin : options comparées, décision du propriétaire. Preuve : ADR dans `docs/architecture/adr/`

## 2. Destination

- [ ] 2.1 H-16 — Ajouter les codes de refus au contrat. Dépend de : H-11 (`isolation-clients`). Preuve : `verify --only=openapi`
- [ ] 2.2 H-16 — Appliquer la politique à quatre éléments (DST-01, DST-02). Fin : T06 réussi. Preuve : tests de contrat
- [ ] 2.3 H-16 — Prouver l'absence de repli (DST-03). Preuve : test avec moteur arrêté et destinations observées

## 3. Budget

- [ ] 3.1 H-16 — Écrire le fournisseur simulé à coût connu. Preuve : `benchmarks/tests/`
- [ ] 3.2 H-16 — Réserver et régulariser (BUD-01, BUD-02). Fin : T09 réussi. Preuve : test concurrent et rapport PIT
- [ ] 3.3 H-16 — Conserver les réservations incertaines et survivre à un arrêt (BUD-03, BUD-04). Preuve : tests de reprise

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 Reporter les informations durables du design dans `docs/architecture/arc42/08-concepts-transverses.md`. Preuve : page mise à jour
- [ ] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

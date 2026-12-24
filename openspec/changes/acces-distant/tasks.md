# Tasks

## 1. Préalable

- [ ] 1.1 H-16 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui ouvre M3 et complète ARCH-003. Fin : l'ADR nomme le besoin démontré. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.2 H-16 — **(manuelle, propriétaire)** Statuer sur la partie M3 de SEC-001, seule encore proposée. Preuve : statut et date dans l'ADR
- [ ] 1.3 H-16 — Proposer l'ADR de stockage des budgets. Fin : options comparées, décision du propriétaire. Preuve : ADR dans `docs/architecture/adr/`
- [ ] 1.4 H-16 — Écrire les deltas `MODIFIED` de `local-summary` › Confidentialité et, si besoin, de `local-embeddings` › VEC-08. Dépend de : 1.1, 1.2. Fin : aucune exigence en vigueur ne contredit DST-01. Preuve : `verify --only=changes,traceability`

## 2. Destination

- [ ] 2.1 H-16 — Ajouter les codes de refus au contrat. Dépend de : H-11 (`isolation-clients`). Preuve : `verify --only=openapi`
- [ ] 2.2 H-16 — Appliquer la politique à quatre éléments (DST-01, DST-02). Parties : Identité et admission, Assemblage et configuration. Fin : T06 réussi, et une règle complète laisse partir exactement un appel. Preuve : tests de contrat
- [ ] 2.3 H-16 — Prouver l'absence de repli (DST-03). Fin : le même fournisseur simulé reçoit un appel pour une route distante autorisée. Preuve : test avec moteur arrêté et destinations observées

## 3. Budget

- [ ] 3.1 H-16 — Écrire le fournisseur simulé à coût connu. Preuve : `benchmarks/tests/`
- [ ] 3.2 H-16 — Réserver et régulariser (BUD-01, BUD-02). Fin : T09 réussi. Preuve : test concurrent, rapport PIT et `ArchitectureTest` étendu au nouveau paquet
- [ ] 3.3 H-16 — Conserver les réservations incertaines et survivre à un arrêt (BUD-03, BUD-04). Preuve : tests de reprise

## 4. Clôture

- [ ] 4.1 H-16 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 H-16 — Reporter les informations durables du design dans `docs/architecture/arc42/08-concepts-transverses.md`. Preuve : page mise à jour
- [ ] 4.3 H-16 — Reporter chaque ligne de « Vues du changement » à sa destination : arc42 05, 06 et 08, `docs/architecture/diagrams/remote-authorization.md`, `docs/architecture/diagrams/budget-reservation.md`. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-16 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

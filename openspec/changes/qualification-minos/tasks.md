# Tasks

## 1. Préalable

- [ ] 1.1 H-13 — Livrer H-11 et H-12. Fin : T07 et T08 réussis côté HEIMDALL. Preuve : tâches closes de `isolation-clients` et `contrat-vectoriel`
- [ ] 1.2 H-13 — Relever la signature de l'index pgvector et les destinations approuvées de MINOS, en lecture seule. Reprend les données « Non déterminé » de `docs/benchmarks/m2/releve-partage.md`. Preuve : tableau dans `docs/etude/integration.md`

## 2. Fournisseur, dans le dépôt MINOS

- [ ] 2.1 H-13 — Ajouter le fournisseur HEIMDALL, désactivé par défaut, avec contrôle de destination (MIN-03). Preuve : PR et tests dans MINOS
- [ ] 2.2 H-13 — Comparer les signatures avant lecture et écriture (MIN-01, MIN-02). Fin : T08 réussi. Preuve : tests dans MINOS

## 3. Qualification

- [ ] 3.1 H-13 — Comparer les dix premiers résultats sur copie. Fin : chaque écart est expliqué. Preuve : rapport dans `docs/benchmarks/`
- [ ] 3.2 H-13 — Restaurer la configuration initiale (MIN-04). Fin : T10 réussi. Preuve : même rapport

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

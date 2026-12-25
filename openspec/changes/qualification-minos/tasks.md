# Tasks

## 1. Préalable

- [ ] 1.1 H-13 — Livrer H-11 (H-12 est terminé). Fin : T07 réussi côté HEIMDALL ; T08 y est prouvé pour la signature seulement. Preuve : tâches closes d'`isolation-clients` et `openspec/changes/archive/2026-12-23-contrat-vectoriel/tasks.md`
- [ ] 1.2 H-13 — Relever la signature de l'index pgvector et les destinations approuvées de MINOS, en lecture seule. Reprend les données « Non déterminé » de `docs/benchmarks/m2/releve-partage.md`. Preuve : tableau dans `docs/etude/integration.md`
- [ ] 1.3 H-13 — **(manuelle, propriétaire)** Statuer sur DATA-001 et sur l'ADR qui ouvre ce travail. Preuve : statuts et dates dans `docs/architecture/adr/`
- [ ] 1.4 H-13 — Configurer la politique vectorielle et un client `vectors` dans le profil d'essai, et qualifier la version d'Ollama déployée. Dépend de : 1.3. Parties : Déploiement. Fin : `POST /v1/vectors` rend 200 et la signature attendue ; sans le droit, 403. Preuve : rapport dans `docs/benchmarks/`

## 2. Fournisseur, dans le dépôt MINOS

- [ ] 2.1 H-13 — Ajouter le fournisseur HEIMDALL, désactivé par défaut, avec contrôle de destination (MIN-03). Preuve : PR et tests dans MINOS
- [ ] 2.2 H-13 — Comparer les signatures avant lecture et écriture (MIN-01, MIN-02). Fin : T08 réussi, et une écriture réussie quand les signatures sont égales. Preuve : tests dans MINOS

## 3. Qualification

- [ ] 3.1 H-13 — Comparer les dix premiers résultats sur copie. Fin : chaque écart est expliqué. Preuve : rapport dans `docs/benchmarks/`
- [ ] 3.2 H-13 — Relever la charge de MINOS pendant la réindexation et des recherches sur copie : textes par lot, longueur des textes, lots par heure, attente en file, refus `BUSY` et `QUOTA_EXHAUSTED`. Compteurs et durées seulement, aucun texte. Dépend de : 3.1. Fin : la ligne MINOS de `docs/benchmarks/m2/releve-partage.md`, section 5, est renseignée ou reste « Non déterminé » avec sa raison ; la révision des valeurs 4 et 600 d'ARCH-008 et l'échéance de R-01 sont soumises au propriétaire. Preuve : relevé et rapport dans `docs/benchmarks/`
- [ ] 3.3 H-13 — Restaurer la configuration initiale (MIN-04). Fin : T10 réussi. Preuve : même rapport

## 4. Clôture

- [ ] 4.1 H-13 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 H-13 — Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 4.3 H-13 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/etude/integration.md`, `docs/architecture/diagrams/local-embeddings.md`, arc42 07, documentation de MINOS. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-13 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

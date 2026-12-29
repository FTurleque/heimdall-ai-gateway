# Tasks

## 1. Préalable

- [x] 1.1 H-13 — Constater que H-11 et H-12 sont terminés. Fin : T07 réussi côté HEIMDALL ; T08 y est prouvé pour la signature seulement. Preuve : `openspec/changes/archive/2026-12-25-isolation-clients/tasks.md` et `openspec/changes/archive/2026-12-23-contrat-vectoriel/tasks.md`. Constaté le 29 décembre 2026 : les deux changements sont archivés, toutes leurs tâches cochées ; T07 par `ClientIsolationContractTest`, signature de T08 par `VectorContractTest`, sur moteur simulé
- [ ] 1.2 H-13 — Relever la signature de l'index pgvector et les destinations approuvées de MINOS, en lecture seule. Reprend les données « Non déterminé » de `docs/benchmarks/m2/releve-partage.md`. Preuve : tableau dans `docs/etude/integration.md`
- [ ] 1.3 H-13 — **(manuelle, propriétaire)** Statuer sur DATA-001, proposé. ARCH-009 est accepté depuis le 25 décembre 2026. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.5 H-13 — **(manuelle, propriétaire)** Dans le dépôt de MINOS, statuer sur la décision qui révise BE-0089 : hôte approuvé du fournisseur HEIMDALL, jeton, réseau de sortie du conteneur, second fournisseur au sens d'ARCH-0042. Preuve : ADR accepté dans le dépôt de MINOS
- [ ] 1.4 H-13 — Configurer la politique vectorielle et un client `vectors` dans le profil d'essai, et qualifier la version d'Ollama déployée. Dépend de : 1.3. Parties : Déploiement. Fin : `POST /v1/vectors` rend 200 et la signature attendue ; sans le droit, 403. Preuve : rapport dans `docs/benchmarks/`

## 2. Fournisseur, dans le dépôt MINOS

- [ ] 2.1 H-13 — Ajouter le fournisseur HEIMDALL, désactivé par défaut, avec contrôle de destination (MIN-03). Preuve : PR et tests dans MINOS
- [ ] 2.2 H-13 — Comparer les signatures avant lecture et écriture (MIN-01, MIN-02). Fin : T08 réussi, et une écriture réussie quand les signatures sont égales. Preuve : tests dans MINOS
- [ ] 2.3 H-13 — Indexer par lots bornés et contrôler chaque réponse (MIN-05). Dépend de : 1.5. Fin : aucun lot au-delà de 32 textes ni de 262 144 octets ; une réponse incomplète fait échouer la passe. Preuve : tests dans MINOS
- [ ] 2.4 H-13 — Arrêter une passe refusée sans perdre l'index, et replier la recherche sur le lexical (MIN-06, MIN-07). Fin : un test par code 429 et 503, et un test de recherche avec passerelle simulée arrêtée. Preuve : tests dans MINOS

## 3. Qualification

- [ ] 3.1 H-13 — Comparer les dix premiers résultats sur copie. Fin : chaque écart est expliqué. Preuve : rapport dans `docs/benchmarks/`
- [ ] 3.2 H-13 — Relever la charge de MINOS pendant la réindexation et des recherches sur copie : textes par lot, longueur des textes, lots par heure, attente en file, refus `BUSY` et `QUOTA_EXHAUSTED`. Compteurs et durées seulement, aucun texte. Dépend de : 3.1. Fin : la ligne MINOS de `docs/benchmarks/m2/releve-partage.md`, section 5, est renseignée ou reste « Non déterminé » avec sa raison ; la révision des valeurs 4 et 600 d'ARCH-008 et l'échéance de R-01 sont soumises au propriétaire. Preuve : relevé et rapport dans `docs/benchmarks/`
- [ ] 3.3 H-13 — Restaurer la configuration initiale (MIN-04). Fin : T10 réussi. Preuve : même rapport
- [ ] 3.4 H-13 — Arrêter la passerelle, index prêt, et rejouer les requêtes de référence (MIN-06). Fin : T05 réussi. Preuve : même rapport

## 4. Clôture

- [ ] 4.1 H-13 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 H-13 — Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 4.3 H-13 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/etude/integration.md`, `docs/architecture/diagrams/local-embeddings.md`, arc42 07, documentation de MINOS. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-13 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

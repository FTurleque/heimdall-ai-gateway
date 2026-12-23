# Tasks

## 1. Préalable

- [x] 1.1 H-12 — **(manuelle, propriétaire)** Relever si deux applications utilisent un même moteur. Fin : relevé à l'appui, validé par le propriétaire. Preuve : [relevé de partage](../../../../docs/benchmarks/m2/releve-partage.md#7-clôture), validé le 23 décembre 2026 : aucun moteur partagé, partage visé à travers HEIMDALL
- [x] 1.2 H-12 — Comparer les vecteurs de deux versions d'Ollama, à modèle égal, sur le corpus synthétique. Fin : composition de la signature tranchée. Preuve : [rapport](../../../../docs/benchmarks/m2/signature-vectorielle.md)
- [x] 1.3 H-12 — **(manuelle, propriétaire)** Réviser DATA-001. Dépend de : 1.2. Preuve : [DATA-001](../../../../docs/architecture/adr/DATA-001-compatibilite-vectorielle.md), statut « Proposé » et date

## 2. Contrat

- [x] 2.1 H-12 — Décrire l'opération, la signature et les erreurs dans `docs/api/heimdall.yaml`, avec exemples valides et invalides (VEC-01 à VEC-05). Dépend de : H-04. Preuve : [contrat](../../../../docs/api/heimdall.yaml), [exemples](../../../../docs/api/exemples.json), `verify --only=openapi`

## 3. Réalisation

- [x] 3.1 H-12 — Étendre le moteur simulé aux vecteurs : vecteur manquant, valeur non finie, mauvaise dimension (VEC-02). Preuve : [tests du simulateur](../../../../benchmarks/tests/simulator.test.mjs) (VEC-01, VEC-02, VEC-04, manifeste et version, pannes)
- [x] 3.2 H-12 — Réaliser l'opération derrière l'admission existante (VEC-01, VEC-02, VEC-04, VEC-05). Preuve : [`VectorContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorContractTest.java), [`EmbedUseCaseTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbedUseCaseTest.java), [`VectorBatchTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorBatchTest.java), [`EmbeddingEnginePolicyTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbeddingEnginePolicyTest.java), sur moteur simulé seulement. Durée d'un lot maximal : non mesurée
- [x] 3.3 H-12 — Calculer la signature et la joindre à chaque réponse (VEC-03). Fin : T08 réussi. Preuve : `T08_twoManifestsOfTheSameDimensionGiveTwoSignatures` dans [`VectorContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorContractTest.java) (deux condensés de même dimension, deux `id`), [`VectorSignatureTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorSignatureTest.java). T08 sur deux modèles réels : non exécuté

## 4. Clôture

- [x] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), `verify --only=traceability`
- [x] 4.2 Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : [page mise à jour](../../../../docs/etude/integration.md#vecteurs--invariant-de-lecture-et-décriture)
- [x] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : [job Fondations (Windows) de la PR 38](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/50350261087/job/155325378310), [job Fondations (Linux)](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/50350261087/job/155325377748)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

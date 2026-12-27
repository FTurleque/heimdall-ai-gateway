# Tasks

## 1. Préalable

- [x] 1.1 H-44 — **(manuelle, propriétaire)** Statuer sur ARCH-015. Aucune tâche de code ne commence avant. Preuve : ARCH-015 accepté le 27 décembre 2026, l'[index des décisions](../../../../docs/architecture/arc42/09-decisions.md)
- [x] 1.2 H-44 — Vérifier sur un Ollama lancé par le banc que `POST /api/embed` avec une liste vide charge un modèle de vecteurs. Parties : Banc de mesure. Dépend de : 1.1. Fin : le modèle apparaît dans `/api/ps`, ou `EngineLoad` emploie un texte synthétique fixe. Preuve : [rapport H-44](../../../../docs/benchmarks/h44/rapport.md#chargement-sans-texte)

## 2. Chargement d'une demande

- [x] 2.1 H-44 — Ajouter `ModelLoad`, `ModelLoading` et `EngineLoad` (CHM-01). Parties : Moteur et disponibilité. Dépend de : 1.2. Fin : le contexte envoyé au chargement est celui de l'inférence ; cloud actif ou runtime non qualifié refusent le chargement. Preuve : [`ModelLoadingContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelLoadingContractTest.java), [`KeeperContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/KeeperContractTest.java), [`EnginePolicyTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EnginePolicyTest.java)
- [x] 2.2 H-44 — Ajouter `ModelLoads` et la place gardée par `Admission` (CHM-01, CHM-02). Parties : Moteur et disponibilité, Identité et admission. Dépend de : 2.1. Fin : CHM-01-S1 à S5 et CHM-02-S1 à S3 passent sur doublure, sans attente fixe ; la mutation qui oublie de rendre la place, ou qui interrompt le chargement, est détectée ; la classe de test figure dans `targetTests`. Preuve : [`ModelLoadsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelLoadsTest.java), [`ModelLoadingContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelLoadingContractTest.java), [`LoadDepartureContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/LoadDepartureContractTest.java), [`LoadTimeoutContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/LoadTimeoutContractTest.java) ; mutation du 27 décembre 2026, 578 mutants détruits sur 608
- [x] 2.3 H-44 — Appeler `ModelLoads` depuis le résumé, les vecteurs, la génération et son flux (CHM-01). Parties : Résumé, Vecteurs, Assemblage et configuration. Dépend de : 2.2. Fin : CHM-01-S1, S2 et S4 passent pour chaque opération ; un flux reçoit son refus avant le premier fragment (DLG-05). Preuve : [`ModelLoadingContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelLoadingContractTest.java)

## 3. Maintien et disponibilité

- [x] 3.1 H-44 — Faire prolonger sans recharger par `ModelKeeper`, sous la place active (CHM-03). Parties : Moteur et disponibilité. Dépend de : 2.1. Fin : CHM-03-S1 à S3 passent ; S1 est apparié à S2, qui prouve que la prolongation existe. Preuve : [`ModelKeeperTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelKeeperTest.java), [`KeeperContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/KeeperContractTest.java)
- [x] 3.2 H-44 — Rendre prêt un service dont le modèle est évincé (Disponibilité, OBS-04). Parties : Moteur et disponibilité. Dépend de : 3.1. Fin : RDY-01 à RDY-06 et OBS-04-S1 à S5 passent. Preuve : [`ModelKeeperTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelKeeperTest.java), [`AvailabilityTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AvailabilityTest.java), [`SummaryContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryContractTest.java)
- [x] 3.3 H-44 — Mettre à jour les descriptions de `/health/ready` et d'`OperationStates` dans `docs/api/heimdall.yaml`, selon la règle de version du contrat. Parties : Réception HTTP. Dépend de : 3.2. Preuve : [contrat](../../../../docs/api/heimdall.yaml), `verify --only=openapi,versions`

## 4. Documentation

- [x] 4.1 H-44 — Reporter chaque ligne de « Vues du changement » à sa destination, avec `docs/architecture/arc42/08-concepts-transverses.md`. Dépend de : 3.2. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : [composants et classes](../../../../docs/architecture/arc42/05-vue-blocs.md#chargement-des-modèles), [séquence](../../../../docs/architecture/arc42/06-vue-execution.md#charger-le-modèle-dune-demande), [états et activité](../../../../docs/architecture/diagrams/local-summary.md#activité--maintien-du-modèle)
- [x] 4.2 H-44 — Retirer de `docs/etude/exploitation.md` le chargement manuel des modèles, et décrire 504 puis 429 pendant un chargement. Dépend de : 5.1. Preuve : [exploitation](../../../../docs/etude/exploitation.md#clients-du-profil-de-référence)

## 5. Essai sur moteur réel

- [x] 5.1 H-44 — Rejouer les séries de H-33 (`node benchmarks/h33.mjs chargement`) sur la passerelle modifiée : premier accès, changements de modèle, charge commune et sonde. Parties : Banc de mesure. Dépend de : 3.2. Fin : demandes servies et sondes à 200 comparées au relevé de H-33 ; Alfred et les vecteurs finissent par répondre 200 sans chargement manuel, ou l'écart est publié ; la première lecture du disque, si elle n'est pas provoquée, reste indéterminée. Preuve : [rapport H-44](../../../../docs/benchmarks/h44/rapport.md)
- [x] 5.2 H-44 — Rejouer la recette du profil Compose. Dépend de : 3.2. Fin : mêmes statuts, ou écart expliqué ; non exécutée, elle est publiée indéterminée. Preuve : [rapport H-44](../../../../docs/benchmarks/h44/rapport.md#profil-compose)

## 6. Clôture

- [x] 6.1 H-44 — Mettre à jour R-15, R-16 et R-17 dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md`. Dépend de : 5.1. Preuve : [registre](../../../../docs/architecture/risks/register.md#r-15)
- [x] 6.2 H-44 — Mettre à jour `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Fin : chaque exigence a sa preuve ou la nomme manquante. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), `verify --only=traceability`
- [x] 6.3 H-44 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : [contrôles](../../../../docs/benchmarks/h44/rapport.md#contrôles)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

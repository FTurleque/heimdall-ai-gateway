# Tasks

## 1. Préalable

- [x] 1.1 H-37 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail, et confirmer que les compteurs s'écrivent sans dépendance nouvelle (design, D1). Preuve : [ARCH-010](../../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md), accepté par le propriétaire le 25 décembre 2026
- [x] 1.2 H-37 — Ajouter la partie « Mesures » à la carte des parties d'`openspec/config.yaml`. Preuve : `verify --only=schema,changes`. Réalisé : [carte des parties](../../../config.yaml), lignes « Moteur et disponibilité » et « Mesures » ; `verify --only=schema,changes` conforme le 25 décembre 2026

## 2. Contrat

- [x] 2.1 H-37 — Écrire `GET /v1/metrics`, l'en-tête `Retry-After` et le corps de `/health/ready` dans `docs/api/heimdall.yaml`, avec leurs exemples (OBS-03, OBS-04, OBS-05). Parties : Réception HTTP. Preuve : `verify --only=openapi`. Réalisé : [contrat](../../../../docs/api/heimdall.yaml), version 0.7.0, et [exemples](../../../../docs/api/exemples.json) ; `verify --only=openapi` conforme le 25 décembre 2026

## 3. Compteurs

- [x] 3.1 H-37 — Ajouter `RequestMetrics` à `application`, avec ses tests (OBS-01, OBS-02). Fin : OBS-01-S1 à S3 et OBS-02-S1, S2 passent sans moteur ; la classe de tests figure dans `targetTests` ; un test prouve qu'une demande n'est comptée qu'une fois. Preuve : tests nommés, `MutationScopeTest`, `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`. Réalisé : [`RequestMetricsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestMetricsTest.java), [`RequestIntakeTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/RequestIntakeTest.java) (OBS-01-S1 à S3), [`QueueCancellationTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/QueueCancellationTest.java) (OBS-01-S3 : départ d'une demande en file, compteur et ligne), [`MutationScopeTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MutationScopeTest.java) ; `mvn verify -Pmutation` le 25 décembre 2026 : 413 mutants détectés sur 429, aucun survivant dans `RequestMetrics`, `Admission`, `Availability` et `EmbedUseCase`
- [x] 3.2 H-37 — Signaler chaque issue depuis `RequestIntake` et les trois ressources (OBS-01, OBS-02). Parties : Réception HTTP. Dépend de : 3.1. Fin : un test de contrat compare, pour chaque issue de `RequestLogTest`, la ligne de journal et le compteur. Preuve : test nommé. Réalisé : [`RequestLogTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestLogTest.java) compare chaque ligne à son compteur pour les résumés et les vecteurs ; `OBS_01_countsEveryEndOfAGenerationAsItsLogLineTellsIt` de [`MetricsContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MetricsContractTest.java) pour les générations et leurs flux
- [x] 3.3 H-37 — Ajouter le droit `metrics` et `MetricsResource` (OBS-03). Parties : Identité et admission. Fin : OBS-03-S1, S2 et T06 passent ; une assertion positive prouve que les mesures lues ne sont pas vides. Preuve : test de contrat. Réalisé : [`MetricsContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MetricsContractTest.java) : `OBS_03_S1…`, `OBS_03_S2…`, `T06_showsNeitherATextNorATokenNorAnOutputNorAnIdentifier`

## 4. État et délai

- [x] 4.1 H-37 — Ajouter le corps d'état par opération à `HealthResource` (OBS-04). Parties : Moteur et disponibilité. Fin : OBS-04-S1 à S5 passent ; un test prouve que `/health/ready` garde les statuts que lisent le banc et la recette. Preuve : `SummaryContractTest`. Réalisé : [`SummaryContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryContractTest.java) (OBS-04-S2 à S5 et statuts), [`AvailabilityTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AvailabilityTest.java) (OBS-04-S1, S2, S4, S5)
- [x] 4.2 H-37 — Porter les secondes restantes dans le refus de quota et écrire `Retry-After` (OBS-05). Parties : Identité et admission. Fin : OBS-05-S1 à S3 passent sur horloge injectée ; la mutation qui supprime l'en-tête est détectée. Preuve : `ClientQuotaTest`, `ClientIsolationContractTest`. Réalisé : [`ClientQuotaTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientQuotaTest.java) (OBS-05-S1), [`RequestIntakeTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/RequestIntakeTest.java) (OBS-05-S2), [`ClientIsolationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java) (OBS-05-S2, S3). En-tête retiré à la main de `FailureResponses` le 25 décembre 2026 : six tests échouent dans ces deux dernières classes
- [x] 4.3 H-37 — Faire lire les compteurs par le banc de charge mixte et les comparer à ses propres mesures. Parties : Banc de mesure. Preuve : `node --test "benchmarks/tests/*.test.mjs"`, rapport dans `docs/benchmarks/`. Réalisé : [rapport H-37](../../../../docs/benchmarks/h37/rapport.md), moteur simulé et Ollama ; [`mesures.test.mjs`](../../../../benchmarks/tests/mesures.test.mjs)

## 5. Documentation des clients

- [x] 5.1 H-37 — Décrire l'usage de `Retry-After` et de l'état par opération dans `docs/etude/integration.md`, et le droit `metrics` dans `docs/etude/exploitation.md`. Preuve : `verify --only=links,configuration`. Réalisé : [intégration](../../../../docs/etude/integration.md#refus-passagers-et-état-des-opérations), [exploitation](../../../../docs/etude/exploitation.md#lire-les-compteurs) ; `verify --only=links,configuration` conforme le 25 décembre 2026
- [x] 5.2 H-37 — Cocher la case M2 « Mesurer délais, erreurs et consommation » de `docs/ROADMAP.md` avec sa preuve. Dépend de : 4.3. Preuve : lien vers le rapport. Réalisé : [feuille de route](../../../../docs/ROADMAP.md#m2--partager-le-service), [rapport H-37](../../../../docs/benchmarks/h37/rapport.md)

## 6. Clôture

- [x] 6.1 H-37 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`. Réalisé : [matrice](../../../../docs/project/TRACEABILITY.md), OBS-01 à OBS-05 ; `verify --only=traceability` conforme le 25 décembre 2026
- [x] 6.2 H-37 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/diagrams/service-observability.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`. Réalisé : [chapitre 5](../../../../docs/architecture/arc42/05-vue-blocs.md#mesures) 1.14.0, [vues des mesures](../../../../docs/architecture/diagrams/service-observability.md) ; `verify --only=mermaid,links` conforme le 25 décembre 2026
- [x] 6.3 H-37 — Mettre à jour `docs/architecture/arc42/08-concepts-transverses.md` et R-07 dans le registre des risques. Preuve : pages mises à jour. Réalisé : [chapitre 8](../../../../docs/architecture/arc42/08-concepts-transverses.md#88-observabilité) 1.15.0, [R-07](../../../../docs/architecture/risks/register.md#r-07)
- [x] 6.4 H-37 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Réalisé : sortie 0 le 25 décembre 2026 sur le poste, 13 contrôles conformes ; [contrôles](../../../../docs/developer/controles.md)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

# Tasks

## 1. Préalable

- [x] 1.1 H-37 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail, et confirmer que les compteurs s'écrivent sans dépendance nouvelle (design, D1). Preuve : [ARCH-010](../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md), accepté par le propriétaire le 25 décembre 2026
- [ ] 1.2 H-37 — Ajouter la partie « Mesures » à la carte des parties d'`openspec/config.yaml`. Preuve : `verify --only=schema,changes`

## 2. Contrat

- [ ] 2.1 H-37 — Écrire `GET /v1/metrics`, l'en-tête `Retry-After` et le corps de `/health/ready` dans `docs/api/heimdall.yaml`, avec leurs exemples (OBS-03, OBS-04, OBS-05). Parties : Réception HTTP. Preuve : `verify --only=openapi`

## 3. Compteurs

- [ ] 3.1 H-37 — Ajouter `RequestMetrics` à `application`, avec ses tests (OBS-01, OBS-02). Fin : OBS-01-S1 à S3 et OBS-02-S1, S2 passent sans moteur ; la classe de tests figure dans `targetTests` ; un test prouve qu'une demande n'est comptée qu'une fois. Preuve : tests nommés, `MutationScopeTest`, `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`
- [ ] 3.2 H-37 — Signaler chaque issue depuis `RequestIntake` et les trois ressources (OBS-01, OBS-02). Parties : Réception HTTP. Dépend de : 3.1. Fin : un test de contrat compare, pour chaque issue de `RequestLogTest`, la ligne de journal et le compteur. Preuve : test nommé
- [ ] 3.3 H-37 — Ajouter le droit `metrics` et `MetricsResource` (OBS-03). Parties : Identité et admission. Fin : OBS-03-S1, S2 et T06 passent ; une assertion positive prouve que les mesures lues ne sont pas vides. Preuve : test de contrat

## 4. État et délai

- [ ] 4.1 H-37 — Ajouter le corps d'état par opération à `HealthResource` (OBS-04). Parties : Moteur et disponibilité. Fin : OBS-04-S1 à S4 passent ; un test prouve que `/health/ready` garde les statuts que lisent la sonde du Compose et la recette. Preuve : `SummaryContractTest`
- [ ] 4.2 H-37 — Porter les secondes restantes dans le refus de quota et écrire `Retry-After` (OBS-05). Parties : Identité et admission. Fin : OBS-05-S1 à S3 passent sur horloge injectée ; la mutation qui supprime l'en-tête est détectée. Preuve : `ClientQuotaTest`, `ClientIsolationContractTest`
- [ ] 4.3 H-37 — Faire lire les compteurs par le banc de charge mixte et les comparer à ses propres mesures. Parties : Banc de mesure. Preuve : `node --test "benchmarks/tests/*.test.mjs"`, rapport dans `docs/benchmarks/`

## 5. Documentation des clients

- [ ] 5.1 H-37 — Décrire l'usage de `Retry-After` et de l'état par opération dans `docs/etude/integration.md`, et le droit `metrics` dans `docs/etude/exploitation.md`. Preuve : `verify --only=links,configuration`
- [ ] 5.2 H-37 — Cocher la case M2 « Mesurer délais, erreurs et consommation » de `docs/ROADMAP.md` avec sa preuve. Dépend de : 4.3. Preuve : lien vers le rapport

## 6. Clôture

- [ ] 6.1 H-37 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`
- [ ] 6.2 H-37 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/diagrams/service-observability.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 6.3 H-37 — Mettre à jour `docs/architecture/arc42/08-concepts-transverses.md` et R-07 dans le registre des risques. Preuve : pages mises à jour
- [ ] 6.4 H-37 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

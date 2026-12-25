# Tasks

## 1. Préalable

- [x] 1.1 H-11 — **(manuelle, propriétaire)** Accepter ARCH-008, qui ouvre H-11 et complète ARCH-003. Fin : l'ADR nomme le besoin et son relevé d'usage. Preuve : [ARCH-008](../../../../docs/architecture/adr/ARCH-008-isolation-des-applications.md), Accepté le 25 décembre 2026
- [x] 1.2 H-11 — Consigner dans `docs/benchmarks/m2/releve-partage.md` les valeurs fixées par ARCH-008 et leur source. Dépend de : 1.1. Fin : la charge non relevée reste « Non déterminé », attribuée à H-13 et à H-14. Preuve : [relevé, section 5](../../../../docs/benchmarks/m2/releve-partage.md#5-charge-attendue), 25 décembre 2026
- [x] 1.3 H-11 — Vérifier que les deltas `MODIFIED` de `local-summary` › Admission et de `local-embeddings` › VEC-09 portent ces valeurs, scénarios conservés. Dépend de : 1.2. Preuve : [Admission](specs/local-summary/spec.md) et [VEC-09](specs/local-embeddings/spec.md) ; `node scripts/foundation/verify.mjs --only=changes,traceability`, 25 décembre 2026 : 14 éléments en mode strict, 75 exigences

## 2. Réalisation

- [x] 2.1 H-11 — Ajouter le code `QUOTA_EXHAUSTED` au contrat et à ses exemples (ISO-04). Preuve : [contrat](../../../../docs/api/heimdall.yaml), [exemples](../../../../docs/api/exemples.json) ; `node scripts/foundation/verify.mjs --only=openapi`, 25 décembre 2026 : contrat et 64 exemples ; énumération comparée au code par [`rest/ContractBoundsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ContractBoundsTest.java)
- [x] 2.2 H-11 — Appliquer le quota par application avant l'attente (ISO-01). Parties : Identité et admission, Assemblage et configuration. Fin : T07 réussi, la seconde application servie, et aucune place prise par le refus. Preuve : [`ClientIsolationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java), [`ClientQuotaTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientQuotaTest.java), [`ClientIsolationTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationTest.java), [`rest/ClientSettingsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ClientSettingsTest.java) ; `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`, 25 décembre 2026, en local : 230 tests, aucun échec, SpotBugs sans alerte, 284 mutants détectés sur 303, aucun survivant dans `ClientQuota`
- [x] 2.3 H-11 — Remplacer la file commune par une file bornée par application, servie à tour de rôle (ISO-02, ISO-03). Parties : Identité et admission. Fin : `QueueCancellationTest` et `ModelKeeperTest` restent verts. Preuve : [`AdmissionGateTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AdmissionGateTest.java), [`QueueCancellationTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/QueueCancellationTest.java), [`ModelKeeperTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ModelKeeperTest.java) ; même exécution qu'en 2.2, aucun survivant dans `AdmissionGate`

## 3. Qualification

- [x] 3.1 H-11 — Mesurer une charge mixte avec le banc, sur moteur simulé et en boucle locale : un client saturant, un client occasionnel. Fin : le second est servi au tour suivant ; la mesure sur moteur réel est publiée comme indéterminée. Preuve : [rapport H-11](../../../../docs/benchmarks/h11/rapport.md), `node benchmarks/h11.mjs`, 25 décembre 2026 : 30 demandes sur 30 servies au tour suivant, aucun écart ; `node --test "benchmarks/tests/*.test.mjs"` : 116 sur 116

## 4. Clôture

- [x] 4.1 H-11 — Mettre à jour `docs/project/TRACEABILITY.md`, l'état de R-06 dans `docs/architecture/risks/register.md`, `docs/project/STATUS.md`, `docs/ROADMAP.md`, `docs/etude/backlog.md` et `docs/etude/integration.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), [R-06](../../../../docs/architecture/risks/register.md#r-06) ; `node scripts/foundation/verify.mjs --only=traceability`, 25 décembre 2026 : 75 exigences
- [x] 4.2 H-11 — Reporter les informations durables du design dans `docs/architecture/arc42/08-concepts-transverses.md`. Preuve : [chapitre 8.12](../../../../docs/architecture/arc42/08-concepts-transverses.md#812-concurrence), 25 décembre 2026
- [x] 4.3 H-11 — Reporter chaque ligne de « Vues du changement » à sa destination : arc42 05, 06 et 08, `docs/architecture/diagrams/local-summary.md`. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : [05](../../../../docs/architecture/arc42/05-vue-blocs.md), [06](../../../../docs/architecture/arc42/06-vue-execution.md#68-deux-applications-dont-une-sature), [08](../../../../docs/architecture/arc42/08-concepts-transverses.md#812-concurrence), [résumé local](../../../../docs/architecture/diagrams/local-summary.md) ; `node scripts/foundation/verify.mjs --only=mermaid,links`, 25 décembre 2026 : 114 diagrammes, aucun lien cassé
- [x] 4.4 H-11 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : [`verify.mjs`](../../../../scripts/foundation/verify.mjs), `node scripts/foundation/verify.mjs`, 25 décembre 2026 : 13 contrôles conformes, sortie 0 ; `archgate check` : 8 règles sur 8

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

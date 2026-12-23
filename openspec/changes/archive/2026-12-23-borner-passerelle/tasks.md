# Tasks

## 1. Préalable

- [x] 1.1 H-25 — Rédiger un nouvel ADR (préfixe ARCH) au statut « Proposé » : réévaluation d'ARCH-004 à deux opérations et cinq paquets (AUD-ARC-10). Preuve : [ARCH-007](../../../../docs/architecture/adr/ARCH-007-passerelle-a-deux-operations.md), [index](../../../../docs/architecture/arc42/09-decisions.md)
- [x] 1.2 H-25 — **(manuelle, propriétaire)** Accepter ou rejeter l'ADR de réévaluation (AUD-ARC-10). Dépend de : 1.1. Preuve : [ARCH-007](../../../../docs/architecture/adr/ARCH-007-passerelle-a-deux-operations.md), accepté le 23 décembre 2026 ; il remplace ARCH-004

## 2. Remaniement sans changement de comportement

- [x] 2.1 H-25 — Renommer `SummaryFailure` en `GatewayFailure` (AUD-ARC-04). Dépend de : 1.2 et H-21. Preuve : [`GatewayFailure`](../../../../prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/domain/GatewayFailure.java), `mvn -f prototypes/quarkus-gateway/pom.xml verify`
- [x] 2.2 H-25 — Factoriser la réception d'une demande et la lecture JSON bornée des deux ressources (AUD-ARC-05). Dépend de : 2.1. Fin : tests de contrat inchangés, mêmes lignes de journal. Preuve : [`RequestIntake`](../../../../prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/rest/RequestIntake.java), [`RequestLogTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestLogTest.java) écrit avant la factorisation, `mvn verify`
- [x] 2.3 H-25 — Comparer les bornes de `rest` à celles de `docs/api/heimdall.yaml` par un test (AUD-ARC-05). Dépend de : 2.2. Preuve : [`ContractBoundsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ContractBoundsTest.java), qui échoue sur une borne modifiée

## 3. Bornes de lecture

- [x] 3.1 H-25 — Abaisser la limite du serveur à 262 144 octets (ENT-01, AUD-SEC-11). Preuve : [`BodyLimitTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/BodyLimitTest.java), à la borne et au-delà
- [x] 3.2 H-25 — Mesurer la réception d'un lot maximal, puis fixer les délais de lecture et d'inactivité (ENT-02, AUD-SEC-11). Preuve : [`SlowClientTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SlowClientTest.java), [`LifecycleTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/LifecycleTest.java), [mesure](../../../../docs/benchmarks/h25/rapport.md)
- [x] 3.3 H-25 — Inscrire au registre des risques l'absence de limitation du débit, acceptée en boucle locale, et mettre à jour D-06 (AUD-SEC-11). Preuve : [R-14](../../../../docs/architecture/risks/register.md#r-14), [D-06](../../../../docs/architecture/risks/register.md#d-06)

## 4. Coût d'un lot vectoriel

- [x] 4.1 H-25 — Prouver le 504 sans position et la place rendue (VEC-06, AUD-PER-02). Preuve : [`EmbedUseCaseTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbedUseCaseTest.java), [`VectorContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorContractTest.java)
- [x] 4.2 H-25 — Décrire dans `docs/api/heimdall.yaml` le 504 pendant la recherche de position et les nouveaux seuils de 413 (VEC-06, ENT-01, AUD-PER-02). Preuve : [contrat](../../../../docs/api/heimdall.yaml), `verify --only=openapi`
- [x] 4.3 H-25 — Publier dans le contrat et `docs/etude/integration.md` le profil qualifié pour les vecteurs, avec un lien vers la décision du 18 décembre 2026 (AUD-PER-01). Preuve : [contrat](../../../../docs/api/heimdall.yaml), [guide d'intégration](../../../../docs/etude/integration.md#vecteurs--invariant-de-lecture-et-décriture)

## 5. Clôture

- [x] 5.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : ENT-01, ENT-02 et VEC-06 ont un statut et une preuve. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), `verify --only=traceability`
- [x] 5.2 Reporter les informations durables dans les chapitres arc42 05, 06 et 08. Preuve : [05](../../../../docs/architecture/arc42/05-vue-blocs.md), [06](../../../../docs/architecture/arc42/06-vue-execution.md), [08](../../../../docs/architecture/arc42/08-concepts-transverses.md), `verify --only=mermaid,links`
- [x] 5.3 Exécuter `scripts/foundation/verify` et `mvn verify -Pmutation`. Fin : sortie 0. Preuve : sortie 0 des deux commandes le 23 décembre 2026, 233 mutants détectés sur 252, configuration dans le [`pom.xml`](../../../../prototypes/quarkus-gateway/pom.xml)

## Workflow follow-up

- Archiver après `contrat-vectoriel`, revue et décision du propriétaire.

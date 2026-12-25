# Tasks

## 1. Préalable

- [x] 1.1 H-40 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail. Preuve : [ARCH-010](../../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md), accepté par le propriétaire le 25 décembre 2026

## 2. Domaine

- [x] 2.1 H-40 — Admettre deux condensés par application dans `ClientPolicy` et rendre le rang reconnu (JET-01, JET-03). Parties : Identité et admission. Fin : JET-01-S1, JET-01-S3 et JET-03-S1 à S3 passent sans moteur ; la comparaison reste en temps constant sur chaque condensé ; tout ce qui construit une `ClientPolicy` est mis à jour, `TestClients` et le banc compris ; la mutation qui supprime chaque refus est détectée. Preuve : [`ClientPolicyTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientPolicyTest.java) ; `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation` du 25 décembre 2026 : 377 mutants détectés sur 398, les 18 de `ClientPolicy` compris. Le banc ne construit aucune `ClientPolicy`

## 3. Configuration et journal

- [x] 3.1 H-40 — Lire `heimdall.clients.<alias>.next-token` dans `GatewayConfig` et `GatewayFactory` (JET-01, JET-03). Parties : Assemblage et configuration. Dépend de : 2.1. Fin : un doublon ou un jeton suivant irrésolu arrête le démarrage en nommant ses clés, sans écrire de jeton ; un cas passant prouve que le démarrage réussit avec des jetons distincts. Preuve : [`ClientSettingsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/ClientSettingsTest.java), [`NextTokenStartupTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/NextTokenStartupTest.java) (JET-03-S4)
- [x] 3.2 H-40 — Prouver le quota commun et le refus d'un jeton retiré (JET-01, JET-02). Dépend de : 3.1. Fin : JET-01-S2, JET-02-S1 et S2 passent sur moteur simulé ; le moteur simulé prouve qu'aucun appel n'est reçu pour le jeton retiré. Preuve : [`ClientIsolationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java) (JET-01-S2), [`TokenRotationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/TokenRotationContractTest.java) (JET-02-S1 et S2)
- [x] 3.3 H-40 — Écrire le rang du jeton dans la ligne de journal (JET-04). Parties : Réception HTTP. Fin : JET-04-S1 et T06 passent. Preuve : [`RequestLogTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/RequestLogTest.java) (JET-04-S1), [`TokenRotationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/TokenRotationContractTest.java) (T06)

## 4. Documentation

- [x] 4.1 H-40 — Écrire la procédure de remplacement dans `docs/etude/exploitation.md`, avec la clé et les trois temps. Parties : Déploiement. Preuve : [exploitation](../../../../docs/etude/exploitation.md#remplacer-le-jeton-dune-application), `verify --only=configuration,links,mermaid` conforme
- [x] 4.2 H-40 — Rejouer la procédure sur le poste, avec une application d'essai. Fin : aucun 401 n'est relevé pendant le remplacement. Preuve : [rapport H-40](../../../../docs/benchmarks/h40/rapport.md), moteur simulé, application d'essai : aucun 401 pendant le remplacement

## 5. Clôture

- [x] 5.1 H-40 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), `verify --only=traceability` conforme
- [x] 5.2 H-40 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/etude/exploitation.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : [chapitre 5](../../../../docs/architecture/arc42/05-vue-blocs.md), version 1.13.1, et [exploitation](../../../../docs/etude/exploitation.md#remplacer-le-jeton-dune-application) ; `verify --only=mermaid,links` conforme
- [x] 5.3 H-40 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : exécution locale du 25 décembre 2026, sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

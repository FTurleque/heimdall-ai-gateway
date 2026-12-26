# Tasks

## 1. Préalable

- [x] 1.1 H-38 — Rédiger l'ADR qui fixe la règle de version et le module du client, en regard d'ARCH-007. Parties : Contrôles et CI. Preuve : [ARCH-012](../../../../docs/architecture/adr/ARCH-012-version-et-client-de-reference.md)
- [x] 1.2 H-38 — **(manuelle, propriétaire)** Statuer sur cet ADR et sur l'ADR qui ouvre ce travail. Preuve : [ARCH-010](../../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md) et [ARCH-012](../../../../docs/architecture/adr/ARCH-012-version-et-client-de-reference.md), acceptés par le propriétaire le 25 décembre 2026
- [x] 1.3 H-38 — Ajouter la partie « Client de référence » à la carte des parties d'`openspec/config.yaml`. Preuve : `verify --only=schema,changes`, [carte des parties](../../../../openspec/config.yaml)

## 2. Version unique

- [x] 2.1 H-38 — Ajouter le contrôle `versions` à `scripts/foundation/verify.mjs`, avec ses tests négatifs (REL-01). Parties : Contrôles et CI. Fin : REL-01-S1 à S4 passent ; le défaut volontaire de REL-01-S2 fait échouer le contrôle. Preuve : [tests négatifs](../../../../scripts/foundation/tests/negative.test.mjs), `node --test scripts/foundation/tests/negative.test.mjs`
- [x] 2.2 H-38 — Aligner la version du `pom.xml` sur celle du contrat et renommer l'artefact (REL-01). Dépend de : 2.1. Fin : `verify --only=versions` réussit ; le chemin du jar garde une seule définition dans le banc. Preuve : [pom.xml](../../../../prototypes/quarkus-gateway/pom.xml), `mvn -f prototypes/quarkus-gateway/pom.xml verify`, `node --test "benchmarks/tests/*.test.mjs"`
- [x] 2.3 H-38 — Décrire la règle de version dans `docs/developer/versions.md` et `docs/developer/controles.md`. Preuve : [règle de version](../../../../docs/developer/versions.md#règle-de-version), `verify --only=links`

## 3. Client de référence

- [x] 3.1 H-38 — Créer le module du client sous `prototypes/java-client/` : `HeimdallClient`, refus typés, issue inconnue (REL-03). Parties : Client de référence. Dépend de : 1.2. Fin : REL-03-S1 à S3 passent contre le serveur d'essai ; une assertion positive compte les exemples lus par opération ; une assertion prouve qu'une seule demande est reçue. Preuve : [ContractExamplesTest](../../../../prototypes/java-client/src/test/java/io/heimdall/client/ContractExamplesTest.java), 33 exemples servis et 6 opérations comptées, [SingleRequestTest](../../../../prototypes/java-client/src/test/java/io/heimdall/client/SingleRequestTest.java), [StreamTest](../../../../prototypes/java-client/src/test/java/io/heimdall/client/StreamTest.java), `mvn -f prototypes/java-client/pom.xml verify`
- [x] 3.2 H-38 — Ajouter la garde de signature (REL-04). Dépend de : 3.1. Fin : REL-04-S1 à S3 passent ; la mutation qui supprime la comparaison est détectée. Preuve : [VectorSpaceTest](../../../../prototypes/java-client/src/test/java/io/heimdall/client/VectorSpaceTest.java), `mvn -f prototypes/java-client/pom.xml verify -Pmutation` : 218 mutants détectés sur 220, ceux de la comparaison compris
- [x] 3.3 H-38 — Ajouter le module au job « Prototype », à la mutation et à Dependabot, sans renommer de job. Parties : Contrôles et CI. Fin : les sept contrôles obligatoires gardent leur nom ; les commandes ajoutées réussissent sur le poste. Preuve : [controles.yml](../../../../.github/workflows/controles.yml), noms des sept jobs inchangés, `mvn verify` et `mvn verify -Pmutation` du module ; l'exécution en CI se constate sur la pull request
- [x] 3.4 H-38 — Décrire dans `docs/etude/integration.md` comment une application reprend le client, et comment elle revient à son adaptateur. Preuve : [reprendre le client Java](../../../../docs/etude/integration.md#reprendre-le-client-java), `verify --only=links`
- [x] 3.5 H-38 — Ouvrir `docs/etude/integration.md` par un parcours d'intégrateur : obtenir un jeton, faire déclarer un usage, appeler, traiter les refus, revenir en arrière, avec un renvoi vers `docs/etude/exploitation.md` et le contrat pour chaque étape. Fin : aucune règle n'est écrite deux fois ; le parcours renvoie aux sections existantes. Preuve : [parcours d'intégrateur](../../../../docs/etude/integration.md#parcours-dintégrateur), `verify --only=links,configuration`

## 4. Moteur simulé pour les applications

- [x] 4.1 H-38 — Documenter le lancement du moteur simulé du banc et de la passerelle devant lui, pour qu'une application essaie son adaptateur sans GPU. Parties : Banc de mesure. Fin : la procédure est rejouée sur le poste. Preuve : [procédure et relevé](../../../../docs/benchmarks/essai-application.md), 9 essais du client contre la passerelle

## 5. Clôture

- [x] 5.1 H-38 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), `verify --only=traceability`
- [x] 5.2 H-38 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/developer/versions.md`. Preuve : [versions.md](../../../../docs/developer/versions.md), `verify --only=mermaid,links`
- [x] 5.3 H-38 — Mettre à jour arc42 §5 et §8 pour le second module, si l'ADR est accepté. Fin : version et date des en-têtes incrémentées. Preuve : [§4](../../../../docs/architecture/arc42/04-strategie-solution.md), [§5](../../../../docs/architecture/arc42/05-vue-blocs.md), [§8](../../../../docs/architecture/arc42/08-concepts-transverses.md)
- [x] 5.4 H-38 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : `node scripts/foundation/verify.mjs`, le 26 décembre 2026

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

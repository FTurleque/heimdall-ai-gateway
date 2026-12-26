# Tasks

## 1. Préalable

- [x] 1.1 H-38 — Rédiger l'ADR qui fixe la règle de version et le module du client, en regard d'ARCH-007. Parties : Contrôles et CI. Preuve : [ARCH-012](../../../docs/architecture/adr/ARCH-012-version-et-client-de-reference.md)
- [x] 1.2 H-38 — **(manuelle, propriétaire)** Statuer sur cet ADR et sur l'ADR qui ouvre ce travail. Preuve : [ARCH-010](../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md) et [ARCH-012](../../../docs/architecture/adr/ARCH-012-version-et-client-de-reference.md), acceptés par le propriétaire le 25 décembre 2026
- [ ] 1.3 H-38 — Ajouter la partie « Client de référence » à la carte des parties d'`openspec/config.yaml`. Preuve : `verify --only=schema,changes`

## 2. Version unique

- [ ] 2.1 H-38 — Ajouter le contrôle `versions` à `scripts/foundation/verify.mjs`, avec ses tests négatifs (REL-01). Parties : Contrôles et CI. Fin : REL-01-S1 à S4 passent ; le défaut volontaire de REL-01-S2 fait échouer le contrôle. Preuve : `node --test scripts/foundation/tests/negative.test.mjs`
- [ ] 2.2 H-38 — Aligner la version du `pom.xml` sur celle du contrat et renommer l'artefact (REL-01). Dépend de : 2.1. Fin : `verify --only=versions` réussit ; le chemin du jar garde une seule définition dans le banc. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify`, `node --test "benchmarks/tests/*.test.mjs"`
- [ ] 2.3 H-38 — Décrire la règle de version dans `docs/developer/versions.md` et `docs/developer/controles.md`. Preuve : `verify --only=links`

## 3. Client de référence

- [ ] 3.1 H-38 — Créer le module du client sous `prototypes/java-client/` : `HeimdallClient`, refus typés, issue inconnue (REL-03). Parties : Client de référence. Dépend de : 1.2. Fin : REL-03-S1 à S3 passent contre le serveur d'essai ; une assertion positive compte les exemples lus par opération ; une assertion prouve qu'une seule demande est reçue. Preuve : tests du client, `mvn verify`
- [ ] 3.2 H-38 — Ajouter la garde de signature (REL-04). Dépend de : 3.1. Fin : REL-04-S1 à S3 passent ; la mutation qui supprime la comparaison est détectée. Preuve : tests du client, rapport de mutation
- [ ] 3.3 H-38 — Ajouter le module au job « Prototype », à la mutation et à Dependabot, sans renommer de job. Parties : Contrôles et CI. Fin : les sept contrôles obligatoires gardent leur nom ; les commandes ajoutées réussissent sur le poste. Preuve : `mvn verify` du module, noms des jobs de `controles.yml`
- [ ] 3.4 H-38 — Décrire dans `docs/etude/integration.md` comment une application reprend le client, et comment elle revient à son adaptateur. Preuve : `verify --only=links`
- [ ] 3.5 H-38 — Ouvrir `docs/etude/integration.md` par un parcours d'intégrateur : obtenir un jeton, faire déclarer un usage, appeler, traiter les refus, revenir en arrière, avec un renvoi vers `docs/etude/exploitation.md` et le contrat pour chaque étape. Fin : aucune règle n'est écrite deux fois ; le parcours renvoie aux sections existantes. Preuve : `verify --only=links,configuration`

## 4. Moteur simulé pour les applications

- [ ] 4.1 H-38 — Documenter le lancement du moteur simulé du banc et de la passerelle devant lui, pour qu'une application essaie son adaptateur sans GPU. Parties : Banc de mesure. Fin : la procédure est rejouée sur le poste. Preuve : page de `docs/benchmarks/` et sortie du banc

## 5. Clôture

- [ ] 5.1 H-38 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`
- [ ] 5.2 H-38 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/developer/versions.md`. Preuve : `verify --only=mermaid,links`
- [ ] 5.3 H-38 — Mettre à jour arc42 §5 et §8 pour le second module, si l'ADR est accepté. Fin : version et date des en-têtes incrémentées. Preuve : pages mises à jour
- [ ] 5.4 H-38 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

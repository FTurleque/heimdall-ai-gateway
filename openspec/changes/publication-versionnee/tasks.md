# Tasks

## 1. Préalable

- [ ] 1.1 H-38 — Rédiger au statut proposé l'ADR qui fixe la règle de version et admet un second module Maven, en réévaluant ARCH-007. Parties : Contrôles et CI. Preuve : `verify --only=registry,rules`
- [ ] 1.2 H-38 — **(manuelle, propriétaire)** Statuer sur cet ADR, sur l'ADR qui ouvre ce travail et sur le registre d'images (design, première [Question]). Preuve : statuts et dates dans `docs/architecture/adr/`
- [ ] 1.3 H-38 — Ajouter la partie « Client de référence » à la carte des parties d'`openspec/config.yaml`. Preuve : `verify --only=schema,changes`

## 2. Version unique

- [ ] 2.1 H-38 — Ajouter le contrôle `versions` à `scripts/foundation/verify.mjs`, avec ses tests négatifs (REL-01). Parties : Contrôles et CI. Fin : REL-01-S1 à S3 passent ; le défaut volontaire de REL-01-S2 fait échouer le contrôle. Preuve : `node --test scripts/foundation/tests/negative.test.mjs`
- [ ] 2.2 H-38 — Aligner la version du `pom.xml` sur celle du contrat et renommer l'artefact (REL-01). Dépend de : 2.1. Fin : `verify --only=versions` réussit ; le chemin du jar garde une seule définition dans le banc. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify`, `node --test "benchmarks/tests/*.test.mjs"`
- [ ] 2.3 H-38 — Décrire la règle de version dans `docs/developer/versions.md` et `docs/developer/controles.md`. Preuve : `verify --only=links`

## 3. Publication

- [ ] 3.1 H-38 — Écrire `.github/workflows/publication.yml`, actions désignées par empreinte (REL-02). Parties : Contrôles et CI, Déploiement. Dépend de : 1.2, 2.2. Fin : `verify --only=images` et le contrôle des actions figées passent. Preuve : `scripts/foundation/verify`
- [ ] 3.2 H-38 — Essayer le workflow sur une branche dédiée : étiquette conforme, étiquette fausse, commit sans contrôles (REL-02). Fin : REL-02-S1 à S3 sont observés et consignés ; la préversion d'essai est supprimée. Preuve : liens vers les trois exécutions dans `docs/developer/controles.md`
- [ ] 3.3 H-38 — **(manuelle, propriétaire)** Pousser la première étiquette de version. Preuve : version publiée et empreintes
- [ ] 3.4 H-38 — Décrire dans `docs/etude/exploitation.md` comment désigner une version par son empreinte dans le Compose. Parties : Déploiement. Preuve : `verify --only=links,configuration`

## 4. Client de référence

- [ ] 4.1 H-38 — Créer le module du client : `HeimdallClient`, refus typés, issue inconnue (REL-03). Parties : Client de référence. Dépend de : 1.2. Fin : REL-03-S1 à S3 passent contre le serveur d'essai ; une assertion positive compte les exemples lus par opération ; une assertion prouve qu'une seule demande est reçue. Preuve : tests du client, `mvn verify`
- [ ] 4.2 H-38 — Ajouter la garde de signature (REL-04). Dépend de : 4.1. Fin : REL-04-S1 à S3 passent ; la mutation qui supprime la comparaison est détectée. Preuve : tests du client, rapport de mutation
- [ ] 4.3 H-38 — Ajouter le module au job « Prototype » et à la mutation, sans renommer de job. Parties : Contrôles et CI. Fin : les sept contrôles obligatoires gardent leur nom. Preuve : exécution de `controles.yml`
- [ ] 4.4 H-38 — Décrire dans `docs/etude/integration.md` comment une application reprend le client, et comment elle revient à son adaptateur. Preuve : `verify --only=links`
- [ ] 4.5 H-38 — Ouvrir `docs/etude/integration.md` par un parcours d'intégrateur : obtenir un jeton, faire déclarer un usage, appeler, traiter les refus, revenir en arrière, avec un renvoi vers `docs/etude/exploitation.md` et le contrat pour chaque étape. Fin : aucune règle n'est écrite deux fois ; le parcours renvoie aux sections existantes. Preuve : `verify --only=links,configuration`

## 5. Moteur simulé pour les applications

- [ ] 5.1 H-38 — Documenter le lancement du moteur simulé du banc et de la passerelle devant lui, pour qu'une application essaie son adaptateur sans GPU. Parties : Banc de mesure. Fin : la procédure est rejouée sur le poste. Preuve : page de `docs/benchmarks/` et sortie du banc

## 6. Clôture

- [ ] 6.1 H-38 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`
- [ ] 6.2 H-38 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/developer/versions.md` et `docs/developer/controles.md`. Preuve : `verify --only=mermaid,links`
- [ ] 6.3 H-38 — Mettre à jour arc42 §5 et §8 pour le second module, si l'ADR est accepté. Fin : version et date des en-têtes incrémentées. Preuve : pages mises à jour
- [ ] 6.4 H-38 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

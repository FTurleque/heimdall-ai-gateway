# Tasks

## 1. Préalable

- [ ] 1.1 H-35 — Rédiger au statut proposé l'ADR qui étend les champs lus d'ARCH-006 au statut, au condensé et à la version minimale. Parties : Profils et instruction. Fin : l'ADR figure au registre avec le statut proposé. Preuve : `verify --only=registry,rules`
- [ ] 1.2 H-35 — **(manuelle, propriétaire)** Accepter ou refuser cet ADR, et l'ADR qui ouvre ce travail. Preuve : statuts et dates dans `docs/architecture/adr/`
- [ ] 1.3 H-35 — **(manuelle, propriétaire)** Fusionner dans `main` de `FTurleque/jarvis-watchtower` la branche qui porte le schéma et le jeu de contrat. Fin : le commit d'origine de la copie du jeu est sur `main`. Preuve : identifiant du commit

## 2. Lecture et statut

- [ ] 2.1 H-35 — Étendre `ManifestReader` et `ModelProfile` : statut, condensé déclaré, version minimale (PID-01, PID-02, PID-03). Parties : Profils et instruction. Fin : chaque champ mal formé est refusé avec son nom ; tout ce qui construit un `ModelProfile` est mis à jour, tests et banc compris ; la mutation qui supprime chaque refus est détectée. Preuve : `ManifestReaderTest`, `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`
- [ ] 2.2 H-35 — Refuser au démarrage un statut non admis et une liste qui admet `design` ou `retired`, pour le résumé et pour chaque usage (PID-01). Parties : Assemblage et configuration. Dépend de : 2.1. Fin : PID-01-S1 à S4 passent ; un cas passant prouve que le démarrage réussit avec la même configuration et un statut admis. Preuve : test de même nature que `GenerationStartupTest` et `GenerationSettingsTest`
- [ ] 2.3 H-35 — Décrire la clé des statuts admis dans `docs/etude/exploitation.md`. Parties : Déploiement. Preuve : `verify --only=configuration,links`

## 3. Identité du runtime

- [ ] 3.1 H-35 — Garder le profil dans `GenerationRoute`, lire le condensé du runtime et la version du moteur dans `OllamaAdapter`, les comparer (PID-02, PID-03). Parties : Moteur et disponibilité. Dépend de : 2.1. Fin : PID-02-S1 à S4 et PID-03-S1 à S3 passent sur moteur simulé ; le moteur simulé prouve qu'aucune inférence n'est reçue, et un cas passant prouve qu'il en reçoit. Preuve : `GenerationContractTest`, `SummaryContractTest`, `FakeEngine` étendu
- [ ] 3.2 H-35 — Étendre le moteur simulé du banc au condensé d'un runtime. Parties : Banc de mesure. Preuve : `node --test "benchmarks/tests/*.test.mjs"`

## 4. Jeu de contrat et profil nommé

- [ ] 4.1 H-35 — Copier le jeu de contrat de Watchtower sous `prototypes/quarkus-gateway/src/test/resources/contract/`, avec le commit d'origine (PID-04). Dépend de : 1.3. Fin : `verify --only=privacy,eol` passe sur la copie. Preuve : fichier de commit
- [ ] 4.2 H-35 — Exécuter chaque cas `common` dans un test paramétré (PID-04). Fin : PID-04-S1 et PID-04-S3 passent ; le défaut volontaire de PID-04-S2 fait échouer le contrôle et son résultat est consigné ; la classe de tests figure dans `targetTests`. Preuve : test nommé, `MutationScopeTest`, rapport du défaut volontaire dans `docs/benchmarks/`
- [ ] 4.3 H-35 — Ajouter l'en-tête `Heimdall-Profile` au contrat, aux exemples et aux deux ressources, et le profil à la ligne de journal d'une génération (PID-05). Parties : Réception HTTP. Fin : PID-05-S1 à S3 passent. Preuve : `GenerationContractTest`, `RequestLogTest`, `verify --only=openapi`

## 5. Essai sur moteur réel

- [ ] 5.1 H-35 — Servir une génération par une route vers le manifeste d'Alfred `0.1.1`, avec le runtime `jarvis-alfred:0.1.1` construit sur le poste. Relever le condensé lu, le corps envoyé, le `done_reason` de l'échauffement du résumé sur ce profil et la plus grande entrée acceptée. Dépend de : 3.1. Fin : R-12 est clos ou sa cause est établie ; l'indéterminé d'ARCH-005 sur le runtime réel est levé ou maintenu avec sa raison. Preuve : rapport dans `docs/benchmarks/`, sans texte ni instruction
- [ ] 5.2 H-35 — **(manuelle, propriétaire)** Valider le rapport de 5.1. Preuve : décision datée dans le rapport

## 6. Clôture

- [ ] 6.1 H-35 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence PID a sa preuve ou sa preuve manquante nommée. Preuve : `verify --only=traceability`
- [ ] 6.2 H-35 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/diagrams/prompt-strategy.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 6.3 H-35 — Mettre à jour `docs/architecture/arc42/08-concepts-transverses.md`, `docs/etude/integration.md` et R-12 dans le registre des risques. Preuve : pages mises à jour
- [ ] 6.4 H-35 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

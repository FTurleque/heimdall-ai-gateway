# Tasks

## 1. Contexte et matrice

- [ ] 1.1 H-45 — Compléter `openspec/config.yaml` : partie Génération (`rest`, `application`, `domain`), vues arc42 §6.9 et §6.10 et `docs/architecture/diagrams/local-generation.md`, capacités non citées, « résumé, vecteurs, génération », « les autres opérations » (AUD-DOC-22). Parties : Contrôles et CI. Fin : chaque dossier de `openspec/specs/` est cité, les règles restent lues. Preuve : `openspec instructions design --change <nom> --json` contient la partie Génération
- [ ] 1.2 H-45 — Refuser dans `traceability` un test nommé absent, une forme inconnue et une capacité non citée (AUD-TST-14). Parties : Contrôles et CI. Dépend de : 1.1. Fin : trois tests négatifs échouent sur un défaut volontaire, et la matrice réelle passe avec au moins une ligne contrôlée. Preuve : `scripts/foundation/tests/negative.test.mjs`

## 2. Chaîne de build

- [ ] 2.1 H-45 — Fixer `<threads>` dans l'exécution PIT de la passerelle (AUD-DEP-13). Parties : Contrôles et CI. Fin : durée relevée sur le poste, deux exécutions avant et deux après, même décompte de mutants ou écart expliqué ; durée en CI indéterminée jusqu'à la pull request. Preuve : `target/pit-reports/` lu, chiffres dans `docs/developer/controles.md`
- [ ] 2.2 H-45 — Aligner le JDK des workflows et celui de l'image, puis comparer les deux dans `versions` (AUD-DEP-21). Parties : Contrôles et CI, Déploiement. Fin : un écart sans justification échoue ; sans version égale installable par `setup-java`, l'écart garde sa justification. Preuve : `verify --only=versions,images` et test négatif
- [ ] 2.3 H-45 — Exécuter `LiveGatewayTest` contre `benchmarks/essai-application.mjs` dans le job « Prototype » (AUD-TST-13). Parties : Contrôles et CI, Client de référence. Fin : neuf exécutions, cinq tests simples et un test à quatre cas, aucune sautée ; l'étape lit le rapport de Surefire et échoue si un test manque ou est sauté. Preuve : `essai-application.mjs` lancé sur le poste, puis `mvnw -f prototypes/java-client/pom.xml verify -Dheimdall.essai=true`, rapport de Surefire lu
- [ ] 2.4 H-45 — Déclarer Dependency-Check dans un profil Maven et l'appeler depuis `planifie.yml` (AUD-DEP-15). Parties : Contrôles et CI. Fin : une version par module Maven, égales, aucune dans le workflow, clé de cache comprise ; un écart échoue dans `versions`. La lecture par Dependabot et l'exécution planifiée restent indéterminées avant la fusion. Preuve : `mvnw help:effective-pom` avec le profil sur les deux modules, test négatif
- [ ] 2.5 H-45 — Resserrer `engines` et `setup.mjs` (AUD-DEP-17). Parties : Contrôles et CI. Fin : 24.14 et 25 refusés, 24.15 et 26 acceptés. Preuve : test de `scripts/foundation/tests/`

## 3. Documentation et clôture

- [ ] 3.1 H-45 — Compléter « Versions figées » de `docs/developer/controles.md` : Archgate, Gitleaks, Dependency-Check, échéance de revue ; y reporter les deux vues et la règle de la colonne « Test » (AUD-DEP-15). Preuve : `verify --only=links,mermaid`
- [ ] 3.2 H-45 — Mettre à jour `docs/project/TRACEABILITY.md` (preuve ajoutée à REL-03), `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=traceability,links`
- [ ] 3.3 H-45 — Exécuter `scripts/foundation/verify` et ses tests négatifs, les tests du banc et `mvnw verify` des deux modules avec un JDK 21. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

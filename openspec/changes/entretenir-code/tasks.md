# Tasks

Chaque tâche garde les assertions existantes. Un test ajouté passe d'abord sur le code d'origine.

## 1. Contrôles des fondations

- [ ] 1.1 H-57 — Conserver hors de Git la sortie de `verify --only=traceability` sur le dépôt intact et sur chaque altération de `scripts/foundation/tests/negative.test.mjs` qui vise ce contrôle, plus une matrice à plusieurs défauts. Parties : Contrôles et CI. Fin : messages, ordre et code de sortie conservés. Preuve : fichiers de référence, nommés dans le compte rendu
- [ ] 1.2 H-57 — Découper `traceability` : contrôle des exigences, contrôle d'une ligne, contrôle des capacités. Dépend de : 1.1. Fin : sorties identiques octet pour octet aux références ; complexité de 15 au plus par fonction. Preuve : comparaison des fichiers et `node --test "scripts/foundation/tests/*.test.mjs"`
- [ ] 1.3 H-57 — Chercher `CLIENT_REPOSITORIES` et `BENCH_COMMANDS` dans un `Set`. Fin : dépôt et commande inconnus restent refusés, connus restent admis. Preuve : même commande

## 2. Banc

- [ ] 2.1 H-57 — Borner l'échauffement de `benchmarks/h50.mjs` par `WARM_UP_ATTEMPTS`. Parties : Banc de mesure. Fin : succès au premier et au dernier essai admis ; même erreur après le dernier échec ; même nombre de demandes. Preuve : test du banc sur ces trois cas
- [ ] 2.2 H-57 — Chercher `INFERENCES` de `benchmarks/src/lectures.mjs` dans un `Set`, et sortir le gabarit imbriqué de `doubtText`. Fin : textes publiés identiques au singulier, au pluriel, annulables ou non. Preuve : `benchmarks/tests/lectures.test.mjs` et `benchmarks/tests/pieges.test.mjs`, avec les quatre textes attendus
- [ ] 2.3 H-57 — Conserver hors de Git deux résultats de `run controles` avant modification. Fin : les champs qui varient entre les deux sont nommés ; chaque candidat a ses verdicts ; un candidat absent du poste reste « indéterminé », sans téléchargement. Preuve : fichiers de référence, nommés dans le compte rendu
- [ ] 2.4 H-57 — Découper `controlCandidate`, un contrôle par fonction, même ordre d'appels au simulateur. Dépend de : 2.3. Fin : verdicts et statuts égaux à 2.3 pour chaque candidat, champs variables de 2.3 exclus ; le processus, le piège et le simulateur s'arrêtent aussi après une erreur. Sans candidat jouable avec un processus, la fonction reste telle quelle. Preuve : comparaison des deux fichiers et `benchmarks/tests/controls.test.mjs`

## 3. Clôture

- [ ] 3.1 H-57 — Exécuter `node --test "benchmarks/tests/*.test.mjs"` et `scripts/foundation/verify`. Fin : sortie 0, aucun relevé de `docs/benchmarks/` modifié. Preuve : sorties des commandes et `git diff --stat`
- [ ] 3.2 H-57 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=links`

## Workflow follow-up

- Relire l'analyse SonarQube de la pull request : elle dépend de la CI.
- Le propriétaire déclare S2681 de `benchmarks/src/stats.mjs:39` fausse alerte dans SonarQube.
- Archiver après revue et décision du propriétaire.

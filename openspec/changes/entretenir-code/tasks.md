# Tasks

Chaque tâche garde les assertions existantes. Un test ajouté passe d'abord sur le code d'origine.

## 1. Contrôles des fondations

- [x] 1.1 H-57 — Conserver hors de Git la sortie de `verify --only=traceability` sur le dépôt intact et sur chaque altération de `scripts/foundation/tests/negative.test.mjs` qui vise ce contrôle, plus une matrice à plusieurs défauts. Parties : Contrôles et CI. Fin : messages, ordre et code de sortie conservés. Preuve : fichiers de référence, nommés dans le compte rendu. Fait : 14 cas (dépôt intact, dix altérations du test négatif sur la matrice, capacité absente, deux cas à plusieurs défauts), relevés sur une copie figée du dépôt dans `trace-avant/`, dossier `h57` du scratchpad de la session
- [x] 1.2 H-57 — Découper `traceability` : contrôle des exigences, contrôle d'une ligne, contrôle des capacités. Dépend de : 1.1. Fin : sorties identiques octet pour octet aux références ; complexité de 15 au plus par fonction. Preuve : comparaison des fichiers et `node --test "scripts/foundation/tests/*.test.mjs"`. Fait : les 14 fichiers de `trace-apres/` sont identiques à ceux de `trace-avant/` (`diff -r`), codes de sortie compris ; tests des fondations 108 sur 108. Quatre cas de refus ajoutés au test négatif, passés d’abord sur le code d’origine. Complexité : 18 selon SonarQube ; 15 au plus par fonction au compte à la main, mesure SonarQube indéterminée jusqu’à l’analyse de la pull request
- [x] 1.3 H-57 — Chercher `CLIENT_REPOSITORIES` et `BENCH_COMMANDS` dans un `Set`. Fin : dépôt et commande inconnus restent refusés, connus restent admis. Preuve : même commande. Fait : sorties `depot-inconnu`, `commande-inconnue` et `intacte` identiques avant et après ; tests des fondations 108 sur 108

## 2. Banc

- [x] 2.1 H-57 — Borner l'échauffement de `benchmarks/h50.mjs` par `WARM_UP_ATTEMPTS`. Parties : Banc de mesure. Fin : succès au premier et au dernier essai admis ; même erreur après le dernier échec ; même nombre de demandes. Preuve : test du banc sur ces trois cas. Fait : la boucle est dans `warmUp` de `benchmarks/src/lectures.mjs`, pour qu’un test l’appelle sans lancer le script. Le test des trois cas a d’abord passé sur la boucle d’origine, déplacée telle quelle. Sur une copie, `node benchmarks/h50.mjs` simulé donne avant et après les mêmes 8 séries, les mêmes suites de lectures et aucun écart
- [x] 2.2 H-57 — Chercher `INFERENCES` de `benchmarks/src/lectures.mjs` dans un `Set`, et sortir le gabarit imbriqué de `doubtText`. Fin : textes publiés identiques au singulier, au pluriel, annulables ou non. Preuve : `benchmarks/tests/lectures.test.mjs` et `benchmarks/tests/pieges.test.mjs`, avec les quatre textes attendus. Fait : les quatre textes sont attendus dans `benchmarks/tests/pieges.test.mjs`, les deux ajoutés passés d’abord sur le code d’origine ; tests du banc 275 sur 275
- [x] 2.3 H-57 — Conserver hors de Git deux résultats de `run controles` avant modification. Fin : les champs qui varient entre les deux sont nommés ; chaque candidat a ses verdicts ; un candidat absent du poste reste « indéterminé », sans téléchargement. Preuve : fichiers de référence, nommés dans le compte rendu. Fait : `avant-1.json`, `avant-2.json` et `avant-erreur.json`, dossier `h57` du scratchpad, obtenus par `runControls` avec les quatre candidats présents sur le poste, sans écrire `docs/benchmarks/m0/controls.json`. Champs variables : la durée dans `annulation` (quatre candidats), l’ordre des statuts de la rafale dans `attente_bornee` et l’empreinte de référence dans `equivalence` (`prototype-quarkus`)
- [x] 2.4 H-57 — Découper `controlCandidate`, un contrôle par fonction, même ordre d'appels au simulateur. Dépend de : 2.3. Fin : verdicts et statuts égaux à 2.3 pour chaque candidat, champs variables de 2.3 exclus ; le processus, le piège et le simulateur s'arrêtent aussi après une erreur. Sans candidat jouable avec un processus, la fonction reste telle quelle. Preuve : comparaison des deux fichiers et `benchmarks/tests/controls.test.mjs`. Fait : `apres.json` ne diffère de `avant-1.json` et `avant-2.json` que sur les champs variables de 2.3, dans le même ordre ; aucun `resultat` ni `admissible` ne change. `apres-erreur.json`, avec une erreur provoquée après le démarrage de la passerelle, est identique à `avant-erreur.json`, et les quatre ports sont libres ensuite. Complexité : 38 selon le superviseur ; fonctions bien sous 15 au compte à la main, sans outil sur le poste

## 3. Clôture

- [x] 3.1 H-57 — Exécuter `node --test "benchmarks/tests/*.test.mjs"` et `scripts/foundation/verify`. Fin : sortie 0, aucun relevé de `docs/benchmarks/` modifié. Preuve : sorties des commandes et `git diff --stat`. Fait : tests du banc 275 sur 275 ; `node scripts/foundation/verify.mjs`, « Fondations conformes » ; `git diff --stat` ne touche aucun fichier de `docs/benchmarks/`
- [x] 3.2 H-57 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=links`. Fait : lignes H-57 de `docs/project/STATUS.md` et de `docs/etude/backlog.md` ; `verify`, contrôle `links` réussi

## Workflow follow-up

- Relire l'analyse SonarQube de la pull request : elle dépend de la CI.
- Le propriétaire déclare S2681 de `benchmarks/src/stats.mjs:39` fausse alerte dans SonarQube.
- Archiver après revue et décision du propriétaire.

# Tasks

## 1. Code commun

- [ ] 1.1 H-51 — Voir `signalCode` au démarrage et annuler le minuteur de `stopTree` (AUD-QUA-14). Parties : Banc de mesure. Fin : un processus tué par signal échoue avant le délai ; un arrêt réussi ne retient pas Node.js. Preuve : test d'une fonction qui lit `exitCode` et `signalCode`, exécuté sous Windows et Linux, dans `benchmarks/tests/`
- [ ] 1.2 H-51 — Créer `withEngine`, `engineState`, `attempt` et `jarDigest` uniques, puis les employer dans les scripts (AUD-QUA-09). Parties : Banc de mesure. Dépend de : 1.1. Fin : aucun des scripts h32 à h37, h39, h41 et h43 ne définit ces noms ni n'appelle `startEngineProcess` ; `h10`, `delegation`, `essai-system` et `recette-argos`, au cycle différent, sont des exceptions nommées ; `jarDigest` réemploie `applicationDigest` ou dit pourquoi non ; une copie ajoutée fait échouer le test. Preuve : `benchmarks/tests/modules.test.mjs`
- [ ] 1.3 H-51 — Déplacer les deux fonctions `unexpected` dans `src/attentes.mjs` et les tester (AUD-TST-15). Parties : Banc de mesure. Fin : chaque attente a un cas conforme et un écart. Preuve : test dans `benchmarks/tests/`
- [ ] 1.4 H-51 — Rejouer les séries simulées touchées. Dépend de : 1.2, 1.3. Fin : mêmes statuts que les rapports publiés, dont les fichiers JSON restent inchangés. Preuve : sorties comparées, dans `docs/benchmarks/README.md`

## 2. Conclusions publiées

- [ ] 2.1 H-51 — Corriger les conclusions de H-39, de H-34 et de H-41 d'après leurs données (AUD-PER-12, AUD-PER-13, AUD-PER-14). Fin : débit des deux séries H-39 publié, cause de l'écart de flux « indéterminée », pause de 50 ms dite, écart entre routes non significatif avec son test nommé ; p recalculé depuis les fichiers JSON par un script versionné, ou publié indéterminé si l'issue par piège y manque ; durée sans donnée de H-43 et 95e centile de douze demandes de H-32 assortis de leur réserve (AUD-PER-15, information). Preuve : les rapports cités, `verify --only=links`
- [ ] 2.2 H-51 — Reformuler la hausse dans `benchmarks/src/rapport-pieges.mjs` et écrire l'issue par piège, sans texte (AUD-PER-14). Parties : Banc de mesure. Fin : INJ-03 et INJ-04 restent prouvées. Preuve : `pieges.test.mjs`

## 3. Prochaine campagne

- [ ] 3.1 H-51 — Alterner les séries de H-39 et décomposer la durée du flux de H-34 (AUD-PER-12, AUD-PER-13). Parties : Banc de mesure. Fin : ordre alterné prouvé sur moteur simulé. Preuve : test du banc
- [ ] 3.2 H-51 — Inscrire dans `docs/benchmarks/README.md` et `docs/etude/backlog.md` le rejeu de ces séries sur un Ollama réel, à la prochaine montée de version ou de modèle. Dépend de : 3.1. Fin : les séries réelles y sont dites indéterminées. Preuve : `verify --only=links`

## 4. Clôture

- [ ] 4.1 H-51 — Reporter les vues du design dans `docs/benchmarks/README.md`. Preuve : `verify --only=mermaid,links`
- [ ] 4.2 H-51 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=links`
- [ ] 4.3 H-51 — Exécuter `node --test "benchmarks/tests/*.test.mjs"` et `scripts/foundation/verify`. Fin : sortie 0, nombre de tests supérieur à celui de `main`

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

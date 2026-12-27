# Proposal

## Why

L'audit du dépôt au commit `723c00f` (rapport hors dépôt) relève trois défauts du code du banc et trois conclusions publiées plus fortes que leurs données. Chacun est relu sur `main` au commit `c6fb1f6`.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-QUA-09 | Moyenne | Neuf scripts de `benchmarks/` (h32 à h37, h39, h41, h43) répètent le démarrage et l'arrêt d'Ollama. `engineState` a trois définitions, `attempt` quatre, dont une dans `src/bornes.mjs`, `jarDigest` une hors de `src/` |
| AUD-QUA-14 | Faible | Dans `benchmarks/src/processes.mjs`, l'attente du démarrage ne regarde qu'`exitCode` : un processus tué par un signal est attendu jusqu'au délai. `stopTree` laisse courir un minuteur de 10 s |
| AUD-TST-15 | Faible | `unexpected`, qui décide si une série est publiée comme réussie, n'a pas de test dans `h25.mjs` ni dans `h40.mjs` |
| AUD-PER-12 | Faible | `docs/benchmarks/h39/rapport.md` attribue aux bornes réglées un écart entre deux séries dont le débit du moteur diffère |
| AUD-PER-13 | Info | `docs/benchmarks/h34/rapport.md` publie 148,9 ms de plus pour le flux, sans cause, et dit « sans pause » une charge qui marque 50 ms |
| AUD-PER-14 | Info | `docs/benchmarks/h41/rapport.md` conclut que le résumé suit moins de consignes que la génération. Sur vingt pièges, l'écart n'est pas significatif (p = 0,205 et 0,301 selon l'audit) |

## What Changes

- Réunir le cycle du moteur, son état et l'essai d'une mesure dans `benchmarks/src/`.
- Voir la mort d'un processus par signal et annuler le minuteur d'arrêt.
- Déplacer les deux fonctions `unexpected` dans `src/`, avec leurs tests.
- Corriger les trois conclusions, sans toucher aux données.
- Alterner les séries comparées et publier l'issue par piège, sans texte, à la prochaine campagne.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Les exigences du banc gardent leur texte : EVAL-04 et INJ-03 couvrent déjà la séparation des mesures et l'absence de texte.

### Modified Capabilities

Aucune.

## Hors périmètre

- Relancer une campagne réelle pour ce seul changement : les séries nouvelles partent à la prochaine montée de version d'Ollama ou de modèle.
- Juger la qualité des textes générés : amélioration envisagée, sans changement ouvert.
- Fixer un seuil de résistance aux consignes : R-08 revient au propriétaire.

## Impact

- **Type et jalon** : outillage et documentaire, audit
- **Parties touchées** : Banc de mesure
- **Application et opérations** : aucune application ; les séries couvrent `summary` et `generation`
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun
- **ADR** : aucun ; ARCH-010 (accepté) encadre les séries H-39 et H-41
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-51. Sans dépendance de code ; ses séries réelles attendent une campagne
- **Documentation durable** : `docs/benchmarks/README.md`, rapports H-34, H-39 et H-41

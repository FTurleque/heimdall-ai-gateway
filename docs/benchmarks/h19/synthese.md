# Synthèse générée — étude de délégation (H-19)

Générée par `node benchmarks/delegation.mjs rapport` le 2026-12-16. Mesures brutes : [resultats.json](resultats.json). Ne pas modifier à la main.

## Par chemin

| Chemin | Jetons Claude (somme des médianes) | Coût USD (somme des médianes) | Inventions détectées (automatique) | Sessions en échec |
| --- | ---: | ---: | ---: | ---: |
| A | 242739 | 0.4 | 0 | 0 |
| B | 347873 | 0.13 | 2 | 0 |
| C | 178642 | 0.17 | 0 | 0 |

## Par mission

| Mission | Chemin | Réussies | Jetons Claude (médiane) | Durée médiane (s) | Tours (médiane) | Faits (médiane / attendus) | Inventions | Délégations (erreurs) |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| module-java | A | 3/3 | 33945 | 10 | 8 | 7 / 7 | 0 | — |
| module-java | B | 3/3 | 63927 | 5 | 1 | 7 / 7 | 1 | — |
| module-java | C | 3/3 | 45834 | 29 | 5 | 7 / 7 | 0 | 3 (0) |
| build-maven | A | 3/3 | 102258 | 8 | 4 | 6 / 6 | 0 | — |
| build-maven | B | 3/3 | 133523 | 3 | 1 | 6 / 6 | 0 | — |
| build-maven | C | 3/3 | 21948 | 25 | 3 | 6 / 6 | 0 | 3 (0) |
| analyse-statique | A | 3/3 | 75351 | 10 | 7 | 7 / 7 | 0 | — |
| analyse-statique | B | 3/3 | 79972 | 5 | 2 | 7 / 7 | 1 | — |
| analyse-statique | C | 3/3 | 35964 | 29 | 10 | 7 / 7 | 0 | 3 (0) |
| revue | A | 3/3 | 31185 | 9 | 3 | 3 / 3 | 0 | — |
| revue | B | 3/3 | 70451 | 20 | 3 | 3 / 3 | 0 | — |
| revue | C | 3/3 | 74896 | 27 | 7 | 3 / 3 | 0 | 3 (0) |

## Seuils

| Critère | Seuil | Mesure | Conforme |
| --- | --- | --- | --- |
| Réduction des jetons Claude de C sur le meilleur de A et B | ≥ 30 % | 26.4 % | non |
| Inventions critiques du chemin C | ≤ 0 | 0 | oui |
| Hausse des échecs de résumé ARGOS | ≤ 0 | 0 | oui |

Réduction de B sur A, pour information : -43.3 %.

Conclusion selon les seuils : **arrêt**.

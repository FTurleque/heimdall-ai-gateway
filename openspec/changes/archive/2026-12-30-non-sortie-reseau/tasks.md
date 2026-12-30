# Tasks

## 1. Profil Compose

- [x] 1.1 H-54 — Écrire le verdict dans `benchmarks/src/sortie.mjs` (EGR-03). Parties : Banc de mesure. Fin : EGR-03-S1 à S3 passent, avec un cas « essai non fait ». Preuve : [`sortie.test.mjs`](../../../../benchmarks/tests/sortie.test.mjs)
- [x] 1.2 H-54 — Ajouter témoin et sondes à la recette Compose (EGR-01). Parties : Banc de mesure, Déploiement. Dépend de : 1.1 et de l'ADR sur la topologie. Fin : EGR-01-S1 à S3 exécutés ; réseau de la passerelle rendu non interne par défaut volontaire, l'essai échoue. Preuve : [rapport H-54](../../../../docs/benchmarks/h54/rapport.md#essai-du-profil-livré)
- [x] 1.3 H-54 — Essayer la résolution de noms depuis le réseau de la passerelle, seulement avec `--dns` vers un témoin DNS local : sans ce réglage, aucun nom synthétique n'est demandé et le chemin par défaut est publié indéterminé. Dépend de : 1.2. Fin : résultat publié, ou indéterminé avec sa raison. Preuve : [même rapport](../../../../docs/benchmarks/h54/rapport.md#essai-du-profil-livré)

## 2. Clôture

- [x] 2.1 H-54 — Mettre à jour D-05 dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md`, puis reporter chaque ligne de « Vues du changement » à sa destination. Dépend de : 1.2. Fin : D-05 à jour, ouverte pour Windows jusqu'à H-58 ; version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [x] 2.2 H-54 — Mettre à jour `docs/benchmarks/m1/qualification.md`, `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=traceability,links`
- [x] 2.3 H-54 — Exécuter les tests du banc et `scripts/foundation/verify`. Fin : sortie 0. Preuve : `node --test "benchmarks/tests/*.test.mjs"` (338 réussis) et `node scripts/foundation/verify.mjs`

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

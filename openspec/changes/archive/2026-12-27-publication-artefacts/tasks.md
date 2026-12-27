# Tasks

## 1. Préalable

- [x] 1.1 H-42 — **(manuelle, propriétaire)** Statuer sur ARCH-014. Preuve : ARCH-014 accepté le 27 décembre 2026, l'[index des décisions](../../../../docs/architecture/arc42/09-decisions.md)

## 2. Publication

- [x] 2.1 H-42 — Écrire les règles de publication dans `scripts/publication/`, avec leurs tests, exécutés par un job existant de `controles.yml` sans renommer de job (REL-02). Parties : Contrôles et CI. Dépend de : 1.1. Fin : REL-02-S2 et REL-02-S3 passent, un cas conforme est accepté, et chaque contrôle absent, ignoré ou illisible est refusé. Preuve : [`rules.test.mjs`](../../../../scripts/publication/tests/rules.test.mjs), `node --test "scripts/publication/tests/*.test.mjs"` ; le job « Fondations » de [`controles.yml`](../../../../.github/workflows/controles.yml) l'exécute
- [x] 2.2 H-42 — Écrire `.github/workflows/publication.yml` : déclenché par une étiquette `v*` seulement, actions désignées par empreinte, droits d'écriture limités au job qui publie. Parties : Contrôles et CI, Déploiement. Dépend de : 2.1. Fin : un test lit le workflow et refuse un autre déclencheur, une action non figée ou un droit d'écriture hors du job de publication. Preuve : [`workflow.test.mjs`](../../../../scripts/publication/tests/workflow.test.mjs), `verify --only=images` ; [répétition locale](../../../../docs/benchmarks/h42/rapport.md#répétition-locale-du-workflow)
- [x] 2.3 H-42 — Relever les licences des bibliothèques et des images embarquées, et joindre le relevé aux artefacts. Parties : Contrôles et CI. Fin : chaque composant a sa licence ou porte « Non déterminé ». Preuve : [relevé](../../../../docs/benchmarks/h42/licences.md) et [rapport](../../../../docs/benchmarks/h42/rapport.md)
- [x] 2.4 H-42 — Décrire dans `docs/etude/exploitation.md` comment désigner une version par son empreinte dans le Compose, et dans `docs/developer/versions.md` le geste du propriétaire qui publie une version. Parties : Déploiement. Preuve : [version désignée par son empreinte](../../../../docs/etude/exploitation.md#désigner-une-version-publiée), [geste du propriétaire](../../../../docs/developer/versions.md#publier-une-version), `verify --only=links,configuration`

## 3. Clôture

- [x] 3.1 H-42 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : REL-02 est « partiel », REL-02-S1 indéterminé avant la première étiquette. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), `verify --only=traceability`
- [x] 3.2 H-42 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/developer/controles.md`. Preuve : [vue d'activité](../../../../docs/developer/controles.md#publication-dune-version), `verify --only=mermaid,links`
- [x] 3.3 H-42 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : 14 contrôles réussis le 27 décembre 2026 par [`verify.sh`](../../../../scripts/foundation/verify.sh)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

# Tasks

## 1. Étude

- [x] 1.1 H-53 — Relever dans la documentation officielle de Docker Desktop, de Windows et d'Ollama ce que chaque option permet, avec la version et la date. Parties : Déploiement. Fin : chaque ligne « À prouver » du design a une source ou « Non déterminé ». Preuve : [rapport H-53](../../../../docs/benchmarks/h53/rapport.md#sources)
- [x] 1.2 H-53 — Essayer les options avec un conteneur témoin et un moteur lancé par le banc. Parties : Banc de mesure, Déploiement. Dépend de : 1.1. Fin : accès direct relevé avant et après chaque option ; débit et mémoire de l'option A comparés au moteur natif ; option non essayée publiée indéterminée. Preuve : [rapport H-53](../../../../docs/benchmarks/h53/rapport.md)

## 2. Décision

- [x] 2.1 H-53 — Rédiger l'ADR au statut proposé, sous le premier numéro libre : critères, options, relevés, conséquences, méthode de validation. Dépend de : 1.2. Fin : l'ADR figure dans l'index `docs/architecture/arc42/09-decisions.md`. Preuve : [ARCH-016](../../../../docs/architecture/adr/ARCH-016-moteur-hors-de-portee-des-applications.md) et [index](../../../../docs/architecture/arc42/09-decisions.md)
- [x] 2.2 H-53 — **(manuelle, propriétaire)** Statuer sur cet ADR. Aucune tâche du groupe 3 ne commence avant. Preuve : [ARCH-016](../../../../docs/architecture/adr/ARCH-016-moteur-hors-de-portee-des-applications.md), accepté le 30 décembre 2026

## 3. Réalisation

- [x] 3.1 H-53 — Appliquer l'option retenue au profil de référence (MOT-08). Parties : Déploiement. Dépend de : 2.2. Fin : MOT-08-S1 à S3 passent sur le port réel du profil. Preuve : [rapport H-53](../../../../docs/benchmarks/h53/rapport.md#condition-darch-016) et [relevé](../../../../docs/benchmarks/h53/profil-reference.json)
- [x] 3.2 H-53 — Ajouter le contrôle de l'accès à la recette (MOT-08). Parties : Banc de mesure. Dépend de : 3.1. Fin : MOT-08-S4, moyen retiré, échoue en nommant l'adresse. Preuve : [test du banc](../../../../benchmarks/tests/acces.test.mjs) et [rapport](../../../../docs/benchmarks/h53/rapport.md#recette-compose)
- [x] 3.3 H-53 — Aligner `openspec/changes/moteur-unique/design.md`, dont la cible suppose un moteur natif. Dépend de : 2.2. Fin : les deux changements montrent le même déploiement. Preuve : `verify --only=changes,mermaid`

## 4. Clôture

- [x] 4.1 H-53 — Reporter chaque ligne de « Vues du changement » à sa destination, et mettre à jour R-19 dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md`. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [x] 4.2 H-53 — Mettre à jour `docs/etude/exploitation.md`, `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=traceability,links`
- [x] 4.3 H-53 — Exécuter les tests du banc et `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

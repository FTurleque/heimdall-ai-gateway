# Tasks

## 1. Profil Compose

- [x] 1.1 H-54 — Écrire le verdict dans `benchmarks/src/sortie.mjs` (EGR-03). Parties : Banc de mesure. Fin : EGR-03-S1 à S3 passent, avec un cas « essai non fait ». Preuve : [`sortie.test.mjs`](../../../benchmarks/tests/sortie.test.mjs)
- [ ] 1.2 H-54 — Ajouter témoin et sondes à la recette Compose (EGR-01). Parties : Banc de mesure, Déploiement. Dépend de : 1.1 et de l'ADR sur la topologie. Fin : EGR-01-S1 à S3 exécutés ; réseau de la passerelle rendu non interne par défaut volontaire, l'essai échoue. Preuve : rapport dans `docs/benchmarks/h54/`
- [ ] 1.3 H-54 — Essayer la résolution de noms depuis le réseau de la passerelle, seulement avec `--dns` vers un témoin DNS local : sans ce réglage, aucun nom synthétique n'est demandé et le chemin par défaut est publié indéterminé. Dépend de : 1.2. Fin : résultat publié, ou indéterminé avec sa raison. Preuve : même rapport

## 2. Profil Windows

- [ ] 2.1 H-54 — Écrire la règle de pare-feu, son retrait et la lecture de son journal (EGR-02). Parties : Banc de mesure. Dépend de : 1.1. Fin : la commande de retrait précède la commande de pose dans la procédure. Preuve : `docs/etude/exploitation.md`
- [ ] 2.2 H-54 — **(manuelle, propriétaire)** Poser la règle, laisser la recette s'exécuter, puis la retirer. Preuve : accord et retrait consignés dans le rapport
- [ ] 2.3 H-54 — Exécuter la recette Windows sous la règle (EGR-02). Dépend de : 2.1, 2.2. Fin : EGR-02-S1 et S2 exécutés ; sans règle, verdict indéterminé. Preuve : même rapport

## 3. Clôture

- [ ] 3.1 H-54 — Mettre à jour D-05 dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md`, puis reporter chaque ligne de « Vues du changement » à sa destination. Dépend de : 1.2, 2.3. Fin : D-05 soldée seulement si les deux profils sont prouvés ; version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 3.2 H-54 — Mettre à jour `docs/benchmarks/m1/qualification.md`, `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=traceability,links`
- [ ] 3.3 H-54 — Exécuter les tests du banc et `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

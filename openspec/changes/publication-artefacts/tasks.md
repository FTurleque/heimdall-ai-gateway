# Tasks

## 1. Préalable

- [ ] 1.1 H-42 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail et fixe qui peut télécharger les artefacts (design, première [Question]). Preuve : statut et date dans `docs/architecture/adr/`

## 2. Publication

- [ ] 2.1 H-42 — Écrire `.github/workflows/publication.yml`, actions désignées par empreinte (REL-02). Parties : Contrôles et CI, Déploiement. Dépend de : 1.1. Fin : `verify --only=images` et le contrôle des actions figées passent. Preuve : `scripts/foundation/verify`
- [ ] 2.2 H-42 — **(manuelle, propriétaire)** Essayer le workflow sur une préversion : étiquette conforme, étiquette fausse, commit sans contrôles (REL-02). Fin : REL-02-S1 à S3 sont observés et consignés ; la préversion d'essai est supprimée. Preuve : liens vers les trois exécutions dans `docs/developer/controles.md`
- [ ] 2.3 H-42 — **(manuelle, propriétaire)** Pousser la première étiquette de version. Preuve : version publiée et empreintes
- [ ] 2.4 H-42 — Décrire dans `docs/etude/exploitation.md` comment désigner une version par son empreinte dans le Compose. Parties : Déploiement. Preuve : `verify --only=links,configuration`

## 3. Clôture

- [ ] 3.1 H-42 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`
- [ ] 3.2 H-42 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/developer/controles.md`. Preuve : `verify --only=mermaid,links`
- [ ] 3.3 H-42 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

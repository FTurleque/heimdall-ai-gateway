---
paths:
  - "openspec/**"
---

# OpenSpec

Source de vérité : [guide OpenSpec](../../docs/developer/openspec.md), `openspec/config.yaml`.

- Schéma `detailed-uml` par défaut ; un changement peut fixer le sien dans `.openspec.yaml`. Valider en mode strict : `openspec validate --all --strict` (ou `verify --only=schema,changes`).
- Une proposition cite les tâches H-xx concernées et les ADR **avec leur statut** (`Proposé` se cite comme proposition).
- Les scénarios réutilisent les identifiants T01 à T10 de `docs/etude/validation.md` quand ils s'appliquent. Un `design.md` donne la procédure de retour au fournisseur direct.
- Ne cocher une tâche qu'avec un lien vers sa preuve. La matrice `docs/project/TRACEABILITY.md` suit chaque exigence (dix colonnes, statut `prouvé`, `partiel` ou `à faire`, lien de preuve) : `verify --only=traceability`.
- Citer les chemins depuis la racine du dépôt, en code : l'archivage déplace les dossiers.
- N'archiver que sur demande explicite du propriétaire ou dans une campagne FURY approuvée ([`gouvernance`](gouvernance.md), section Livraison), après avoir reporté dans `docs/` les informations de conception ; ne pas modifier `openspec/changes/archive/` (historique figé).
- Les skills `openspec-*` viennent du poste (`openspec init --tools claude --scope global`, puis `openspec update`). Ne jamais lancer `openspec init --scope project` ici.

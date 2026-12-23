# Proposal

## Why

La vérification d'audit du 22 décembre 2026 (commit `ed98e44`, rapport hors dépôt) relève qu'un échec du contrôle hebdomadaire reste invisible.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-TST-10 | Faible | L'[exécution planifiée du 21 décembre 2026](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/50720667159) échoue sur la mutation, sur `67ab1d2` ; aucune page ne la cite. L'[exécution à la demande du 22 décembre](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51127167966), sur `ed98e44`, réussit ses trois travaux (PIT, SBOM, OWASP Dependency-Check) ; `docs/project/STATUS.md` donne encore `planifie.yml` pour non exécuté avec les versions figées |

## What Changes

- Citer l'exécution réussie dans l'état du projet, à la place de l'indéterminé.
- Écrire qui est averti d'un échec planifié et ce qu'il fait.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Seule la documentation des contrôles change.

### Modified Capabilities

Aucune.

## Hors périmètre

- Les autres écarts de `docs/project/STATUS.md` : `aligner-etat-projet` (H-26).
- Une alerte par ticket ou par messagerie : la mutation s'exécute aussi à chaque PR, et GitHub avertit déjà par courriel.

## Impact

- **Contrats et clients** : aucun
- **ADR** : aucun
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-28. Sans dépendance ; précède H-26
- **Documentation durable** : `docs/project/STATUS.md`, `docs/developer/controles.md`, `docs/etude/backlog.md`

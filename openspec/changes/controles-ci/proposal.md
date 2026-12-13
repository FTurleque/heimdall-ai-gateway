# Proposal

## Why

[Existant vérifié] Tous les contrôles s'exécutent à la main (`docs/developer/controles.md`). Une régression de la documentation, du banc ou du prototype n'est vue que si quelqu'un lance la bonne commande (dette D-03).

[Question] H-09 est classée en M1, mais ne dépend que de H-03. Elle protège aussi un dépôt sans passerelle. Le propriétaire peut la lancer seule, sans rouvrir ARCH-001.

## What Changes

- Exécuter les contrôles existants à chaque pull request : fondations, banc, prototype, fuite de secrets.
- Planifier les contrôles longs : mutation, vulnérabilités, mises à jour de dépendances.
- Rendre les contrôles rapides obligatoires avant fusion.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Seul l'outillage change, aucun comportement de HEIMDALL n'est ajouté.

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Inférence sur GPU, campagne de mesure ou appel payant en CI.
- SonarQube ou service d'analyse externe.
- Publication d'un artefact : rien n'est livré.

## Impact

- **Contrats et clients** : aucun
- **ADR** : aucun. Aucune décision structurante : les contrôles existent déjà
- **Dépendances et licences** : actions GitHub épinglées par empreinte de commit ; OWASP Dependency-Check (Apache-2.0)
- **Tâches du backlog** : H-09, aussi citée par la tâche 1.9 de `resume-local`
- **Documentation durable** : `docs/developer/controles.md`

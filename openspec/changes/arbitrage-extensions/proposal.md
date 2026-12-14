# Proposal

## Why

Trois extensions sont évoquées sans preuve de leur utilité : une interface web d'administration, une compression de contexte pour NEXUS et une aide à la rédaction pour MORPHEUS. Les étudier séparément évite d'en construire une parce qu'une autre est justifiée.

[Décision] ARCH-001 (accepté) garde Ollama direct. Ce changement cadre le travail ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Rendre une décision par extension : retenir, refuser ou reporter.
- Exiger pour chacune un bénéfice mesuré et un fonctionnement autonome quand HEIMDALL est absent.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Ce changement produit des décisions ; chaque extension retenue aura son propre changement et ses exigences.

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Réalisation d'une extension.
- Modification de NEXUS ou de MORPHEUS.

## Impact

- **Contrats et clients** : aucun
- **ADR** : ARCH-001 (accepté) à remplacer ; ARCH-002 (proposé) ; un ADR par extension retenue
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-18. Dépend de H-13 (`qualification-minos`) et H-14 (`qualification-jarvis`)
- **Documentation durable** : `docs/etude/integration.md`

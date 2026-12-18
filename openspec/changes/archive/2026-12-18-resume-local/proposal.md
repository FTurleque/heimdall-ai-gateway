## Why

ARGOS doit pouvoir demander un résumé local sans perdre la collecte en cas de panne. Le choix du moteur dépend du comparatif M0.

## What Changes

- Définir une opération de résumé authentifiée, une admission bornée et un mode de refus explicite.
- Accepter un schéma JSON de réponse facultatif et borné, celui qu’ARGOS envoie à son moteur.
- Qualifier une intégration facultative avec ARGOS. Exclure les vecteurs, le cloud et tout déploiement public de ce changement.

## Capabilities

### New Capabilities

- `local-summary` — exécuter un résumé local contrôlé et observable.

### Modified Capabilities

Aucune capacité HEIMDALL déjà livrée.

## Impact

Nouvelle [API proposée](../../../../docs/api/heimdall.yaml). L’adaptateur ARGOS relève d’une PR séparée. Lire la [conception](design.md), les [exigences](specs/local-summary/spec.md) et les [tâches](tasks.md).

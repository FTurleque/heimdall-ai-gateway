# Proposal

## Why

Avec plusieurs applications sur un même moteur, une file commune laisse un client bavard retarder tous les autres (risque R-06). [Existant vérifié] Le prototype a une seule file, dans l'ordre d'arrivée (`AdmissionGate`).

[Décision] ARCH-001 (accepté) garde Ollama direct. Ce changement cadre le travail ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Donner à chaque application sa file bornée et son quota.
- Servir les files à tour de rôle.
- Distinguer un quota épuisé d'une saturation passagère.

## Capabilities

### New Capabilities

- `client-isolation` : garantir à chaque application une part du moteur, indépendante des autres — préfixe d'exigence `ISO`

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Quotas par espace ou par utilisateur : ils restent chez les applications (ARCH-002, proposé).
- Budgets en argent : changement `acces-distant`.
- Priorité entre tâches urgentes et lots.

## Impact

- **Contrats et clients** : nouveau motif de refus dans `docs/api/heimdall.yaml` ; aucun champ ajouté à la demande
- **ADR** : ARCH-001 (accepté) à remplacer ; ARCH-002 (proposé)
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-11. Dépend de H-10, portée par `resume-local`
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`

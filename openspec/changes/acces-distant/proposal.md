# Proposal

## Why

Un fournisseur distant donne accès à des modèles plus puissants, mais fait sortir des données du poste et dépense de l'argent. Il faut les règles et la comptabilité avant le premier appel, pas après.

[Décision] ARCH-001 (accepté) garde Ollama direct. Ce changement cadre le travail ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Refuser tout appel distant sans autorisation positive et complète.
- Réserver le budget avant l'envoi, puis régulariser une seule fois.
- Prouver ces règles avec un fournisseur simulé, sans aucune dépense.

## Capabilities

### New Capabilities

- `remote-authorization` : décider si une donnée peut quitter le poste — préfixe d'exigence `DST`
- `budget-reservation` : empêcher toute dépense au-delà du budget — préfixe d'exigence `BUD`

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Tout fournisseur réel : changement `adaptateur-distant`.
- Classement automatique des données : la catégorie vient de la politique du serveur.
- Repli distant en cas de panne locale : interdit, pas reporté.

## Impact

- **Contrats et clients** : codes de refus pour politique et budget dans `docs/api/heimdall.yaml`
- **ADR** : SEC-001 (proposé) à soumettre au propriétaire ; ARCH-001 (accepté) à remplacer ; un ADR à écrire pour le stockage des budgets
- **Dépendances et licences** : un stockage transactionnel, à choisir par ADR
- **Tâches du backlog** : H-16. Dépend de H-11 (`isolation-clients`)
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`

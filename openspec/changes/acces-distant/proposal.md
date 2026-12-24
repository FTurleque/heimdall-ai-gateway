# Proposal

## Why

Un fournisseur distant donne accès à des modèles plus puissants, mais fait sortir des données du poste et dépense de l'argent. Il faut les règles et la comptabilité avant le premier appel, pas après.

[Décision] ARCH-003 (accepté) n'ouvre pas ce changement ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Refuser tout appel distant sans autorisation positive et complète.
- Réserver le budget avant l'envoi, puis régulariser une seule fois.
- Prouver ces règles avec un fournisseur simulé, sans aucune dépense.

## Capabilities

### New Capabilities

- `remote-authorization` : décider si une donnée peut quitter le poste — préfixe d'exigence `DST`
- `budget-reservation` : empêcher toute dépense au-delà du budget — préfixe d'exigence `BUD`

### Modified Capabilities

Trois exigences en vigueur interdisent tout envoi distant. Leur delta `MODIFIED` s'écrit après la décision du propriétaire sur SEC-001 (tâche 1.4), jamais avant :

- `local-summary` › Confidentialité : « interdire tout envoi distant » devient « interdire tout envoi distant non autorisé »
- `local-summary` › Indisponibilité : inchangée sur le fond, elle interdit déjà le repli ; DST-03 la prolonge
- `local-embeddings` › VEC-08 : même absence d'envoi à un autre moteur

## Hors périmètre

- Tout fournisseur réel : changement `adaptateur-distant`.
- Classement automatique des données : la catégorie vient de la politique du serveur.
- Repli distant en cas de panne locale : interdit, pas reporté.

## Impact

- **Type et jalon** : fonctionnel et architectural, M3
- **Parties touchées** : Identité et admission, Résumé et Vecteurs (route), Assemblage et configuration, Déploiement (stockage), Banc de mesure (fournisseur simulé)
- **Application et opérations** : aucune application ne le demande à ce jour ; résumés et lots de vecteurs suivent la même règle, un espace vectoriel distant restant un autre espace
- **Effets coûteux à inverser** : destination des données, stockage durable, codes ajoutés au contrat
- **Contrats et clients** : codes de refus pour politique et budget dans `docs/api/heimdall.yaml`
- **ADR** : un nouvel ADR qui ouvre M3 ; la partie M3 de SEC-001 (proposée) à soumettre au propriétaire ; un ADR à écrire pour le stockage des budgets
- **Dépendances et licences** : un stockage transactionnel, à choisir par ADR
- **Tâches du backlog** : H-16. Dépend de H-11 (`isolation-clients`)
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`

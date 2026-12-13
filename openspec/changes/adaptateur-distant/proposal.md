# Proposal

## Why

Les règles d'`acces-distant` se prouvent avec un fournisseur simulé. Un seul fournisseur réel suffit ensuite à vérifier que tarif, plafond et facture concordent.

[Décision] ARCH-001 (accepté) garde Ollama direct. Ce changement cadre le travail ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Brancher un fournisseur distant choisi par le propriétaire, pour une application et une tâche.
- Calculer le coût avec un tarif versionné.
- Rapprocher les dépenses calculées du relevé du fournisseur.

## Capabilities

### New Capabilities

- `remote-provider` : utiliser un fournisseur distant à coût maîtrisé — préfixe d'exigence `RMT`

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Deuxième fournisseur ou choix automatique du moins cher.
- Envoi de données privées pendant la qualification : corpus synthétique seulement.
- Achat de crédit ou création de compte : actions du propriétaire.

## Impact

- **Contrats et clients** : aucun champ ajouté ; le client ne choisit pas le fournisseur
- **ADR** : SEC-001 (proposé), à accepter au préalable ; un ADR pour le choix du fournisseur
- **Dépendances et licences** : API du fournisseur retenu ; conditions d'utilisation et de conservation à relever
- **Tâches du backlog** : H-17. Dépend de H-16 (`acces-distant`)
- **Documentation durable** : `docs/etude/exploitation.md`

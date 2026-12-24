# Proposal

## Why

Les règles d'`acces-distant` se prouvent avec un fournisseur simulé. Un seul fournisseur réel suffit ensuite à vérifier que tarif, plafond et facture concordent.

[Décision] ARCH-003 (accepté) n'ouvre pas ce changement ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Brancher un fournisseur distant choisi par le propriétaire, pour une application et une tâche.
- Calculer le coût avec un tarif versionné.
- Rapprocher les dépenses calculées du relevé du fournisseur.

## Capabilities

### New Capabilities

- `remote-provider` : utiliser un fournisseur distant à coût maîtrisé — préfixe d'exigence `RMT`

### Modified Capabilities

Aucune à ce stade. Deux exigences en vigueur se confrontent à ce changement :

- `local-summary` › Confidentialité : modifiée par `acces-distant`, qui précède
- `gateway-evaluation` › EVAL-11 interdit à une campagne tout service payant : la campagne réelle (tâche 3.1) reste une commande séparée du banc, ou EVAL-11 est modifiée ([Question] du design)

## Hors périmètre

- Deuxième fournisseur ou choix automatique du moins cher.
- Envoi de données privées pendant la qualification : corpus synthétique seulement.
- Achat de crédit ou création de compte : actions du propriétaire.

## Impact

- **Type et jalon** : fonctionnel et architectural, M3
- **Parties touchées** : Moteur et disponibilité (adaptateur distant), Assemblage et configuration (secret, tarif), Déploiement, Banc de mesure (campagne réelle)
- **Application et opérations** : non déterminées : une application et une tâche, à nommer par le propriétaire ; résumés seulement
- **Effets coûteux à inverser** : données envoyées à un tiers, argent dépensé, secret à protéger
- **Contrats et clients** : aucun champ ajouté ; le client ne choisit pas le fournisseur
- **ADR** : la partie M3 de SEC-001 (proposée), à accepter au préalable ; un ADR pour le choix du fournisseur
- **Dépendances et licences** : API du fournisseur retenu ; conditions d'utilisation et de conservation à relever
- **Tâches du backlog** : H-17. Dépend de H-16 (`acces-distant`)
- **Documentation durable** : `docs/etude/exploitation.md`

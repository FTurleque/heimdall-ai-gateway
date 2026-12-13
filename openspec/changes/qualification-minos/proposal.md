# Proposal

## Why

MINOS possède déjà un index pgvector. Le brancher sur un moteur partagé sans preuve de compatibilité fausserait sa recherche sans erreur visible. [Existant vérifié] Son fournisseur n'accepte que la boucle locale ou son propre conteneur Ollama ; cette protection ne doit pas s'élargir.

[Décision] ARCH-001 (accepté) garde Ollama direct. Ce changement cadre le travail ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Ajouter à MINOS un fournisseur de vecteurs facultatif, désactivé par défaut.
- Qualifier ce fournisseur sur une copie de l'index, jamais sur l'original.
- Prouver le retour à l'index et au fournisseur initiaux.

## Capabilities

### New Capabilities

- `minos-embeddings` : alimenter la recherche de MINOS par HEIMDALL sans altérer son index — préfixe d'exigence `MIN`

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Modification de `OllamaEmbeddingProvider` ou de sa liste de destinations.
- Changement de modèle ou de découpage dans MINOS.
- Code de MINOS dans ce dépôt : il fait l'objet d'une PR dans le sien.

## Impact

- **Contrats et clients** : MINOS, derrière son interface de fournisseur ; contrat de `contrat-vectoriel` inchangé
- **ADR** : DATA-001 (proposé) ; ARCH-001 (accepté) à remplacer
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-13. Dépend de H-11 (`isolation-clients`) et H-12 (`contrat-vectoriel`)
- **Documentation durable** : `docs/etude/integration.md`

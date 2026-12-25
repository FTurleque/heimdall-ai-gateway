# Proposal

## Why

MINOS possède déjà un index pgvector. Le brancher sur un moteur partagé sans preuve de compatibilité fausserait sa recherche sans erreur visible. [Existant vérifié] Son fournisseur n'accepte que la boucle locale ou son propre conteneur Ollama ; cette protection ne doit pas s'élargir.

[Décision] ARCH-003 (accepté) n'ouvre pas ce changement ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Ajouter à MINOS un fournisseur de vecteurs facultatif, désactivé par défaut.
- Qualifier ce fournisseur sur une copie de l'index, jamais sur l'original.
- Prouver le retour à l'index et au fournisseur initiaux.
- Relever la charge de MINOS à travers HEIMDALL, qu'ARCH-008 (accepté) attend pour réviser la file de 4 demandes et le quota de 600 par heure.

## Capabilities

### New Capabilities

- `minos-embeddings` : alimenter la recherche de MINOS par HEIMDALL sans altérer son index — préfixe d'exigence `MIN`

### Modified Capabilities

Aucune : l'opération de `local-embeddings` (VEC-01 à VEC-09) sert telle quelle. VEC-05 décrit déjà le refus attendu d'une application face à un index incompatible ; `minos-embeddings` le précise pour MINOS.

## Hors périmètre

- Modification de `OllamaEmbeddingProvider` ou de sa liste de destinations.
- Changement de modèle ou de découpage dans MINOS.
- Code de MINOS dans ce dépôt : il fait l'objet d'une PR dans le sien.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Vecteurs (contrat inchangé), Déploiement (politique vectorielle et client `vectors`), Banc de mesure ; le fournisseur vit dans le dépôt de MINOS
- **Application et opérations** : MINOS ; `POST /v1/vectors`
- **Effets coûteux à inverser** : l'espace vectoriel d'un index ; la copie rend la bascule réversible
- **Contrats et clients** : MINOS, derrière son interface de fournisseur ; contrat de `docs/api/heimdall.yaml` inchangé
- **ADR** : DATA-001 (proposé), à trancher avant la bascule ; un nouvel ADR, accepté par le propriétaire, doit ouvrir ce travail
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-13. Dépend de H-11 (`isolation-clients`) et H-12 (`contrat-vectoriel`)
- **Documentation durable** : `docs/etude/integration.md`, `docs/benchmarks/m2/releve-partage.md` pour la charge

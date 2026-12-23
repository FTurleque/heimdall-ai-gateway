# Proposal

## Why

MINOS, JARVIS, NEXUS et ARIANE calculent des vecteurs avec Ollama (`docs/etude/integration.md`). Deux modèles de même dimension donnent des espaces incompatibles : la recherche devient fausse sans la moindre erreur.

[Décision] ARCH-003 (accepté) ouvre le cadrage du contrat et de la signature ; le code de passerelle attend la fin de H-10.

## What Changes

- Définir une opération vectorielle par lot, avec ordre et nombre garantis.
- Publier avec chaque réponse la signature de l'espace vectoriel.
- Refuser un texte trop long au lieu de le tronquer.

## Capabilities

### New Capabilities

- `local-embeddings` : produire localement des vecteurs dont l'espace est identifiable — préfixe d'exigence `VEC`

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Stockage et recherche des vecteurs : ils restent chez les applications.
- Migration des index de MINOS et JARVIS : changements `qualification-minos` et `qualification-jarvis`.
- NEXUS et ARIANE : aucun jalon ne les porte.

## Impact

- **Contrats et clients** : nouvelle opération dans `docs/api/heimdall.yaml` ; `POST /v1/summaries` inchangée
- **ADR** : DATA-001 (proposé), qui couvre l'opération vectorielle ; ARCH-002 ne porte que sur le résumé
- **Dépendances et licences** : modèle de vecteurs déjà présent sur le poste ; licences dans le [rapport](../../../../docs/benchmarks/m2/signature-vectorielle.md)
- **Tâches du backlog** : H-12. Dépend de H-10, portée par `resume-local`
- **Documentation durable** : `docs/etude/integration.md`

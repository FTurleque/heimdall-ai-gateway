# Proposal

## Why

[Existant vérifié] JARVIS ignore en silence un vecteur manquant, ce qui peut décaler textes et métadonnées, et son `embedding_version` constante ne distingue pas deux modèles (`docs/etude/integration.md`). Un changement de moteur rendrait ces deux défauts dangereux.

[Décision] ARCH-001 (accepté) garde Ollama direct. Ce changement cadre le travail ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Brancher les vecteurs de JARVIS sur HEIMDALL par une option, vers une collection Qdrant parallèle.
- Faire échouer un lot incomplet au lieu de l'ignorer.
- Laisser la génération de texte inchangée.

## Capabilities

### New Capabilities

- `jarvis-embeddings` : alimenter la recherche de JARVIS par HEIMDALL dans une collection séparée — préfixe d'exigence `JAR`

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Génération de texte par `/api/generate` : option séparée, à cadrer si le besoin est confirmé.
- Réécriture de la collection actuelle.
- Code de JARVIS dans ce dépôt : il fait l'objet d'une PR dans le sien.

## Impact

- **Contrats et clients** : JARVIS, option propre aux vecteurs ; contrat de `contrat-vectoriel` inchangé
- **ADR** : DATA-001 (proposé) ; ARCH-001 (accepté) à remplacer
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-14. Dépend de H-11 (`isolation-clients`) et H-12 (`contrat-vectoriel`)
- **Documentation durable** : `docs/etude/integration.md`

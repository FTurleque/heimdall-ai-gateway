# Proposal

## Why

[Existant vérifié] JARVIS ignore en silence un vecteur manquant, ce qui peut décaler textes et métadonnées, et son `embedding_version` constante ne distingue pas deux modèles (`docs/etude/integration.md`). Un changement de moteur rendrait ces deux défauts dangereux.

[Décision] ARCH-003 (accepté) n'ouvre pas ce changement ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Brancher les vecteurs de JARVIS sur HEIMDALL par une option, vers une collection Qdrant parallèle.
- Faire échouer un lot incomplet au lieu de l'ignorer.
- Comparer la signature à celle de la collection avant toute lecture ou écriture.
- Laisser la génération de texte inchangée.
- Relever la charge de JARVIS à travers HEIMDALL, qu'ARCH-008 (accepté) attend pour réviser la file de 4 demandes et le quota de 600 par heure.

## Capabilities

### New Capabilities

- `jarvis-embeddings` : alimenter la recherche de JARVIS par HEIMDALL dans une collection séparée — préfixe d'exigence `JAR`

### Modified Capabilities

Aucune : l'opération de `local-embeddings` (VEC-01 à VEC-09) sert telle quelle. VEC-05 décrit déjà le refus attendu d'une application face à un index incompatible ; `jarvis-embeddings` le précise pour JARVIS.

## Hors périmètre

- Génération de texte par `/api/generate` : option séparée, à cadrer si le besoin est confirmé.
- Réécriture de la collection actuelle.
- Code de JARVIS dans ce dépôt : il fait l'objet d'une PR dans le sien.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Vecteurs (contrat inchangé), Déploiement (politique vectorielle et client `vectors`), Banc de mesure ; l'option vit dans le dépôt de JARVIS
- **Application et opérations** : JARVIS ; `POST /v1/vectors`
- **Effets coûteux à inverser** : l'espace vectoriel d'une collection ; la collection parallèle rend la bascule réversible
- **Contrats et clients** : JARVIS, option propre aux vecteurs ; contrat de `docs/api/heimdall.yaml` inchangé
- **ADR** : DATA-001 (proposé), à trancher avant la bascule ; un nouvel ADR, accepté par le propriétaire, doit ouvrir ce travail
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-14. Dépend de H-11 (`isolation-clients`) et H-12 (`contrat-vectoriel`)
- **Documentation durable** : `docs/etude/integration.md`, `docs/benchmarks/m2/releve-partage.md` pour la charge

# Proposal

## Why

[Existant vérifié] Le modèle des vecteurs vient de trois clés du serveur, `heimdall.vectors.model`, `heimdall.vectors.reference-version` et `heimdall.vectors.equivalent-versions` (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/rest/GatewayConfig.java`). Les résumés et les générations peuvent nommer un manifeste de Watchtower ; les vecteurs ne le peuvent pas.

[Existant vérifié] `VectorBatch.checked` vérifie que les vecteurs d'un lot ont tous la même dimension, sans la comparer à une valeur attendue : la dimension de la signature est celle que le moteur rend.

[Existant vérifié] Watchtower prévoit un profil d'embeddings, Cerebro, au statut `design`, autour de `nomic-embed-text` en 768 dimensions, le modèle de JARVIS (`manifests/catalog.yaml` de `FTurleque/jarvis-watchtower`). Son changement `profil-cerebro` cadre le premier manifeste de type `embedding`.

[Décision] ARCH-009 (accepté) vise un même modèle de vecteurs pour MINOS et JARVIS, donc une même signature. Le modèle de vecteurs est alors le seul modèle servi par la passerelle qui échappe à toute qualification de Watchtower.

[Décision] ARCH-009 n'ouvre pas ce changement, qui attend un ADR accepté.

## What Changes

- Permettre à la politique vectorielle de nommer un manifeste de type `embedding`, à la place d'un nom de modèle.
- Tirer de ce manifeste le modèle et la dimension attendue.
- Refuser un lot dont la dimension diffère de la dimension déclarée.
- La version de référence du moteur et ses versions équivalentes restent des clés du serveur.
- La politique par nom de modèle reste admise ; le contrat HTTP ne change pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `local-embeddings` : VEC-10 et VEC-11 s'ajoutent. VEC-05 n'est pas modifiée : le serveur choisit toujours le modèle, par une clé ou par un manifeste

## Hors périmètre

- Un modèle de vecteurs par application : ARCH-009 (accepté) vise un seul modèle pour MINOS et JARVIS.
- La qualification de Cerebro : le changement `profil-cerebro` de Watchtower.
- La bascule d'un index : `qualification-minos` (H-13) et `qualification-jarvis` (H-14).
- La composition de la signature (`format=1`), inchangée.
- Le statut et le condensé du profil : `identite-des-profils` les traite pour tout manifeste, celui-ci compris.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Vecteurs, Profils et instruction, Assemblage et configuration
- **Application et opérations** : MINOS et JARVIS ; `POST /v1/vectors`. Les résumés et les générations nomment déjà un manifeste : ce changement donne la même possibilité aux vecteurs
- **Effets coûteux à inverser** : aucun pour un index, tant que le manifeste désigne le modèle déjà servi : le condensé, la dimension et donc `signature.id` restent les mêmes
- **Contrats et clients** : `docs/api/heimdall.yaml` inchangé
- **ADR** : ARCH-006 (accepté) ne lit que des manifestes de génération : lire la dimension d'un manifeste `embedding` relève de l'ADR que `identite-des-profils` doit rédiger, ou d'un ADR distinct, au statut proposé. DATA-001 (proposé) reste à trancher
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-36. Dépend de H-12 (livré) et de `profil-cerebro` chez Watchtower ; sert H-13, H-14 et H-33
- **Documentation durable** : `docs/architecture/diagrams/local-embeddings.md`, `docs/etude/integration.md`, `docs/etude/exploitation.md`

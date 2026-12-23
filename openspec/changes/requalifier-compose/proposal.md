# Proposal

## Why

La vérification d'audit du 22 décembre 2026 (commit `ed98e44`, rapport hors dépôt) relève que les images du profil Compose changent sans être ni construites ni requalifiées.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-DEP-10 | Moyenne | Les PR 60 et 61 montent Node de 24.18.0 à 26.15.1 et le JRE de 21.0.13 à 21.0.13.1 après la recette H-23, qui porte sur les versions précédentes. `docs/etude/exploitation.md` demande une nouvelle recette à chaque changement de version. Aucun workflow ne construit l'image |
| AUD-DEP-11 | Faible | `mvnw.cmd` est normalisé (PR 72), mais aucun contrôle ne refuse un fichier enregistré avec des fins de ligne CRLF : la prochaine montée du wrapper peut le reproduire |

## What Changes

- Rejouer la recette Compose sur les images de `main` et publier le relevé.
- Construire l'image de la passerelle à chaque PR et attendre qu'elle soit saine.
- Ne plus proposer automatiquement une version majeure de Node pour le Compose.
- Refuser dans `verify` un fichier non normalisé.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. DPL-01 à DPL-03 (`gateway-deployment`) gardent leur texte ; la recette les rejoue.

### Modified Capabilities

Aucune.

## Hors périmètre

- Monter Ollama : DATA-001 (proposé) demande une qualification à la main.
- Rejouer la recette Compose en CI : elle demande un GPU et les poids du modèle.

## Impact

- **Contrats et clients** : aucun
- **ADR** : aucun
- **Dépendances et licences** : aucune nouvelle ; deux images déjà désignées par `main` se téléchargent sur le poste
- **Tâches du backlog** : H-29. Suit H-23 ; précède H-24, qui remanie `benchmarks/h10.mjs`
- **Documentation durable** : `docs/benchmarks/h29/`, `docs/etude/exploitation.md`, `docs/developer/controles.md`

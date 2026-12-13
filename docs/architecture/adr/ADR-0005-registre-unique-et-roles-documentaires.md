---
id: ADR-0005
title: ADR-0005 — Registre unique et rôles documentaires
domain: general
rules: true
---

# ADR-0005 — Registre unique et rôles documentaires

**Statut accepté** · 13 décembre 2026 · Responsable : propriétaire du projet

## Context

OpenSpec, arc42, les ADR et Archgate peuvent chacun porter la même obligation. Sans source désignée, les copies divergent et les outils lisent des registres différents.

Options étudiées : registre Archgate séparé de la documentation, registre unique dans l'architecture, décisions intégrées au texte arc42.

## Decision

Tenir un registre unique dans `docs/architecture/adr/`, lu directement par Archgate. OpenSpec porte le comportement exigé, arc42 explique la structure, les ADR conservent les arbitrages, Archgate exécute les contraintes vérifiables. Chaque obligation a une seule source ; les autres supports y renvoient.

Un ADR se nomme `ADR-NNNN-<slug>.md`. Son numéro est unique et n'est jamais réutilisé. Seul le propriétaire change un statut proposé.

## Do's and Don'ts

### Do

- Créer un ADR à partir du gabarit et l'ajouter à l'index avec son statut.
- Relier chaque exigence à ses preuves dans `docs/project/TRACEABILITY.md`.

### Don't

- Écrire un ADR dans `.archgate/adrs/` ou `docs/adr/`.
- Citer un identifiant d'ADR absent du registre.
- Accepter une décision au cours d'une migration ou d'une génération.

## Consequences

Les outils et les lecteurs partagent les mêmes fichiers. Le format Archgate impose un en-tête et des titres anglais. L'identifiant `ADR-NNNN` ne code pas le domaine, porté par l'en-tête.

Retour arrière : changer `paths.adrs` et déplacer les fichiers avec `git mv`.

Conditions de révision : abandon d'Archgate, ou format de registre incompatible d'une version ultérieure.

## Compliance and Enforcement

Règles : `adr-id-matches-file-name`, `adr-heading-matches-title`, `adr-status-matches-index`, `adr-has-required-sections`, `registry-is-unique`, `adr-references-resolve`. La commande `scripts/foundation/verify` exige que ces règles s'exécutent réellement.

## References

- [Guide Archgate](../../developer/archgate.md)
- [Guide OpenSpec](../../developer/openspec.md)

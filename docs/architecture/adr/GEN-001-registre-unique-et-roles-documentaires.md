---
id: GEN-001
title: Registre unique et rôles documentaires
domain: general
rules: true
---

# Registre unique et rôles documentaires

## Context

OpenSpec, arc42, les ADR et Archgate peuvent chacun porter la même obligation. Sans source désignée, les copies divergent et les outils lisent des registres différents.

**Critères de décision**

| Critère | Pourquoi il compte |
| --- | --- |
| Une seule source par obligation | Évite les copies divergentes |
| Lecture par Archgate et par les humains | Même fichier pour l'outil et la revue |
| Contrôle automatique | La cohérence ne repose pas sur la mémoire |

**Options envisagées**

| Option | Source unique | Lisible par Archgate | Contrôlable |
| --- | --- | --- | --- |
| Registre Archgate séparé de la documentation | non | oui | oui |
| Registre unique dans l'architecture | oui | oui | oui |
| Décisions intégrées au texte arc42 | oui | non | non |
| Ne rien faire | non | non | non |

## Decision

**Statut : Accepté (2026-12-13).** Décideur : propriétaire du projet.

Tenir un registre unique dans `docs/architecture/adr/`, lu directement par Archgate. OpenSpec porte le comportement exigé, arc42 explique la structure, les ADR conservent les arbitrages, Archgate exécute les contraintes vérifiables. Chaque obligation a une seule source ; les autres supports y renvoient.

Un ADR se nomme `<PRÉFIXE>-<NNN>-<slug>.md`. Le préfixe est celui du domaine Archgate : ARCH, BE, FE, DATA, GEN ou SEC. Le numéro est séquentiel par préfixe et n'est jamais réutilisé. L'index est le [chapitre 9](../arc42/09-decisions.md). Seul le propriétaire change un statut proposé.

## Do's and Don'ts

### Do

- Reprendre la structure d'un ADR existant et l'ajouter à l'index avec son statut et sa date.
- Relier chaque exigence à ses preuves dans `docs/project/TRACEABILITY.md`.

### Don't

- Écrire un ADR dans `.archgate/adrs/` ou `docs/adr/`, ou un autre document dans `docs/architecture/adr/`.
- Citer un identifiant d'ADR absent du registre.
- Accepter une décision au cours d'une migration ou d'une génération.

## Consequences

### Positive

- Les outils et les lecteurs partagent les mêmes fichiers.
- L'identifiant indique le domaine de la décision.

### Negative

- Le format Archgate impose un en-tête et des titres anglais.

### Neutral

- `docs/adr/` ne contient qu'une table de correspondance pour les liens externes.
- Retour arrière : changer `paths.adrs` et déplacer les fichiers avec `git mv`.

## Compliance and Enforcement

### Automated Enforcement

- Règles bloquantes : `adr-id-matches-file-name`, `adr-heading-matches-title`, `adr-status-matches-index`, `adr-has-required-sections`, `registry-is-unique`, `adr-references-resolve`.
- `scripts/foundation/verify` exige que ces règles s'exécutent réellement.

### Manual Enforcement

- Vérifier en revue qu'une obligation n'est pas écrite deux fois.

### Validation de la décision

- Mesure : `archgate check --strict` réussit et les tests négatifs détectent chaque défaut.
- Remise en cause : abandon d'Archgate, ou format de registre incompatible d'une version ultérieure.

## References

- [Guide Archgate](../../developer/archgate.md) · [Guide OpenSpec](../../developer/openspec.md)
- Remplace : — · Remplacé par : —

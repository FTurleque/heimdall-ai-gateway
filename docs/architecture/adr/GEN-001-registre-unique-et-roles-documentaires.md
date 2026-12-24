---
id: GEN-001
title: Registre unique et rôles documentaires
domain: general
rules: false
---

# Registre unique et rôles documentaires

## Context

OpenSpec, arc42, les ADR et Archgate peuvent chacun porter la même obligation. Sans source désignée, les copies divergent et les outils lisent des registres différents.

Trois critères départagent les options : une seule source par obligation, pour éviter les copies divergentes ; un même fichier lu par Archgate et par la revue ; un contrôle automatique, pour que la cohérence ne repose pas sur la mémoire.

Options étudiées le 13 décembre 2026 et écartées :

- **Registre Archgate séparé de la documentation** — lisible par l'outil et contrôlable, mais il crée une seconde source.
- **Décisions intégrées au texte arc42** — source unique, mais ni lisible par Archgate ni contrôlable.
- **Ne rien faire** — ne répond à aucun des trois critères.

## Decision

**Statut : Remplacé (2026-12-24).** Remplacé par [GEN-002](GEN-002-registre-unique-et-gabarits.md), qui porte aussi ses règles automatiques. Accepté le 2026-12-13. Décideur : propriétaire du projet.

Tenir un registre unique dans `docs/architecture/adr/`, lu directement par Archgate. C'est la seule option qui satisfait les trois critères.

Chaque obligation a une seule source ; les autres supports y renvoient :

| Support | Rôle |
| --- | --- |
| OpenSpec | Porte le comportement exigé |
| arc42 | Explique la structure |
| ADR | Conservent les arbitrages |
| Archgate | Exécute les contraintes vérifiables |

Un ADR se nomme `<PRÉFIXE>-<NNN>-<slug>.md`. Le préfixe est celui du domaine Archgate : ARCH, BE, FE, DATA, GEN ou SEC. Le numéro est séquentiel par préfixe et n'est jamais réutilisé. L'index est le [chapitre 9](../arc42/09-decisions.md). Seul le propriétaire change un statut proposé.

Périmètre : `docs/`, `openspec/`, `.archgate/`. Hors périmètre : les registres des autres dépôts, cités avec le nom de leur projet.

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

### Risks

- **Limite** : aucune règle ne détecte une obligation écrite deux fois ; la revue humaine s'en charge.
- **Réévaluation** : abandon d'Archgate, ou format de registre incompatible d'une version ultérieure.
- **Retour arrière** : changer `paths.adrs` dans `.archgate/config.json` et déplacer les fichiers avec `git mv`.

## Compliance and Enforcement

### Automated Enforcement

`node scripts/foundation/verify.mjs --only=registry,rules,links` couvre tout le registre. Il échoue si une règle déclarée ne s'exécute pas.

| Règle bloquante de `GEN-001-registre-unique-et-roles-documentaires.rules.ts` | Ce qu'elle vérifie |
| --- | --- |
| `adr-id-matches-file-name` | Nom de fichier, identifiant et domaine concordent ; numéro unique |
| `adr-heading-matches-title` | Le titre de niveau 1 répète `title` |
| `adr-status-matches-index` | Statut et date identiques à ceux de l'index |
| `adr-has-required-sections` | Les six sections lues par Archgate sont présentes |
| `registry-is-unique` | Aucun registre concurrent ; dans le registre, seules les décisions et leurs règles, hors du dossier `gabarit/` |
| `adr-references-resolve` | Tout identifiant cité existe dans le registre |

`scripts/foundation/tests/negative.test.mjs` éprouve les contrôles des fondations sur des défauts volontaires.

### Manual Enforcement

- Vérifier en revue qu'une obligation n'est pas écrite deux fois.
- Preuve de réussite : `archgate check --strict` réussit et les tests négatifs détectent chaque défaut.

## References

- Changement OpenSpec : `completer-references` (H-27, statut du dossier `gabarit/`)
- Vues arc42 : [§9 Décisions](../arc42/09-decisions.md)
- Guides : [Archgate](../../developer/archgate.md) · [OpenSpec](../../developer/openspec.md)
- Remplace : — · Remplacé par : [GEN-002](GEN-002-registre-unique-et-gabarits.md)

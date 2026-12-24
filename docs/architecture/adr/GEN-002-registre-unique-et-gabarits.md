---
id: GEN-002
title: Registre unique, gabarits et rôles documentaires
domain: general
rules: true
---

# Registre unique, gabarits et rôles documentaires

## Context

OpenSpec, arc42, les ADR et Archgate peuvent chacun porter la même obligation. Sans source désignée, les copies divergent et les outils lisent des registres différents.

[GEN-001](GEN-001-registre-unique-et-roles-documentaires.md) fixe un registre unique et y interdit tout autre document qu'une décision. Le dossier `docs/architecture/adr/gabarit/` contient pourtant trois gabarits, que la règle `registry-is-unique` et `scripts/foundation/verify.mjs` admettent : le texte de la décision et son contrôle se contredisent (constat AUD-DOC-05).

### Critères de décision

- Une seule source par obligation, pour éviter les copies divergentes.
- Un même fichier lu par Archgate et par la revue.
- Un contrôle automatique, pour que la cohérence ne repose pas sur la mémoire.
- Des gabarits à portée de qui rédige une décision.

### Alternatives

- **Ne rien faire** — la décision en vigueur interdit un dossier que son contrôle admet.
- **Déplacer les gabarits hors du registre** — supprime la contradiction, mais éloigne les gabarits des décisions ; option non retenue par le propriétaire le 22 décembre 2026.
- **Registre Archgate séparé de la documentation** — lisible par l'outil, mais crée une seconde source (analyse du 13 décembre 2026).
- **Décisions intégrées au texte arc42** — source unique, mais ni lisible par Archgate ni contrôlable (analyse du 13 décembre 2026).

## Decision

**Statut : Accepté (2026-12-24).** Décideur : propriétaire du projet.

Tenir un registre unique dans `docs/architecture/adr/`, lu directement par Archgate. Il contient les décisions, leurs fichiers de règles et un seul dossier annexe, `gabarit/`, réservé aux gabarits d'ADR.

Chaque obligation a une seule source ; les autres supports y renvoient :

| Support | Rôle |
| --- | --- |
| OpenSpec | Porte le comportement exigé |
| arc42 | Explique la structure |
| ADR | Conservent les arbitrages |
| Archgate | Exécute les contraintes vérifiables |

Un ADR se nomme `<PRÉFIXE>-<NNN>-<slug>.md`. Le préfixe est celui du domaine Archgate : ARCH, BE, FE, DATA, GEN ou SEC. Le numéro est séquentiel par préfixe et n'est jamais réutilisé. L'index est le [chapitre 9](../arc42/09-decisions.md) ; il porte le statut courant de chaque décision. Seul le propriétaire change un statut proposé.

Périmètre : `docs/`, `openspec/`, `.archgate/`. Hors périmètre : les registres des autres dépôts, cités avec le nom de leur projet.

## Do's and Don'ts

### Do

- Partir d'un gabarit de `gabarit/` et ajouter la décision à l'index avec son statut et sa date.
- Relier chaque exigence à ses preuves dans `docs/project/TRACEABILITY.md`.

### Don't

- Écrire un ADR dans `.archgate/adrs/`, `docs/adr/` ou `gabarit/`.
- Placer dans `docs/architecture/adr/` un document qui n'est ni une décision, ni ses règles, ni un gabarit.
- Citer un identifiant d'ADR absent du registre.
- Accepter une décision au cours d'une migration ou d'une génération.

## Consequences

### Positive

- La décision et son contrôle automatique disent la même chose.
- Les outils et les lecteurs partagent les mêmes fichiers.
- L'identifiant indique le domaine de la décision.

### Negative

- Le format Archgate impose un en-tête et des titres anglais.
- Le registre contient des fichiers qui ne sont pas des décisions : les outils doivent ignorer `gabarit/`.

### Neutral

- `.archgate/adrs/` ne contient qu'une page de renvoi vers le registre.

### Risks

- **Décision rangée dans `gabarit/`** — ni la règle ni Archgate ne la voient ; la revue humaine la cherche.
- **Obligation écrite deux fois** — aucune règle ne la détecte ; la revue humaine s'en charge.
- **Réévaluation** : abandon d'Archgate, ou format de registre incompatible d'une version ultérieure.

### Réversibilité

Déplacer les gabarits et retirer l'exception de la règle suffit à revenir à un registre sans dossier annexe. Pour changer d'emplacement : modifier `paths.adrs` dans `.archgate/config.json` et déplacer les fichiers.

## Compliance and Enforcement

### Automated Enforcement

`node scripts/foundation/verify.mjs --only=registry,rules,links` couvre tout le registre. Il échoue si une règle déclarée ne s'exécute pas.

| Règle bloquante | Ce qu'elle vérifie |
| --- | --- |
| `adr-id-matches-file-name` | Nom de fichier, identifiant et domaine concordent ; numéro unique |
| `adr-heading-matches-title` | Le titre de niveau 1 répète `title` |
| `adr-status-matches-index` | Statut et date identiques à ceux de l'index |
| `adr-has-required-sections` | Les six sections lues par Archgate sont présentes |
| `registry-is-unique` | Aucun registre concurrent ; dans le registre, seules les décisions et leurs règles, hors du dossier `gabarit/` |
| `adr-references-resolve` | Tout identifiant cité existe dans le registre |

`scripts/foundation/tests/negative.test.mjs` éprouve les contrôles des fondations sur des défauts volontaires.

### Manual Enforcement

- Vérifier en revue qu'une obligation n'est pas écrite deux fois et que `gabarit/` ne contient que des gabarits.
- Preuve de réussite : `archgate check --strict` réussit et les tests négatifs détectent chaque défaut.

## References

- Changement OpenSpec : `completer-references` (H-27)
- Vues arc42 : [§9 Décisions](../arc42/09-decisions.md)
- Guides : [Archgate](../../developer/archgate.md) · [OpenSpec](../../developer/openspec.md)
- Remplace : [GEN-001](GEN-001-registre-unique-et-roles-documentaires.md) · Remplacé par : —

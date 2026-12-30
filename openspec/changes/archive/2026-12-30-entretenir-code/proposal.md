# Proposal

## Why

[Existant vérifié] SonarQube relève sept remarques sur la pull request 115. Le superviseur de code en relève 160 au commit relu le 29 décembre 2026, dans un rapport local hors de Git. La plupart ne demandent aucune modification. Le design les trie une par une.

| Retenu | Source |
| --- | --- |
| Contrôle de traçabilité de `scripts/foundation/verify.mjs`, complexité 18 pour 15 | SonarQube, S3776 |
| Boucle de `benchmarks/h50.mjs`, condition étrangère à son compteur | SonarQube, S1994 |
| Gabarits imbriqués de `benchmarks/src/rapport-pieges.mjs` | SonarQube, S4624 |
| Trois listes de recherche, dans `benchmarks/src/lectures.mjs` et `scripts/foundation/verify.mjs` | SonarQube, S7776 |
| `controlCandidate` de `benchmarks/src/controls.mjs`, 122 lignes, complexité 38 | Superviseur |

## What Changes

- Découper `traceability` et `controlCandidate` en fonctions qui ont chacune un seul contrôle.
- Écrire l'échauffement de `benchmarks/h50.mjs` comme une boucle bornée par son nombre d'essais.
- Sortir le gabarit imbriqué de `doubtText`, et chercher dans un `Set` les trois listes signalées.
- Ne changer ni message, ni ordre, ni statut, ni texte publié.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Aucun comportement ne change.

### Modified Capabilities

Aucune.

## Hors périmètre

- La passerelle Java, `.claude/`, le contrat HTTP et les relevés publiés.
- Tout signalement classé « non » dans le design, dont `benchmarks/src/stats.mjs:39` et `benchmarks/h10.mjs`.

## Impact

- **Type et jalon** : entretien, audit
- **Parties touchées** : Contrôles et CI, Banc de mesure
- **Application et opérations** : aucune
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun
- **ADR** : aucun
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-57. Sans dépendance ; précède H-56, qui modifie aussi `benchmarks/h50.mjs` et `benchmarks/src/lectures.mjs`
- **Documentation durable** : aucune page ne décrit ces fonctions internes

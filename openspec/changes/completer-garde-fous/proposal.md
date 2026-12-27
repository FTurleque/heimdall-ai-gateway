# Proposal

## Why

L'audit du dépôt au commit `723c00f` (rapport hors dépôt) relève quatre écarts dans les garde-fous des assistants et un dans leurs consignes. Chacun est relu sur `main` au commit `c6fb1f6`.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-QUA-08 | Faible | `git push origin +branche` force le push. `judgePush` de `.claude/hooks/rules-bash.mjs` retire le `+` et ne refuse que `--force` et `-f` |
| AUD-SEC-17 | Faible | `archivesPlannedChange` juge le dernier des dossiers courants possibles : une commande qui change de dossier peut archiver ailleurs que dans le worktree de la campagne, sans confirmation |
| AUD-SEC-18 | Faible | `approvedPlan` lit l'accord tant que le worktree existe, même quand tous les changements du plan sont archivés |
| AUD-SEC-19 | Faible | Un manifeste écrit par le shell demande confirmation sans montrer les ADR de `authorized_files`, que `.claude/README.md` dit affichés |
| AUD-DOC-28 | Faible | Aucune consigne ne donne la commande de vérification de `prototypes/java-client/`. La liste `--only` du skill `heimdall-verification` omet `versions`. La porte « avant la fin de H-10 », franchie, est écrite dans sept fichiers de `.claude/`. ARCH-009 à ARCH-012 n'y sont pas cités |

## What Changes

- Refuser un push dont une référence commence par `+`.
- Demander confirmation d'un archivage dès qu'un des dossiers courants possibles sort du worktree de la campagne.
- Faire cesser l'accord d'une campagne quand tous ses changements sont archivés.
- Refuser l'écriture par le shell d'un manifeste qui porte un accord, et renvoyer vers l'édition, qui affiche les ADR ouverts.
- Compléter les consignes : client Java, contrôle `versions`, portes et ADR en vigueur.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Seuls les garde-fous et les consignes changent.

### Modified Capabilities

Aucune.

## Hors périmètre

- Contenir un attaquant qui dispose du shell : les angles restants sont écrits dans `.claude/README.md`.
- Les règles de permission du poste, hors du dépôt.

## Impact

- **Type et jalon** : outillage, audit
- **Parties touchées** : Garde-fous des assistants
- **Application et opérations** : aucune
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun
- **ADR** : aucun ; GEN-002 (accepté) régit le registre protégé
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-46. Sans dépendance
- **Documentation durable** : `.claude/README.md`

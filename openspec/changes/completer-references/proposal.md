# Proposal

## Why

L'audit du 19 décembre 2026 (commit `67ab1d2`, rapport hors dépôt) relève des références absentes, périmées ou contradictoires. Aucune ne bloque un usage ; ensemble, elles obligent à lire le code pour configurer la passerelle ou rejouer une mesure.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-DOC-05 | Faible | `docs/architecture/adr/gabarit/` contient trois gabarits. GEN-001 (accepté) interdit tout autre document que des ADR dans le registre ; sa règle automatique et `verify` admettent pourtant ce dossier |
| AUD-DOC-06 | Faible | ARCH-003 et ARCH-005 (acceptés) citent comme « proposés » ARCH-002 et SEC-001, acceptés depuis ; un commentaire d'`application.properties` fait de même pour SEC-001 |
| AUD-DOC-11 | Faible | « H-01 à H-18 » dans `README.md`, `docs/ROADMAP.md`, le skill de routage et l'agent superviseur |
| AUD-DOC-12 | Faible | `docs/etude/exploitation.md` décrit le démarrage, mais `HEIMDALL_PORT`, `HEIMDALL_ENGINE_MODEL`, `HEIMDALL_ENGINE_INSTRUCTION`, `HEIMDALL_MAX_WAIT` et `HEIMDALL_MAX_TOTAL` ne figurent dans aucune page |
| AUD-DOC-13 | Faible | `docs/benchmarks/README.md` s'intitule « Banc de mesure M0 » et ne cite pas les scripts de `docs/benchmarks/m2/` |
| AUD-DOC-14 | Faible | `.archgate/lint/README.md` est le texte anglais d'origine et cite des fichiers absents ; `docs/architecture/README.md` attend encore un constat du rendu sur GitHub. La mémoire `.claude/agent-memory/archgate-developer/` n'est pas orpheline : c'est celle de l'agent du plugin Archgate du poste ; rien ne le dit |

[Décision] Pour AUD-DOC-05, le propriétaire garde les gabarits dans le registre et demande un nouvel ADR (22 décembre 2026).

## What Changes

- Proposer un nouvel ADR (préfixe GEN), qui remplace GEN-001 et admet `gabarit/`.
- Dire où se lit le statut courant d'un ADR.
- Écrire la référence de configuration de la passerelle.
- Corriger les libellés, le guide du banc et les résidus d'outillage.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Le changement est documentaire.

### Modified Capabilities

Aucune.

## Hors périmètre

- Réécrire ARCH-003, ARCH-005 ou GEN-001 : un ADR accepté est figé.
- Déplacer les scripts de `docs/benchmarks/m2/`.
- Une documentation pour un usage en production : le dépôt n'en livre aucune.

## Impact

- **Contrats et clients** : aucun
- **ADR** : GEN-001 (accepté) ; un nouvel ADR (préfixe GEN) à rédiger au statut proposé
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-27. Dépend de H-23 et H-25 (configuration décrite) et de H-26 (mêmes pages)
- **Documentation durable** : `docs/developer/archgate.md`, `docs/etude/exploitation.md`, `docs/benchmarks/README.md`

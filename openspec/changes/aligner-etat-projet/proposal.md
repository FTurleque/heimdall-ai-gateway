# Proposal

## Why

L'audit du 19 décembre 2026 (commit `67ab1d2`, rapport hors dépôt) relève que les pages d'état ne disent pas la même chose que les rapports qu'elles citent. Un lecteur ne sait pas si l'opération vectorielle a été essayée sur un moteur réel, ni quels risques restent ouverts.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-DOC-02 | Moyenne | `docs/project/STATUS.md`, `docs/etude/backlog.md`, `docs/etude/integration.md` et les chapitres arc42 03, 05, 06 et 08 annoncent « sans essai avec Ollama réel » ; `docs/benchmarks/m2/essai-reel-vecteurs.md` publie cet essai. `STATUS.md` dit la branche non fusionnée ; la PR 38 l'est. Le backlog dit 4.3 ouverte ; elle est cochée |
| AUD-DOC-07 | Moyenne | `openspec/config.yaml`, lu à chaque rédaction d'artefact, dit H-10 « exécuté sans être clos : aucun code M2 » ; `STATUS.md` dit H-10 terminé. `contrat-vectoriel/proposal.md` répète cette attente |
| AUD-DOC-08 | Moyenne | `docs/architecture/risks/register.md` : aucun état par entrée ; la plupart des échéances désignent des tâches terminées ; D-03 demande des workflows qui existent ; D-04 manque |
| AUD-DOC-04 | Faible | `STATUS.md` annonce 17 tests négatifs et 58 tests du banc ; l'audit en compte 19 et 61 |
| AUD-DOC-09 | Faible | `docs/architecture/quality/scenarios.md` donne QS-04 et QS-08 « non vérifiés » alors que T08 et T10 ont des preuves partielles |
| AUD-DOC-10 | Faible | `README.md` et `STATUS.md` disent « M1 ouvert » ; `docs/ROADMAP.md` dit ses quatre preuves réunies |
| AUD-DOC-15 | Faible | `documents()` de `scripts/foundation/verify.mjs` ne lit pas `.claude/` : ses liens et diagrammes ne sont pas contrôlés |

## What Changes

- Contrôler les liens de `.claude/`.
- Aligner les pages d'état et arc42 sur les rapports publiés, par renvoi.
- Donner un état à chaque risque et à chaque dette.
- Retirer de la configuration OpenSpec tout état recopié.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Le changement corrige des documents et le périmètre d'un contrôle.

### Modified Capabilities

Aucune.

## Hors périmètre

- Générer les chiffres de `STATUS.md` depuis la CI (AUD-DOC-18, information) : dater et lier chaque chiffre suffit.
- Réécrire un ADR ou un changement archivé.
- Changer une mesure ou un statut de la matrice sans preuve nouvelle.

## Impact

- **Contrats et clients** : aucun
- **ADR** : aucun modifié
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-26. Dépend de H-21 (chiffres des tests) et de H-25 (vecteurs et dette D-06)
- **Documentation durable** : les pages citées

# Design

**Profil** : court

## Context

Les constats et leurs sources sont dans `proposal.md`. Aucun comportement exécutable ne change.

## Goals / Non-Goals

**Goals:** chaque passage dit ce que sa source prouve.

**Non-Goals:** produire une mesure nouvelle.

## Composants et contrats

Non applicable : prose seulement.

## Vues du changement

Non applicable : profil court, aucune structure ni aucun enchaînement modifié.

## Decisions

- **D1 — QS-01 reprend la formulation de R-05.** Le même fait se lit de la même façon dans les deux pages.
- **D2 — Les consignes d'assistants renvoient à `STATUS.md`.** Recopier l'état d'une tâche le périme. Écarté : remplacer « cadrage » par « terminé », qui se périmerait aussi.

## Sécurité et confidentialité

QS-01 ne promet que ce qui est observé (SEC-001).

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable.

## Vérification

`node scripts/foundation/verify.mjs`, `node --test ".claude/hooks/tests/*.test.mjs"` et relecture de chaque passage face à sa source.

## Migration Plan

Aucune route touchée. Retour arrière : annuler le commit.

## Risks / Trade-offs

Aucun identifié.

## Open Questions

Aucune.

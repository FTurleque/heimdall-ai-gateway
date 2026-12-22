# Design

## Context

Besoin et preuves : `proposal.md`. Règle applicable : une affirmation d'état cite sa preuve et ne recopie pas le rapport (`.claude/rules/documentation.md`).

## Goals / Non-Goals

**Goals:** un fait, une source ; un lecteur obtient le même état quelle que soit la page d'entrée.

**Non-Goals:** réorganiser la documentation.

## Composants et contrats

| Information | Source unique | Pages qui y renvoient |
| --- | --- | --- |
| Résultat de l'essai vectoriel | `docs/benchmarks/m2/essai-reel-vecteurs.md` | état, backlog, intégration, arc42 03, 05, 06, 08, scénarios |
| État des jalons | `docs/project/STATUS.md` | README, feuille de route, configuration OpenSpec |
| Statut d'une exigence | `docs/project/TRACEABILITY.md` | scénarios qualité |

## Flux et états

Non applicable : aucun flux.

## Decisions

- **D1 — Étendre `documents()` à `.claude/` avant les corrections**, sauf `worktrees/`, qui contient des copies du dépôt. Les corrections suivantes sont alors contrôlées.
- **D2 — Citer le rapport, sans ses chiffres.** Une page d'état dit « essayé sur Ollama réel, profil GPU qualifié », avec le lien. Les points indéterminés du rapport restent indéterminés.
- **D3 — Un chiffre de test porte sa date et son job.** Il décrit une exécution, pas l'état permanent du dépôt.
- **D4 — `openspec/config.yaml` renvoie à `STATUS.md`** et ne garde que les règles stables. Écarté : corriger la phrase, qui se périmerait de nouveau.
- **D5 — Trois états au registre : ouvert, clos, accepté**, avec la preuve ou la raison. Une échéance passée sans preuve se remplace par un événement à venir. Un identifiant n'est jamais réutilisé : D-04 reste vacant et le registre le dit.
- **D6 — QS-04 et QS-08 deviennent « Partiel »**, avec ce qui reste indéterminé : l'index d'une application pour T08, l'installation du porteur pour T10.

## Sécurité et confidentialité

Non applicable : aucune donnée nouvelle.

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-DOC-15 | `verify --only=links,mermaid` et test négatif sur un lien cassé dans `.claude/` |
| AUD-DOC-02, AUD-DOC-07, AUD-DOC-10 | Recherche des formulations contredites : aucune occurrence hors archives |
| AUD-DOC-04 | Lien vers le job du commit cité |
| AUD-DOC-08, AUD-DOC-09 | Relecture par un agent indépendant : chaque état a sa preuve |

## Migration Plan

Une PR documentaire. Retour : annuler les commits. Le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Les pages dérivent de nouveau] → moins de copies ; le test de lecture de `STATUS.md` (H-22) protège la porte H-10.
- [Un risque clos à tort] → clôture seulement avec un lien ; exposition validée par le propriétaire.

## Open Questions

- [Question] Raison de l'absence de D-04 : à chercher dans l'historique Git ; sans trace, écrire « Non déterminé ».

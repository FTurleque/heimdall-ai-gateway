# Design

## Context

Besoin et preuves : `proposal.md`.

## Goals / Non-Goals

**Goals:** un échec planifié a un destinataire et une suite écrite.

**Non-Goals:** changer un workflow ou un seuil.

## Composants et contrats

| Fichier | Changement |
| --- | --- |
| `docs/project/STATUS.md` | Ligne H-21 : preuve pour `planifie.yml` |
| `docs/developer/controles.md` | Destinataire d'un échec et conduite à tenir |
| `docs/etude/backlog.md` | Ligne H-28 |

## Flux et états

Non applicable : aucun flux nouveau.

## Decisions

- **D1 — S'appuyer sur la notification de GitHub.** GitHub avertit d'un échec planifié le dernier compte qui a modifié la ligne `cron`. Écarté : un travail qui ouvre un ticket, avec un droit d'écriture sur le dépôt pour un contrôle que chaque PR rejoue en partie.
- **D2 — Citer une exécution, sans recopier ses chiffres.**

## Sécurité et confidentialité

Aucun droit nouveau dans les workflows.

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-TST-10 | Pages mises à jour, `verify --only=links` |

## Migration Plan

Une PR. Retour : annuler les commits. Aucun client n'est concerné : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Les notifications du compte peuvent être désactivées] → la page dit où les régler et comment lire la dernière exécution.

## Open Questions

Aucune.

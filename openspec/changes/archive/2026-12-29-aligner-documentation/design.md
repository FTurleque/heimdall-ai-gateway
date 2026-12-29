# Design

**Profil** : court

## Context

[Existant vérifié] Les écarts naissent de l'ajout de capacités dont la page propre est juste (`docs/architecture/diagrams/local-generation.md`, arc42 §6.9 et §6.10), alors que les pages d'entrée gardent l'état de M1. Besoin et emplacements : `proposal.md`.

## Goals / Non-Goals

**Goals:** qu'une affirmation d'état ait une seule source, et que les autres pages y renvoient.

**Non-Goals:** réécrire le dossier arc42.

## Composants et contrats

| Sujet | Source unique | Pages qui y renvoient |
| --- | --- | --- |
| État d'une tâche | `docs/project/STATUS.md` | `README.md`, `docs/ROADMAP.md`, `docs/etude/backlog.md` |
| Opérations livrées | arc42 §5.2 | arc42 01, 03, 04, `README.md` |
| Codes d'erreur et leur ordre | `docs/api/heimdall.yaml` | arc42 08, `docs/etude/integration.md` |
| Chiffres de contrôle | Exécution de `controles.yml` liée | `docs/project/STATUS.md` |
| Statut d'un ADR | `docs/architecture/arc42/09-decisions.md` | scénarios, registre des risques |

## Vues du changement

Profil court : aucun comportement exécutable ne change. Les diagrammes existants dont une signature est périmée se corrigent sur place, dans `docs/architecture/diagrams/` ; aucune vue nouvelle ne s'ajoute.

## Decisions

- **D1 — Décrire l'état présent.** « Fusionné par la PR n » remplace « livraison par la campagne ». Écarté : garder les deux, ce qui fait douter du premier.
- **D2 — Passer en dernier.** Les changements H-48 à H-50 modifient le code que ces pages décrivent.
- **D3 — Déclarer 500 dans le contrat avec le schéma réellement rendu**, relevé par un test avant l'écriture. Écarté : le promettre d'après le code lu.
- **D4 — Dater les chiffres de contrôle** et lier leur exécution. Écarté : un contrôle automatique des chiffres, qui échouerait à chaque test ajouté.

## Sécurité et confidentialité

Aucun contenu, jeton ni chemin personnel. `Server-Timing` ne porte que des durées ; le contrat le dit.

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable : aucun journal ne change.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-DOC-21, 23, 24, 25, 27, 29, 31 | Relecture contre la source du tableau, `verify --only=links,versions` |
| AUD-DOC-26 | Signatures comparées au code Java, `verify --only=mermaid` |
| AUD-DOC-30 | `verify --only=openapi,versions` ; test de contrat qui lit l'en-tête et provoque une erreur imprévue |

Aucun contrôle ne juge le sens d'une phrase : une relecture indépendante lit chaque page modifiée.

## Migration Plan

Fusionner. Retour : annuler les commits. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Pages périmées de nouveau] → D2, et la source unique du tableau.
- [Diff trop large pour une relecture] → relecture page par page, par groupe de tâches.

## Open Questions

Aucune.

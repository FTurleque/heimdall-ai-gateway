# Design

## Context

Commandes de référence : `docs/developer/controles.md`. [Existant vérifié] `.github/` contient des gabarits et aucun workflow. `verify` échoue si la branche de base est absente : l'analyse Archgate exige tout l'historique.

## Goals / Non-Goals

**Goals:** rejouer en CI exactement les commandes locales ; bloquer une fusion en cas d'échec.

**Non-Goals:** créer un contrôle qui n'existe pas en local.

## Composants et contrats

| Workflow | Déclencheur | Contrôles |
| --- | --- | --- |
| `controles.yml` | pull request, `main` | fondations et tests négatifs, banc, `mvn verify`, Gitleaks |
| `planifie.yml` | hebdomadaire, manuel | PIT, SBOM, OWASP Dependency-Check |
| `dependabot.yml` | hebdomadaire | Maven, npm, pip, actions |

## Flux et états

Non applicable : enchaînement linéaire de commandes, sans état.

## Decisions

- **D1 — Appeler les scripts du dépôt**, sans logique dans le YAML. Écarté : recopier les commandes, qui divergeraient du local.
- **D2 — Windows et Linux pour les fondations**, Linux seul pour Maven et le banc. Raison : les scripts `setup` et `verify` ont deux variantes.
- **D3 — Épingler les actions par empreinte** et limiter `permissions` à `contents: read`.
- **D4 — Une analyse indisponible rend le contrôle indéterminé**, jamais réussi : la base de vulnérabilités absente fait échouer le travail planifié, pas les pull requests.

## Sécurité et confidentialité

Aucun secret n'est requis par les contrôles de pull request. Une clé d'API pour la base NVD, si elle est utilisée, reste un secret du dépôt, lu par le seul travail planifié. Les rapports publiés ne contiennent ni chemin personnel ni contenu.

## Concurrence et admission

Une exécution par branche ; la plus récente annule la précédente.

## Observabilité

Rapports JUnit, JaCoCo, SpotBugs et PIT conservés comme artefacts, même en échec.

## Vérification

Un défaut volontaire par contrôle, sur une branche dédiée jamais fusionnée : le contrôle visé doit échouer, et lui seul.

## Migration Plan

Fusionner les workflows, puis rendre les contrôles obligatoires dans les règles de la branche `main`. Retour : retirer l'obligation, puis supprimer les workflows. Aucun fournisseur n'est en service : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Durée de la CI] → PIT et vulnérabilités hors des pull requests.
- [Installation d'Archgate] → empreinte vérifiée par `setup`, comme en local.

## Open Questions

- Quel délai de conservation des rapports ?

# Design

## Context

Contrat actuel de MINOS : `docs/etude/integration.md`. Contrat vectoriel : `openspec/changes/archive/2026-12-23-contrat-vectoriel/`.

## Goals / Non-Goals

**Goals:** une bascule réversible, prouvée sur copie.

**Non-Goals:** améliorer la pertinence de MINOS.

## Composants et contrats

| Bloc | Emplacement | Responsabilité |
| --- | --- | --- |
| Fournisseur HEIMDALL | MINOS | Jeton, destination approuvée, lot et signature |
| Contrôle de signature | MINOS | Comparaison avant lecture ou écriture |
| Essais de compatibilité | HEIMDALL, banc | Corpus synthétique et rapport |

## Flux et états

### Dans quel ordre basculer ?

Portée : cible · Exigences : MIN-01, MIN-02, MIN-04

```mermaid
stateDiagram-v2
    [*] --> Initial
    Initial --> Copie: copier l'index, relever la signature
    Copie --> Qualifiee: signature égale et résultats comparés
    Copie --> Initial: écart inexpliqué
    Qualifiee --> Active: bascule du couple lecteur et index
    Active --> Initial: retour par configuration
```

Le couple lecteur et index bascule ensemble : jamais l'un sans l'autre. Si le modèle change, la copie est un index parallèle réindexé, avec sa propre signature.

## Decisions

- **D1 — Fournisseur dédié**, à côté de l'existant. Écarté : ajouter HEIMDALL aux destinations du fournisseur Ollama, qui affaiblirait son contrôle.
- **D2 — Copie de l'index, pas réécriture** (DATA-001, proposé).
- **D3 — Comparer les dix premiers résultats** sur des requêtes de référence et expliquer chaque écart, comme le prévoit `docs/etude/integration.md`.

## Sécurité et confidentialité

Les extraits de code ne vont que vers une destination approuvée. Le jeton vient de l'environnement. Les rapports ne citent aucun extrait de code privé : les requêtes de référence portent sur un dépôt synthétique.

## Concurrence et admission

L'indexation complète est un lot long : elle passe par la file de MINOS et ne doit pas retarder les résumés d'ARGOS (ISO-02).

## Observabilité

Nombre de vecteurs, signature, durée et issue, côté MINOS.

## Vérification

| Exigence | Preuve |
| --- | --- |
| MIN-01, MIN-02, MIN-03 | Tests dans le dépôt MINOS |
| MIN-04 | Essai T10, requêtes rejouées avant et après |

## Migration Plan

Copier l'index, qualifier, geler brièvement les écritures ou rattraper leur journal, puis basculer. Retour au fournisseur direct : rétablir la configuration et l'index initiaux, puis rejouer les écritures intervenues entre-temps.

## Risks / Trade-offs

- [Stockage doublé] → temporaire, jusqu'à la fin de la qualification.
- [Écritures pendant la bascule] → gel court ou journal rejoué.

## Open Questions

- [Question] L'index de MINOS enregistre-t-il déjà de quoi reconstituer sa signature ? Réponse par lecture du schéma pgvector.

# Design

## Context

Contrats actuels de JARVIS : `docs/etude/integration.md` (vecteurs `nomic-embed-text` en 768 dimensions, lots de 32). Contrat vectoriel : `openspec/changes/archive/2026-12-23-contrat-vectoriel/`.

## Goals / Non-Goals

**Goals:** isoler la migration des vecteurs de tout le reste.

**Non-Goals:** changer les réponses de JARVIS.

## Composants et contrats

| Bloc | Emplacement | Responsabilité |
| --- | --- | --- |
| Option de vecteurs | JARVIS | Choisir le fournisseur, indépendamment du texte |
| Collection parallèle | Qdrant de JARVIS | Porter la signature de son espace |
| Contrôle de lot | JARVIS | Nombre, ordre, dimension, valeurs finies |

## Flux et états

Non applicable : même enchaînement que `openspec/changes/qualification-minos/design.md`, avec une collection parallèle à la place de la copie d'index.

## Decisions

- **D1 — Collection parallèle** : la collection initiale n'est jamais réécrite (DATA-001, proposé).
- **D2 — La signature remplace la version constante** comme identité de l'espace.
- **D3 — Deux options séparées** pour les vecteurs et le texte : une bascule n'entraîne pas l'autre.
- **D4 — Corriger le vecteur ignoré avant la bascule.** Ce défaut existe sans HEIMDALL : sa correction profite à JARVIS dans tous les cas.

## Sécurité et confidentialité

Les documents restent sur le poste. Les requêtes de référence utilisent des documents synthétiques.

## Concurrence et admission

La réindexation est un lot long, soumis à la file de JARVIS (ISO-02).

## Observabilité

Nombre de points par collection, signature, lots échoués.

## Vérification

| Exigence | Preuve |
| --- | --- |
| JAR-01, JAR-02, JAR-03 | Tests dans le dépôt JARVIS |
| JAR-04 | Essai T10, questions rejouées avant et après |

## Migration Plan

Créer la collection parallèle, réindexer, comparer les réponses, puis changer la collection lue. Retour au fournisseur direct : désactiver l'option et relire la collection initiale.

## Risks / Trade-offs

- [Durée de la réindexation] → mesurer sur un échantillon avant de tout lancer.
- [Documents ajoutés pendant la migration] → écrire dans les deux collections, ou rejouer les ajouts.

## Open Questions

- [Question] Les lots de 32 tiennent-ils dans la borne fixée par `contrat-vectoriel` ?

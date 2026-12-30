# Design

**Profil** : complet

## Context

[Existant vérifié] `benchmarks/h10.mjs` relève les connexions des processus Windows ; une connexion courte peut échapper à un relevé périodique.

Exigences : `openspec/changes/non-sortie-windows/specs/`.

## Goals / Non-Goals

**Goals:** un essai qui échouerait si une sortie était possible, sans envoyer un seul octet hors du poste.

**Non-Goals:** surveiller les sorties après la mise en service.

## Composants et contrats

Une règle de pare-feu bloque et consigne les sorties des exécutables Java et Ollama hors de `127.0.0.0/8` et `::1` ; le propriétaire la pose et la retire. `benchmarks/src/sortie.mjs` lit son journal sans publier d'adresse.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Séquence | UML | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Classes | UML | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| États | UML | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Activité | flowchart, adaptation UML | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Paquets | flowchart, adaptation UML | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Déploiement | C4 | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Contexte | C4 | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |
| Stockage | entité-relation | Non applicable : aucun élément ne change au-delà de ceux de `non-sortie-reseau` | — | — | — |

## Decisions

- **D1 — Pare-feu posé par le propriétaire.** La règle demande une élévation. Écarté : débrancher le poste du réseau, qui empêche la sortie sans dire si elle est tentée.

## Sécurité et confidentialité

Textes du corpus synthétique ; aucune adresse du poste publiée.

## Concurrence et admission

Aucun changement de la passerelle.

## Observabilité

Le verdict nomme ce qui manque : essai, témoin ou opération.

## Vérification

| Exigence | Preuve |
| --- | --- |
| EGR-02 | Recette Windows, règle posée par le propriétaire ; journal du pare-feu compté |

Le journal du pare-feu ne voit que le protocole IP du poste ; une sortie par un autre processus, à la demande du moteur, reste invisible. Le rapport écrit cette limite.

## Migration Plan

Rien à déployer. Retour : retirer la règle de pare-feu.

## Risks / Trade-offs

- [Règle de pare-feu oubliée après l'essai] → la recette vérifie son retrait et le dit.

## Open Questions

Aucune.

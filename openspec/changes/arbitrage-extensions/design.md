# Design

## Context

[Existant vérifié] MORPHEUS interdit toute dépendance à un client d'IA par sa règle `no-llm-client-dependency`. NEXUS fonctionne sans IA, avec un contexte déterministe (`docs/etude/integration.md`).

## Goals / Non-Goals

**Goals:** trois réponses indépendantes et sourcées.

**Non-Goals:** trouver un usage à HEIMDALL.

## Composants et contrats

| Extension | Bénéfice à prouver | Mode autonome à garder | Motif de refus |
| --- | --- | --- | --- |
| Interface web | Une tâche d'exploitation fréquente, plus longue en ligne de commande | Configuration par fichier | Aucune tâche fréquente relevée |
| Compression pour NEXUS | Contexte plus court à réponses équivalentes | Contexte non compressé | Une référence perdue |
| Rédaction pour MORPHEUS | Temps gagné sur une spécification relue par un humain | Contrôles déterministes inchangés | Dépendance introduite dans un contrôle |

## Flux et états

Non applicable : trois évaluations indépendantes, sans enchaînement entre elles.

## Decisions

- **D1 — Une décision par extension.** Écarté : une décision globale, qui ferait passer la plus faible avec la plus forte.
- **D2 — Refus par défaut** en l'absence de bénéfice mesuré.
- **D3 — MORPHEUS garde sa règle** : une aide éventuelle vit hors de ses contrôles.

## Sécurité et confidentialité

Une interface web ajoute une surface d'accès : la retenir exigerait authentification et analyse de menaces dans son propre changement.

## Concurrence et admission

Non applicable : aucun service modifié.

## Observabilité

Non applicable : aucun service modifié.

## Vérification

Un rapport d'essai par extension, sur données synthétiques, avec la mesure du bénéfice et la preuve du mode autonome.

## Migration Plan

Rien n'est déployé. Les essais se font sur des copies ; les applications gardent leur fonctionnement et leur fournisseur direct.

## Risks / Trade-offs

- [Étude qui s'étire] → une extension sans utilisateur identifié est refusée sans essai.

## Open Questions

- [Question] Quelles tâches d'exploitation le propriétaire répète-t-il ? Réponse par l'usage de M1 et M2.

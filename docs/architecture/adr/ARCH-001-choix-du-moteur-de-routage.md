---
id: ARCH-001
title: Choix du moteur de routage
domain: architecture
rules: false
---

# Choix du moteur de routage

## Context

Le partage direct d'Ollama fonctionne, mais il manque un contrôle commun des clients : refuser une demande, borner l'attente, attribuer la consommation.

**Critères de décision**

| Critère | Poids | Ce qu'il mesure |
| --- | --- | --- |
| Maintenance | 30 % | Heures et mise à jour sans correctif local |
| Mémoire additionnelle | 25 % | Place laissée aux autres outils du poste |
| Compatibilité des clients | 20 % | Contrat ARGOS intact |
| Latence ajoutée | 15 % | Surcoût face au témoin |
| Réversibilité | 10 % | Retour direct par configuration |

Notes et règle de départage : [comparatif](../../etude/comparatif.md).

**Options envisagées**

| Option | Contrôles obligatoires en M0 | Limite principale |
| --- | --- | --- |
| Ne rien faire : Ollama direct | Témoin | Aucune identité ni attente bornée |
| LiteLLM Proxy | Réussis après configuration | 120 paquets Python, moteur non interrompu si le client abandonne |
| Portkey Gateway | Échoués | Aucune identité ni attente bornée dans l'édition testée |
| Passerelle Quarkus étroite | Réussis | Développement et maintenance complets |

Une architecture hybride empile deux politiques à synchroniser.

## Decision

**Statut : Proposé (2026-12-13).** Décideur : propriétaire du projet.

Comparer les quatre chemins en M0 sur le même moteur. Limiter le prototype spécifique à un processus Quarkus et un seul cas d'usage.

Orientation soumise au propriétaire : garder Ollama direct tant que le besoin de contrôle par client n'est pas confirmé ; s'il l'est, retenir la passerelle Quarkus. Le classement est suspendu : la maintenance, la compatibilité avec ARGOS et le retour arrière ne sont pas évalués.

## Do's and Don'ts

### Do

- Comparer des versions épinglées, sur le corpus gelé et avec la même charge.
- Suspendre le classement quand une mesure nécessaire manque.

### Don't

- Empiler deux passerelles pour le seul résumé.
- Traiter cette proposition comme un choix de pile acquis.

## Consequences

### Positive

- Le choix s'appuie sur des mesures rejouables.
- Une passerelle spécifique garde la maîtrise de la file et des données ; un proxy réutilisé réduit le code à maintenir.

### Negative

- Le prototype consomme du travail même si le projet s'arrête.
- Une passerelle spécifique ajoute une maintenance permanente.

### Neutral

- Ollama reste le moteur dans toutes les options.
- Retour arrière : chaque application rétablit son fournisseur direct par configuration.

## Compliance and Enforcement

### Automated Enforcement

- Aucun : la décision n'est pas prise.

### Manual Enforcement

- Relire le rapport M0 et les douze résumés.

### Validation de la décision

- Acceptation : rapport M0 complet, classement reproductible et retour au fournisseur direct.
- Remise en cause : besoin avéré de budgets distants, arrêt de maintenance du produit retenu, ou partage direct jugé suffisant.
- Échéance de revue : avant tout travail M1.

## References

- [Résultats M0](../../benchmarks/m0/rapport-m0.md)
- Objectif : [§1.4](../arc42/01-introduction-objectifs.md) · Scénarios : [QS-02](../quality/scenarios.md#qs-02), [QS-07](../quality/scenarios.md#qs-07) · Risque : [R-01](../risks/register.md#r-01)
- Changement OpenSpec `m0-evaluation-passerelles`
- Remplace : — · Remplacé par : —

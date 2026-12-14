---
id: ARCH-001
title: Choix du moteur de routage
domain: architecture
rules: false
---

# Choix du moteur de routage

## Context

Le partage direct d'Ollama fonctionne, mais il manque un contrôle commun des clients : refuser une demande, borner l'attente, attribuer la consommation.

Le [relevé du 13 décembre 2026](../../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste) montre que ce contrôle ne répond à aucun besoin présent : ARGOS, MINOS et JARVIS ont chacune leur moteur, et seule ARGOS s'en sert, dans la limite de ses propres quotas.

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

**Statut : Remplacé (2026-12-14).** Remplacé par [ARCH-003](ARCH-003-reprise-jusqu-a-m1.md). Accepté le 2026-12-13. Décideur : propriétaire du projet.

Garder Ollama direct : chaque application appelle son moteur sans service intermédiaire. HEIMDALL n'est pas construit et le jalon M1 n'est pas lancé. Le banc et le prototype Quarkus restent dans le dépôt, sans usage en production.

La décision porte sur le besoin, pas sur un classement des produits : la maintenance, la compatibilité avec ARGOS et le retour arrière ne sont pas évalués. Si le besoin apparaît, la passerelle Quarkus est la première option à réexaminer.

## Do's and Don'ts

### Do

- Rouvrir la question quand deux applications utilisent un même moteur ; refaire d'abord le relevé d'usage.
- Comparer alors des versions épinglées, sur le corpus gelé et avec la même charge.

### Don't

- Commencer M1 sans un nouvel ADR.
- Traiter le prototype comme un choix de pile acquis.

## Consequences

### Positive

- Aucun service à exploiter ni à maintenir, aucun point de panne commun.
- Le choix s'appuie sur des mesures rejouables.

### Negative

- Aucun contrôle commun : identité, attente bornée et attribution restent à la charge de chaque application.
- Les moteurs séparés occupent chacun leur mémoire.

### Neutral

- Ollama reste le moteur dans toutes les options.
- Aucune application n'est modifiée.

## Compliance and Enforcement

### Automated Enforcement

- Aucun : l'absence de service ne se contrôle pas par une règle.

### Manual Enforcement

- Vérifier en revue qu'aucune tâche de M1 ne commence.

### Validation de la décision

- Preuve : relevé d'usage du rapport M0, une seule application active et aucun chevauchement entre applications.
- Remise en cause : deux applications sur un même moteur, besoin avéré de budgets distants, ou mémoire insuffisante avec des moteurs séparés.
- Échéance de revue : avant tout travail M1.

## References

- [Résultats M0](../../benchmarks/m0/rapport-m0.md)
- Objectif : [§1.4](../arc42/01-introduction-objectifs.md) · Scénarios : [QS-02](../quality/scenarios.md#qs-02), [QS-07](../quality/scenarios.md#qs-07) · Risque : [R-01](../risks/register.md#r-01)
- Changement OpenSpec `m0-evaluation-passerelles`
- Remplace : — · Remplacé par : ARCH-003

---
id: ADR-0001
title: ADR-0001 — Choix du moteur de routage
domain: architecture
rules: false
---

# ADR-0001 — Choix du moteur de routage

**Statut proposé** · 13 décembre 2026 · Responsable : propriétaire du projet

## Context

Le partage direct d'Ollama fonctionne, mais il manque un contrôle commun des clients : refuser une demande, borner l'attente, attribuer la consommation.

Options étudiées : conserver Ollama seul, intégrer LiteLLM Proxy, intégrer Portkey Gateway, développer une passerelle Quarkus étroite. Une architecture hybride empile deux politiques à synchroniser.

## Decision

Comparer les quatre chemins en M0 sur le même moteur. Limiter le prototype spécifique à un processus Quarkus et un seul cas d'usage.

## Do's and Don'ts

### Do

- Comparer des versions épinglées, sur le corpus gelé et avec la même charge.
- Suspendre le classement quand une mesure nécessaire manque.

### Don't

- Empiler deux passerelles pour le seul résumé.
- Traiter cette proposition comme un choix de pile acquis.

## Consequences

Un proxy réutilisé réduit le code à maintenir. Une double passerelle ajoute de la latence et deux politiques à synchroniser. Une passerelle spécifique garde la maîtrise de la file et des données, au prix de sa maintenance.

Retour arrière : chaque application rétablit son fournisseur direct par configuration.

Preuves M0 : LiteLLM et le prototype Quarkus passent les contrôles obligatoires, Portkey non. Le surcoût de latence est négligeable et les réponses sont identiques. La maintenance, la compatibilité avec ARGOS et le retour arrière ne sont pas évalués : le classement est suspendu.

Orientation soumise au propriétaire : garder Ollama direct tant que le besoin de contrôle par client n'est pas confirmé ; s'il l'est, retenir la passerelle Quarkus.

Conditions de révision : besoin avéré de budgets distants, arrêt de maintenance du produit retenu, ou partage direct jugé suffisant.

## Compliance and Enforcement

Acceptation : rapport M0 complet, classement reproductible et retour au fournisseur direct. Aucune règle Archgate : la décision n'est pas prise.

## References

- [Comparatif et règle de décision](../../etude/comparatif.md)
- [Résultats M0](../../benchmarks/m0/rapport-m0.md)
- Changement OpenSpec `m0-evaluation-passerelles`

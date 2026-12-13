---
id: ADR-0002
title: ADR-0002 — Traitement local et accès distant
domain: security
rules: true
---

# ADR-0002 — Traitement local et accès distant

**Statut proposé** · 13 décembre 2026 · Responsable : propriétaire du projet

## Context

Un modèle accessible sur un serveur local peut dépendre de services distants. Une application qui demande un traitement local ne doit pas découvrir après coup que son contenu a quitté le poste.

Options étudiées : repli distant automatique, accès distant par autorisation explicite, interdiction définitive du distant.

## Decision

Désactiver le cloud Ollama en M1. En M3 exiger une permission positive par client, tâche, catégorie de données et fournisseur. Appliquer la politique la plus restrictive.

## Do's and Don'ts

### Do

- Refuser quand la politique est absente ou illisible.
- Démarrer le moteur avec `OLLAMA_NO_CLOUD=1`.
- Garder une adresse de boucle locale comme valeur par défaut du moteur.

### Don't

- Basculer vers un service distant parce que le moteur local est en panne ou saturé.
- Déduire une autorisation de l'absence de règle.

## Consequences

Une panne réduit la disponibilité des résumés. Un repli automatique serait plus disponible mais violerait la contrainte de destination. Le client garde un mode dégradé.

Retour arrière : désactiver toutes les routes distantes pour revenir au profil local.

Conditions de révision : premier besoin distant documenté, ou changement du mode local d'Ollama.

## Compliance and Enforcement

Acceptation : tests sans accès extérieur, avec politique absente et moteur arrêté (T06).

Règle `engine-defaults-to-loopback` (avertissement) : la configuration du prototype ne désigne par défaut que la boucle locale. L'avertissement devient une erreur à l'acceptation.

## References

- [Concepts transversaux](../arc42/08-concepts-transversaux.md)
- [Recette T06](../../etude/validation.md)

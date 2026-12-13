---
id: ADR-0004
title: ADR-0004 — Compatibilité vectorielle
domain: data
rules: false
---

# ADR-0004 — Compatibilité vectorielle

**Statut proposé** · 13 décembre 2026 · Responsable : propriétaire du projet

## Context

Deux modèles de même dimension peuvent produire des espaces incompatibles. MINOS et JARVIS possèdent déjà des index.

Options étudiées : contrôle de la seule dimension, réécriture en place, signature versionnée avec migration parallèle.

## Decision

Associer une signature versionnée à chaque index et vérifier la signature des requêtes. Exiger une migration parallèle en cas de divergence.

## Do's and Don'ts

### Do

- Inclure dans la signature digest du modèle, dimension, normalisation, préparation des entrées, découpage et distance.
- Conserver l'ancien couple lecteur/index jusqu'à la fin de la qualification.

### Don't

- Conclure à la compatibilité parce que les dimensions sont égales.
- Mélanger deux espaces vectoriels dans une recherche.

## Consequences

Stockage temporaire supplémentaire. La réécriture en place empêcherait un retour immédiat.

Retour arrière : restaurer l'ancien couple lecteur/index.

Conditions de révision : changement de modèle, de découpage ou de moteur vectoriel.

## Compliance and Enforcement

Acceptation : rapport de pertinence, test de signature incompatible et restauration (T08). Aucune règle Archgate : aucun code vectoriel n'existe dans ce dépôt.

## References

- [Invariant de lecture et d'écriture](../../etude/integration.md)

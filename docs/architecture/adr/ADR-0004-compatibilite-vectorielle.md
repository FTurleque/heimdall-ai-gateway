# ADR-0004 — Compatibilité vectorielle

**Statut proposé** · 13 décembre 2026

## Contexte

Deux modèles de même dimension peuvent produire des espaces incompatibles.

## Décision proposée

Associer une signature versionnée à chaque index et vérifier la signature des requêtes. Exiger une migration parallèle en cas de divergence.

## Conséquences et alternative

Stockage temporaire supplémentaire. La réécriture en place empêcherait un retour immédiat.

## Acceptation et réversibilité

Rapport de pertinence, test de signature incompatible et restauration de l’ancien couple lecteur/index.

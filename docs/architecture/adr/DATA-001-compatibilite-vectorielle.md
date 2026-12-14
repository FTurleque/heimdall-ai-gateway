---
id: DATA-001
title: Compatibilité vectorielle
domain: data
rules: false
---

# Compatibilité vectorielle

## Context

Deux modèles de même dimension peuvent produire des espaces incompatibles. MINOS et JARVIS possèdent déjà des index.

**Critères de décision**

| Critère | Pourquoi il compte |
| --- | --- |
| Détection d'une incompatibilité | Une recherche fausse ne produit aucune erreur |
| Retour immédiat | Un index réécrit ne se restaure pas sans copie |
| Stockage | Deux index coexistent pendant la migration |

**Options envisagées**

| Option | Incompatibilité détectée | Retour immédiat | Stockage |
| --- | --- | --- | --- |
| Contrôle de la seule dimension | non | sans objet | inchangé |
| Réécriture en place | non | non | inchangé |
| Signature versionnée et migration parallèle | oui | oui | doublé temporairement |
| Ne rien faire | non | sans objet | inchangé |

## Decision

**Statut : Proposé (2026-12-13).** Décideur : propriétaire du projet.

Associer une signature versionnée à chaque index et vérifier la signature des requêtes. Exiger une migration parallèle en cas de divergence.

## Do's and Don'ts

### Do

- Inclure dans la signature digest du modèle, dimension, normalisation, préparation des entrées, découpage et distance.
- Conserver l'ancien couple lecteur/index jusqu'à la fin de la qualification.

### Don't

- Conclure à la compatibilité parce que les dimensions sont égales.
- Mélanger deux espaces vectoriels dans une recherche.

## Consequences

### Positive

- Une incompatibilité bloque avant toute écriture.

### Negative

- Stockage temporaire supplémentaire.

### Neutral

- Les index et leur pertinence restent chez les clients.
- Retour arrière : restaurer l'ancien couple lecteur/index.

## Compliance and Enforcement

### Automated Enforcement

- Aucun : ce dépôt ne contient aucun code vectoriel.

### Manual Enforcement

- Comparer les signatures avant toute bascule.

### Validation de la décision

- Acceptation : rapport de pertinence, essai de signature incompatible et restauration (T08).
- Remise en cause : changement de modèle, de découpage ou de moteur vectoriel.
- Échéance de revue : H-12.

## References

- [Invariant de lecture et d'écriture](../../etude/integration.md)
- Scénario : [QS-04](../quality/scenarios.md#qs-04)
- Remplace : — · Remplacé par : —

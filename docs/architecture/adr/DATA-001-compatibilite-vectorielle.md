---
id: DATA-001
title: Compatibilité vectorielle
domain: data
rules: false
---

# Compatibilité vectorielle

## Context

Deux modèles de même dimension peuvent produire des espaces incompatibles. Deux versions d'un moteur le peuvent aussi pour les mêmes poids, sans qu'aucun condensé du modèle change ([mesure](../../benchmarks/m2/signature-vectorielle.md)). MINOS et JARVIS possèdent déjà des index.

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

Associer à chaque index une signature composée de l'`id` rendu par le service, de la version de découpage, du préfixe de tâche et de la distance. L'`id` couvre le condensé du manifeste du modèle, la dimension, la normalisation, la préparation faite par le service et la version de référence du moteur. Comparer cette signature avant toute lecture et toute écriture. Sans signature, ou avec une signature différente, refuser et migrer en parallèle. Tenir une version du moteur pour différente tant que des vecteurs témoins n'ont pas montré le contraire.

## Do's and Don'ts

### Do

- Comparer l'`id`, jamais le nom ou l'étiquette du modèle.
- Qualifier à la main une version du moteur sur des témoins synthétiques avant de la déclarer équivalente : cosinus d'au moins 0,999 pour chaque texte, à matériel égal.
- Inclure dans les témoins des textes proches de la limite de contexte et un texte en NFD.
- Conserver l'ancien couple lecteur/index jusqu'à la fin de la qualification.

### Don't

- Conclure à la compatibilité parce que la dimension ou le condensé du modèle sont égaux.
- Comparer des vecteurs bit à bit pour décider d'une compatibilité.
- Mélanger deux espaces vectoriels dans une recherche.

## Consequences

### Positive

- Une incompatibilité bloque avant toute écriture.

### Negative

- Stockage temporaire supplémentaire.
- Une mise à jour du moteur bloque lectures et écritures tant qu'elle n'est pas qualifiée.

### Neutral

- Les index et leur pertinence restent chez les clients.
- Retour arrière : restaurer l'ancien couple lecteur/index.

## Compliance and Enforcement

### Automated Enforcement

- Aucun : la passerelle n'a pas de code vectoriel. La comparaison entre versions du moteur se lance à la main (`docs/benchmarks/m2/comparer.mjs`).

### Manual Enforcement

- Comparer les signatures avant toute bascule.

### Validation de la décision

- Acceptation : essai de signature incompatible et restauration (T08), rapport de pertinence, rapport de comparaison entre versions.
- Remise en cause : changement de modèle, de découpage, de moteur vectoriel ou de moteur d'inférence.
- Échéance de revue : H-12.

## References

- [Invariant de lecture et d'écriture](../../etude/integration.md)
- [Comparaison entre versions d'Ollama](../../benchmarks/m2/signature-vectorielle.md) · Changement OpenSpec `contrat-vectoriel`
- Scénario : [QS-04](../quality/scenarios.md#qs-04)
- Remplace : — · Remplacé par : —

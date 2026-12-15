---
id: SEC-001
title: Traitement local et accès distant
domain: security
rules: true
---

# Traitement local et accès distant

## Context

Un modèle accessible sur un serveur local peut dépendre de services distants. Une application qui demande un traitement local ne doit pas découvrir après coup que son contenu a quitté le poste.

**Critères de décision**

| Critère | Pourquoi il compte |
| --- | --- |
| Maîtrise de la destination | Premier objectif qualité du projet |
| Disponibilité du résumé | Secondaire : le client garde un mode dégradé |
| Évolution vers M3 | Des fournisseurs distants sont envisagés, sous autorisation |

**Options envisagées**

| Option | Destination maîtrisée | Disponibilité | Compatible M3 |
| --- | --- | --- | --- |
| Repli distant automatique | non | meilleure | oui |
| Accès distant par autorisation explicite | oui | celle du moteur local | oui |
| Interdiction définitive du distant | oui | celle du moteur local | non |
| Ne rien faire | non garantie | celle du moteur local | non |

## Decision

**Statut : Proposé (2026-12-13).** Décideur : propriétaire du projet.

Désactiver le cloud Ollama en M1. En M3, exiger une permission positive par client, tâche, catégorie de données et fournisseur. Appliquer la politique la plus restrictive.

## Do's and Don'ts

### Do

- Refuser quand la politique est absente ou illisible.
- Démarrer le moteur avec `OLLAMA_NO_CLOUD=1`.
- Garder une adresse de boucle locale comme valeur par défaut du moteur.

### Don't

- Basculer vers un service distant parce que le moteur local est en panne ou saturé.
- Déduire une autorisation de l'absence de règle.

## Consequences

### Positive

- Aucun contenu ne quitte le poste sans autorisation positive.

### Negative

- Une panne du moteur réduit la disponibilité des résumés.

### Neutral

- Le client garde son mode dégradé.
- Retour arrière : désactiver toutes les routes distantes pour revenir au profil local.

## Compliance and Enforcement

### Automated Enforcement

- Règle `engine-defaults-to-loopback` (avertissement) : la configuration du prototype ne désigne par défaut que la boucle locale. Elle devient bloquante à l'acceptation.

### Manual Enforcement

- La passerelle refuse toute inférence quand le moteur ne déclare pas son cloud désactivé. Cette déclaration n'est pas une barrière réseau : vérifier `OLLAMA_NO_CLOUD` dans le journal du moteur.

### Validation de la décision

- Acceptation : essais sans accès extérieur, avec politique absente et moteur arrêté (T06).
- Remise en cause : premier besoin distant documenté, ou changement du mode local d'Ollama.

## References

- [Concepts transverses](../arc42/08-concepts-transverses.md) · [Recette T06](../../etude/validation.md)
- Scénarios : [QS-01](../quality/scenarios.md#qs-01), [QS-03](../quality/scenarios.md#qs-03) · Risque : [R-05](../risks/register.md#r-05)
- Remplace : — · Remplacé par : —

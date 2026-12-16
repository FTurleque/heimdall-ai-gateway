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

**Statut : Accepté (2026-12-17).** Décideur : propriétaire du projet. L'acceptation porte sur M1 ; l'engagement de M3 reste proposé.

Désactiver le cloud Ollama en M1. Le moteur se trouve sur la boucle locale, ou sur un hôte nommé d'un réseau de conteneurs interne, sans route sortante, dont le nom figure dans une liste d'hôtes admis.

**Proposé pour M3, hors de l'acceptation** : exiger une permission positive par client, tâche, catégorie de données et fournisseur, et appliquer la politique la plus restrictive.

## Do's and Don'ts

### Do

- Refuser quand la politique est absente ou illisible.
- Démarrer le moteur avec `OLLAMA_NO_CLOUD=1`.
- Garder une adresse de boucle locale comme valeur par défaut du moteur.
- Joindre un moteur extérieur à la machine ou au conteneur de la passerelle seulement par un hôte nommé d'un réseau interne.
- Garder le trafic en clair (`http`) sur la boucle locale ou un réseau interne.

### Don't

- Basculer vers un service distant parce que le moteur local est en panne ou saturé.
- Déduire une autorisation de l'absence de règle.
- Publier le port du moteur.
- Mettre un jeton dans un fichier versionné.

## Consequences

### Positive

- Aucun contenu ne quitte le poste sans autorisation positive.

### Negative

- Une panne du moteur réduit la disponibilité des résumés.
- Sous Compose, le jeton d'un client est lisible par quiconque pilote Docker sur le poste.

### Neutral

- Le client garde son mode dégradé.
- Retour arrière : désactiver toutes les routes distantes pour revenir au profil local.

## Compliance and Enforcement

### Automated Enforcement

- Règle `engine-defaults-to-loopback` : la configuration du prototype ne désigne par défaut que la boucle locale.

### Manual Enforcement

- La passerelle refuse toute inférence quand le moteur ne déclare pas son cloud désactivé. Cette déclaration n'est pas une barrière réseau : vérifier `OLLAMA_NO_CLOUD` dans le journal du moteur.

### Validation de la décision

- Acceptation : essais avec politique absente et moteur arrêté (T06), connexions observées. L'essai avec accès extérieur coupé est une dette suivie ([D-05](../risks/register.md#d-05)).
- Remise en cause : premier besoin distant documenté, ou changement du mode local d'Ollama.

## References

- [Concepts transverses](../arc42/08-concepts-transverses.md) · [Recette T06](../../etude/validation.md)
- Scénarios : [QS-01](../quality/scenarios.md#qs-01), [QS-03](../quality/scenarios.md#qs-03) · Risque : [R-05](../risks/register.md#r-05)
- Remplace : — · Remplacé par : —

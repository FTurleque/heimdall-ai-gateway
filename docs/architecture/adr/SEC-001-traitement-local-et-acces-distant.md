---
id: SEC-001
title: Traitement local et accès distant
domain: security
rules: true
---

# Traitement local et accès distant

## Context

Un modèle accessible sur un serveur local peut dépendre de services distants. Une application qui demande un traitement local ne doit pas découvrir après coup que son contenu a quitté le poste.

### Critères de décision

| Critère | Pourquoi il compte |
| --- | --- |
| Maîtrise de la destination | Premier objectif qualité du projet |
| Disponibilité du résumé | Secondaire : le client garde un mode dégradé |
| Évolution vers M3 | Des fournisseurs distants sont envisagés, sous autorisation |

En cas de conflit, la maîtrise de la destination prime sur la disponibilité.

### Alternatives

Options étudiées pour la décision.

- **Repli distant automatique** — meilleure disponibilité, mais destination non maîtrisée.
- **Interdiction définitive du distant** — destination maîtrisée, mais incompatible avec M3.
- **Ne rien faire** — destination non garantie et incompatible avec M3.

L'accès distant par autorisation explicite maîtrise la destination et reste compatible avec M3. La disponibilité est celle du moteur local.

## Decision

**Statut : Accepté (2026-12-17).** Décideur : propriétaire du projet. L'acceptation porte sur M1 ; l'engagement de M3 reste proposé.

Désactiver le cloud Ollama en M1. Le moteur se trouve sur la boucle locale, ou sur un hôte nommé d'un réseau de conteneurs interne, sans route sortante, dont le nom figure dans une liste d'hôtes admis.

**Proposé pour M3, hors de l'acceptation** : exiger une permission positive par client, tâche, catégorie de données et fournisseur, et appliquer la politique la plus restrictive.

Périmètre : la passerelle `prototypes/quarkus-gateway/`, son profil Compose et le moteur qu'elle appelle. Hors périmètre de l'acceptation : l'engagement de M3.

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

### Risks

- **Données envoyées hors du poste** ([R-05](../risks/register.md#r-05)) — réduit par la destination contrôlée au démarrage et par le contrôle du cloud avant chaque envoi.
- **Déclaration du moteur prise pour une barrière réseau** — le cloud désactivé est une déclaration d'Ollama. L'essai avec accès extérieur coupé est une dette suivie ([D-05](../risks/register.md#d-05)).
- **Réévaluation** : premier besoin distant documenté, ou changement du mode local d'Ollama.

### Réversibilité

Désactiver toutes les routes distantes pour revenir au profil local. En M1, aucune route distante n'existe : le retour est sans objet et sans coût.

## Compliance and Enforcement

### Automated Enforcement

- Règle Archgate `engine-defaults-to-loopback`, bloquante : la configuration de la passerelle ne désigne par défaut que la boucle locale. Commande : `archgate check --verbose`.
- `EnginePolicyTest` et `EmbeddingEnginePolicyTest` : le démarrage échoue vers un hôte ni local ni admis.
- `SummaryContractTest` et `VectorContractTest` : aucune inférence quand le moteur ne déclare pas son cloud désactivé, ni pour un client inconnu ou sans droit.

Les tests Java s'exécutent avec `mvn -f prototypes/quarkus-gateway/pom.xml verify`. Aucun contrôle automatique ne vérifie l'isolation réseau de Compose.

### Manual Enforcement

- Vérifier `OLLAMA_NO_CLOUD` dans le journal du moteur : la déclaration lue par la passerelle n'est pas une barrière réseau.
- Vérifier en revue qu'aucun port du moteur n'est publié et qu'aucun jeton n'est versionné.
- Preuve de réussite : essais avec politique absente et moteur arrêté (T06), connexions observées ([synthèse](../../benchmarks/m1/qualification.md)).

## References

- Changements OpenSpec : [`resume-local`](../../../openspec/changes/archive/2026-12-18-resume-local/proposal.md), archivé · [`acces-distant`](../../../openspec/changes/acces-distant/proposal.md) (M3)
- Vues arc42 : [§8 Concepts transverses](../arc42/08-concepts-transverses.md) · Scénarios : [QS-01](../quality/scenarios.md#qs-01), [QS-03](../quality/scenarios.md#qs-03) · Risques : [R-05](../risks/register.md#r-05), [D-05](../risks/register.md#d-05)
- Études : [recette T06](../../etude/validation.md) · [revue à la fin de M1](../../benchmarks/m1/revue-adr.md)
- Remplace : — · Remplacé par : —

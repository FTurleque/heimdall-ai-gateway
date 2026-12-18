---
id: DATA-001
title: Compatibilité vectorielle
domain: data
rules: false
---

# Compatibilité vectorielle

> **En clair**
>
> - **Le problème.** Une recherche par vecteurs ne vaut que si tous les vecteurs de l'index viennent du même modèle, réglé de la même façon. Quand le modèle ou la version d'Ollama change, la recherche rend de mauvais résultats sans afficher la moindre erreur.
> - **La règle.** HEIMDALL calcule les vecteurs et rend avec eux une identité de l'espace, l'`id`. L'application note cet `id` avec son index. Avant chaque lecture ou écriture, elle compare l'`id` rendu à l'`id` noté.
> - **Si l'identité diffère.** L'application ne touche pas à l'index. Elle en construit un second sous le nouvel `id`, garde l'ancien jusqu'à la fin de la qualification, puis bascule.
> - **Pour MINOS et JARVIS.** Les deux applications s'adressent au même moteur : un même modèle leur rend la même identité, et un changement de moteur se voit chez les deux en même temps.
> - **Ce que cela coûte.** Un second index pendant la migration, et une mise à jour d'Ollama qui attend sa vérification avant d'être adoptée.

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

Un index de vecteurs ne se lit et ne s'écrit qu'avec la signature sous laquelle il a été construit. Sans signature, ou avec une signature différente, l'accès est refusé et l'application migre vers un second index construit en parallèle.

**La signature d'un index** regroupe quatre informations, dont une seule vient de HEIMDALL :

- l'`id` : l'identité de l'espace des vecteurs, rendue par HEIMDALL dans la réponse de `POST /v1/vectors` ;
- la version de découpage : la règle par laquelle l'application coupe un document en textes, fournie par l'application ;
- le préfixe de tâche : le mot que certains modèles attendent devant le texte envoyé, fourni par l'application ;
- la distance : la mesure de proximité de l'index (le cosinus, par exemple), fournie par l'application.

**L'`id` change dès que l'un de ces cinq éléments change**, tous rendus par HEIMDALL :

- le condensé du manifeste du modèle, qui identifie les poids, le gabarit et les paramètres exacts ; le nom ou l'étiquette du modèle n'en tient pas lieu ;
- la dimension : la taille d'un vecteur ;
- la normalisation : la norme des vecteurs rendus ;
- la préparation faite par le service avant l'appel au moteur (préfixe ajouté, rognage ou normalisation) ;
- la version de référence du moteur : la version d'Ollama qui nomme l'espace vectoriel, que partagent les versions qualifiées équivalentes.

**Règles**

1. Avant toute lecture et toute écriture, l'application compare la signature rendue par le service à celle de son index.
2. Si la signature manque ou diffère, l'application ne lit ni n'écrit l'index. Elle construit un second index sous la nouvelle signature et conserve l'ancien jusqu'à la fin de la qualification.
3. Une version du moteur est tenue pour différente tant que des vecteurs témoins n'ont pas montré le contraire. Sa qualification se fait à la main, selon les Do's ci-dessous.

**Exemple** (valeurs synthétiques). Un index est construit sous la signature `<id-A>`, découpage `v1`, sans préfixe, distance cosinus. Le moteur passe à une version non qualifiée : le service rend `<id-B>`. Les règles 1 et 2 bloquent lectures et écritures sur l'index. Deux issues :

- Les vecteurs témoins montrent la version équivalente (cosinus d'au moins 0,999 pour chaque texte) : elle entre dans la liste des versions équivalentes, le service rend de nouveau `<id-A>` et l'accès reprend sans migration.
- Les vecteurs témoins montrent un autre espace, comme 0.12.6 face à 0.40.21 dans la [mesure](../../benchmarks/m2/signature-vectorielle.md) : l'application construit un index sous `<id-B>`, bascule ses lectures dessus à la fin de la qualification, et garde l'index sous `<id-A>` jusqu'à ce terme.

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

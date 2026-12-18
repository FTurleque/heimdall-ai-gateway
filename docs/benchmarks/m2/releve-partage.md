# Relevé de partage du moteur et des index (gabarit)

> **Version** : 0.1.0  
> **LastUpdate** : 2026-12-18  
> **But** : Établir, pour la tâche 1.1 de `contrat-vectoriel` (H-12), si deux applications confient leurs vecteurs à un même moteur, et recueillir ce que H-11, H-13 et H-14 attendent de ce relevé.

**Statut : gabarit, non renseigné.** Toute cellule « À renseigner » est une donnée que seul le propriétaire peut établir. Une cellule laissée en l'état se lit **Non déterminé** : elle ne vaut ni « oui » ni « zéro ». Ce document ne prouve rien tant que les cases de la section 7 ne sont pas cochées.

Le relevé d'usage du [14 décembre 2026](../m1/releve-usage.md) montre l'état passé : aucun moteur ne sert deux applications. Ce gabarit consigne l'état voulu, MINOS et JARVIS sur HEIMDALL pour les vecteurs, et ce qu'il faut savoir avant de qualifier ([H-13](../../../openspec/changes/qualification-minos/tasks.md), [H-14](../../../openspec/changes/qualification-jarvis/tasks.md)).

## 1. Méthode

| Rubrique | Valeur |
| --- | --- |
| Date du relevé | À renseigner |
| Poste et profil (Windows ou Compose) | À renseigner |
| Mode | Lecture seule : aucune application n'est arrêtée, reconfigurée ni appelée |
| Commandes ou écrans consultés | À renseigner (nom de la commande, pas son résultat brut) |
| Période de comptage des demandes | À renseigner |

À ne jamais consigner : un texte, un extrait de code, un vecteur, un jeton, un chemin personnel, le contenu d'un index. Seuls entrent des noms, des versions, des dimensions, des compteurs et des durées.

## 2. Applications et fonctions confiées à HEIMDALL

| Application | Fonction aujourd'hui dans l'application | Reprise par HEIMDALL | Reste dans l'application |
| --- | --- | --- | --- |
| MINOS | À renseigner | Calcul des vecteurs d'un lot de textes (`POST /v1/vectors`) | Index, recherche, découpage, distance |
| JARVIS | À renseigner | Calcul des vecteurs d'un lot de textes (`POST /v1/vectors`) | Index, recherche, découpage, distance |

[ARCH-002](../../architecture/adr/ARCH-002-frontiere-entre-metier-et-inference.md) réserve à HEIMDALL l'inférence. Si une fonction à reprendre dépasse le calcul de vecteurs (génération de texte de JARVIS, recherche, classement), la noter ici : elle demande un ADR avant tout code.

| Fonction hors calcul de vecteurs | Application | Décision |
| --- | --- | --- |
| À renseigner, ou « aucune » | À renseigner | À renseigner |

## 3. Moteur et modèle actuels

| Application | Moteur (nom, version) | Modèle d'embedding (nom, étiquette) | Dimension | Demandes d'inférence sur la période | Source du compteur |
| --- | --- | --- | --- | --- | --- |
| MINOS | `minos-mcp-prod-minos-ollama-1`, 0.40.13 d'après le [relevé du 14 décembre](../m1/releve-usage.md) ; à confirmer | À renseigner | À renseigner | À renseigner | À renseigner |
| JARVIS | `jarvis-user-prod-synology-ollama` d'après le même relevé ; version à renseigner | À renseigner | À renseigner | À renseigner | À renseigner |

**Constat de partage** (critère de fin de la tâche 1.1) : deux applications utilisent un même moteur.

| Question | Réponse | Preuve |
| --- | --- | --- |
| MINOS et JARVIS appellent-ils le même moteur aujourd'hui ? | À renseigner (oui, non, Non déterminé) | À renseigner |
| Appelleront-ils le même moteur à travers HEIMDALL ? | À renseigner | À renseigner |
| Le même modèle d'embedding sert-il aux deux ? | À renseigner | À renseigner |

## 4. Index existants

Ces valeurs décident de la migration prévue par [DATA-001](../../architecture/adr/DATA-001-compatibilite-vectorielle.md) (proposé) : un index réécrit en place ne se restaure pas sans copie.

| Application | Stockage (pgvector, Qdrant) | Nombre d'entrées | Modèle et dimension | Signature déjà portée par l'index | Version de découpage | Distance |
| --- | --- | --- | --- | --- | --- | --- |
| MINOS | pgvector (copie visée par H-13) ; à confirmer | À renseigner | À renseigner | À renseigner (oui, non) | À renseigner | À renseigner |
| JARVIS | Qdrant (collection parallèle visée par H-14) ; à confirmer | À renseigner | À renseigner | À renseigner (oui, non) | À renseigner | À renseigner |

| Question | MINOS | JARVIS |
| --- | --- | --- |
| Une copie de l'index est-elle disponible pour la qualification ? | À renseigner | À renseigner |
| L'application peut-elle lire deux index à la fois pendant la migration ? | À renseigner | À renseigner |
| Qui reconstruit l'index si la signature change ? | À renseigner | À renseigner |

## 5. Charge attendue

Valeurs attendues par [H-11](../../../openspec/changes/isolation-clients/tasks.md) pour fixer quotas et files. Une valeur sans source reste **Non déterminé**.

| Application | Textes par lot (typique, maximal) | Longueur d'un texte (typique, maximale) | Lots par heure (courant, pic) | Source |
| --- | --- | --- | --- | --- |
| MINOS | À renseigner | À renseigner | À renseigner | À renseigner |
| JARVIS | À renseigner | À renseigner | À renseigner | À renseigner |

| Question | Réponse |
| --- | --- |
| Les deux applications appellent-elles en même temps (réindexation et requêtes) ? | À renseigner |
| Un lot peut-il attendre derrière un résumé d'ARGOS pendant plusieurs dizaines de secondes ? | À renseigner |

## 6. Ce que le relevé ne couvre pas

- Il ne voit ni un autre poste, ni une configuration non déployée.
- Un compteur dit quel moteur répond, pas quelle application appelle.
- Aucun essai avec un vrai Ollama n'est consigné ici : T08 sur deux modèles réels, le dépassement réel du contexte et la durée d'un lot maximal sont tracés dans la [matrice](../../project/TRACEABILITY.md).

## 7. Clôture

- [ ] Sections 2 à 5 renseignées, chaque valeur avec sa source
- [ ] Constat de partage tranché (section 3), avec preuve
- [ ] Fonctions hors calcul de vecteurs décidées (section 2)
- [ ] Propriétaire : relevé validé, date de validation consignée ici

Tant que ces cases ne sont pas cochées, la tâche 1.1 de [`contrat-vectoriel`](../../../openspec/changes/contrat-vectoriel/tasks.md) reste ouverte.

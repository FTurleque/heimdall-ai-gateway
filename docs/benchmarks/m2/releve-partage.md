# Relevé de partage du moteur et des index

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-25  
> **But** : Établir, pour la tâche 1.1 de `contrat-vectoriel` (H-12), si deux applications confient leurs vecteurs à un même moteur, et recueillir ce que H-11, H-13 et H-14 attendent de ce relevé.

**Statut : relevé du 18 décembre 2026, en lecture seule, validé par le propriétaire le 23 décembre 2026.** Les sections 1 à 4 portent les faits relevés sur le poste et dans les dépôts de MINOS et de JARVIS, chacun avec sa source. Une donnée absente se lit **Non déterminé**, suivie de la tâche qui l'établit ; elle ne vaut ni « oui » ni « zéro ».

Le relevé d'usage du [14 décembre 2026](../m1/releve-usage.md) montre qu'aucun moteur ne sert deux applications. Ce relevé consigne l'état voulu, MINOS et JARVIS sur HEIMDALL pour les vecteurs, et ce qu'il faut savoir avant de qualifier ([H-13](../../../openspec/changes/qualification-minos/tasks.md), [H-14](../../../openspec/changes/qualification-jarvis/tasks.md)).

## 1. Méthode

| Rubrique | Valeur |
| --- | --- |
| Date du relevé | 18 décembre 2026 |
| Poste et profil (Windows ou Compose) | Poste Windows, piles Docker de MINOS et de JARVIS en fonctionnement |
| Mode | Lecture seule : aucune application n'est arrêtée, reconfigurée ni appelée ; le moteur n'est interrogé que pour sa version et la liste de ses modèles, sans inférence |
| Commandes et fichiers consultés | `docker inspect` (image, démarrage) ; version et liste des modèles de chaque moteur ; comptage des lignes `POST` d'embedding du journal de chaque moteur ; `GET /collections` et `GET /collections/<nom>` du Qdrant de JARVIS en boucle locale ; fichiers de configuration, scripts de configuration et documents des dépôts MINOS et JARVIS |
| Période de comptage des demandes | Celle du journal de chaque conteneur : du 18 novembre au 18 décembre 2026 pour le moteur de MINOS ; du 17 juillet au 5 août 2026 pour celui de JARVIS (le journal ne couvre pas la période récente) |

À ne jamais consigner : un texte, un extrait de code, un vecteur, un jeton, un chemin personnel, le contenu d'un index. Seuls entrent des noms, des versions, des dimensions, des compteurs et des durées.

## 2. Applications et fonctions confiées à HEIMDALL

| Application | Fonction aujourd'hui dans l'application | Reprise par HEIMDALL | Reste dans l'application |
| --- | --- | --- | --- |
| MINOS | Couche sémantique facultative : embeddings derrière `EmbeddingProvider` (fournisseur Ollama), recherche hybride, index pgvector. Sources : `docs/developer/semantic-hybrid-intelligence.md` et ADR BE-0029 et BE-0031 du dépôt MINOS | Calcul des vecteurs d'un lot de textes (`POST /v1/vectors`) | Index, recherche, découpage, distance |
| JARVIS | Embeddings pour la recherche hybride (collection Qdrant), génération « Approfondir » (UC-62) par un modèle de génération configuré, OCR. Sources : `jarvis-core/src/main/resources/application.properties`, `docker/docker-compose.yml` | Calcul des vecteurs d'un lot de textes (`POST /v1/vectors`) | Index, recherche, découpage, distance |

[ARCH-002](../../architecture/adr/ARCH-002-frontiere-entre-metier-et-inference.md) réserve à HEIMDALL l'inférence. Si une fonction à reprendre dépasse le calcul de vecteurs (génération de texte de JARVIS, recherche, classement), elle demande un ADR avant tout code.

| Fonction hors calcul de vecteurs | Application | Décision |
| --- | --- | --- |
| Génération « Approfondir » (UC-62) : `jarvis.ollama.model` désigne un modèle de génération ; ce modèle ne figure pas dans la liste des modèles du moteur de JARVIS relevée le 18 décembre | JARVIS | Hors périmètre de HEIMDALL pour l'instant, sur décision du propriétaire du 18 décembre 2026 : la génération reste sur le moteur de JARVIS jusqu'à un ADR et un changement OpenSpec dédiés |
| Modèles de vision présents dans le moteur de JARVIS (deux modèles `qwen3-vl`, un `granite3.2-vision`) : usage par l'application Non déterminé | JARVIS | Non déterminé (H-14) |
| Aucune fonction d'inférence de texte relevée dans les documents lus | MINOS | Sans objet |

## 3. Moteur et modèle actuels

| Application | Moteur (nom, version) | Modèle d'embedding (nom, étiquette) | Dimension | Demandes d'embedding sur la période | Source du compteur |
| --- | --- | --- | --- | --- | --- |
| MINOS | `minos-mcp-prod-minos-ollama-1`, Ollama 0.40.13, image épinglée par condensé | `nomic-embed-text:latest`, manifeste `0a109f422b47` | 768 (valeur par défaut des scripts de configuration, `-SemanticDimensions 768`) | 0 sur la période | Lignes `POST` d'embedding du journal du conteneur |
| JARVIS | `jarvis-user-prod-synology-ollama`, Ollama 0.31.2, image `ollama/ollama` sans étiquette | `nomic-embed-text:latest`, manifeste `0a109f422b47` | 768 (`jarvis.qdrant.vector-size`, collection Qdrant) | 0 sur la période du journal, qui s'arrête le 5 août 2026 : période récente Non déterminé | Lignes `POST` d'embedding du journal du conteneur |

**Constat de partage** (tâche 1.1) : aucun moteur ne sert deux applications au 18 décembre 2026.

| Question | Réponse | Preuve |
| --- | --- | --- |
| MINOS et JARVIS appellent-ils le même moteur aujourd'hui ? | Non : deux conteneurs distincts, en versions 0.40.13 et 0.31.2, chacun sur le réseau de sa pile | Section 3 ; [relevé d'usage du 14 décembre](../m1/releve-usage.md) |
| Appelleront-ils le même moteur à travers HEIMDALL ? | Oui, c'est le but visé : décision du propriétaire du 23 décembre 2026. Aucune configuration n'est déployée | [Clôture](#7-clôture) |
| Le même modèle d'embedding sert-il aux deux ? | Oui : `nomic-embed-text:latest`, même manifeste `0a109f422b47` et 768 dimensions sur les deux moteurs | Section 3 ; ce manifeste est celui mesuré dans la [comparaison entre versions](signature-vectorielle.md) |

Le modèle est commun, la version du moteur ne l'est pas. Le propriétaire souhaite, de préférence, une même version d'Ollama pour MINOS et pour JARVIS (décision du 18 décembre 2026) ; ce n'est pas encore le cas.

La [mesure de compatibilité du 18 décembre 2026](compatibilite-versions-minos-jarvis.md) compare 0.40.13 et 0.31.2 à la référence 0.40.21 pour `nomic-embed-text:latest` : les deux couples sont **compatibles** sur GPU comme sur processeur (cosinus minimum 0,999995 sur 22 textes, seuil 0,999, aucun premier voisin changé). Aligner les deux applications sur 0.40.21 ne demande donc pas de reconstruire un index construit par l'une de ces deux versions. Portée : un seul modèle, un seul matériel ; la version qui a construit chaque index existant reste **Non déterminé** (section 4), tout comme `bge-m3`. [DATA-001](../../architecture/adr/DATA-001-compatibilite-vectorielle.md) (proposé) prescrit de tenir une version pour différente tant que des vecteurs témoins n'ont pas montré le contraire : inscrire 0.40.13 et 0.31.2 comme équivalentes à 0.40.21 dans la configuration de HEIMDALL reste à décider. L'image de JARVIS n'est pas épinglée : sa version change au prochain téléchargement de l'image.

Le volume de modèles de MINOS en production porte aussi une ancienne disposition (`manifests/registry.ollama.ai/…`) où `nomic-embed-text:latest` a le manifeste `8688dbc0926c`. Le moteur en production lit la disposition `manifests-v2/…` et affiche `0a109f422b47` : le manifeste cité en section 3 est celui qui sert l'application. Les poids sont les mêmes et les vecteurs identiques, mais le condensé annoncé par un moteur, donc l'`id` de signature, dépend de la disposition qu'il lit ([essai réel](essai-reel-vecteurs.md), E4).

## 4. Index existants

Ces valeurs décident de la migration prévue par [DATA-001](../../architecture/adr/DATA-001-compatibilite-vectorielle.md) (proposé) : un index réécrit en place ne se restaure pas sans copie.

| Application | Stockage (pgvector, Qdrant) | Nombre d'entrées | Modèle et dimension | Signature déjà portée par l'index | Version de découpage | Distance |
| --- | --- | --- | --- | --- | --- | --- |
| MINOS | pgvector (`pgvector/pgvector:0.8.7-pg17` en fonctionnement) ; copie visée par H-13 | Non déterminé : la base n'a pas été lue | `nomic-embed-text`, 768 d'après la configuration, non relevé sur l'index | Non déterminé : BE-0029 documente l'identité du fournisseur, le modèle et les dimensions ; la version du moteur n'y figure pas dans les documents lus | Non déterminé | Non déterminé |
| JARVIS | Qdrant, image `qdrant/qdrant` sans étiquette ; collection `jarvis_chunks` ; copie visée par H-14 | 21 points, collection `green` | 768 dimensions ; modèle d'après la configuration, non relevé sur l'index | Non déterminé : les charges utiles n'ont pas été lues | Non déterminé | Cosinus |

| Question | MINOS | JARVIS |
| --- | --- | --- |
| Une copie de l'index est-elle disponible pour la qualification ? | Non déterminé (H-13) | Non déterminé (H-14) |
| L'application peut-elle lire deux index à la fois pendant la migration ? | Non déterminé (H-13) | Non déterminé (H-14) |
| Qui reconstruit l'index si la signature change ? | Non déterminé (H-13) | Non déterminé (H-14) |

## 5. Charge attendue

La charge de MINOS et de JARVIS n'est pas relevée : une valeur sans source reste **Non déterminé**. [H-13](../../../openspec/changes/qualification-minos/tasks.md) la relève pour MINOS, [H-14](../../../openspec/changes/qualification-jarvis/tasks.md) pour JARVIS.

| Application | Textes par lot (typique, maximal) | Longueur d'un texte (typique, maximale) | Lots par heure (courant, pic) | Source |
| --- | --- | --- | --- | --- |
| MINOS | Non déterminé (H-13) | Non déterminé (H-13) | Non déterminé (H-13) | Aucune : 0 demande d'embedding observée |
| JARVIS | Non déterminé (H-14) | Non déterminé (H-14) | Non déterminé (H-14) | Aucune : 0 demande d'embedding observée sur la période du journal |

| Question | Réponse |
| --- | --- |
| Les deux applications appellent-elles en même temps (réindexation et requêtes) ? | Non déterminé (H-13, H-14) |
| Un lot peut-il attendre derrière un résumé d'ARGOS pendant plusieurs dizaines de secondes ? | Non : une demande attend 10 s au plus, puis reçoit `BUSY` ([ARCH-008](../../architecture/adr/ARCH-008-isolation-des-applications.md)). Durée réelle de cette attente : Non déterminé (H-13, H-14) |

### Valeurs fixées sans cette charge

[ARCH-008](../../architecture/adr/ARCH-008-isolation-des-applications.md), accepté le 25 décembre 2026, fixe des valeurs communes à toutes les applications. Elles sont provisoires et ne viennent d'aucune charge de MINOS ou de JARVIS : H-13 et H-14 les révisent.

| Valeur | Fixée à | Source |
| --- | --- | --- |
| Demandes en attente, par application | 4 | Borne de M1 reprise par ARCH-008 |
| Demandes admises par heure et par application, résumés et lots confondus | 600 | Garde-fou d'ARCH-008 contre une application en boucle |
| Attente maximale, dans le total | 10 s dans 30 s | [ARCH-003](../../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md), [mesures M1](../m1/mesures-passerelle.md#attente-et-charge) |

## 6. Ce que le relevé ne couvre pas

- Il ne voit ni un autre poste, ni une configuration non déployée.
- Un compteur dit quel moteur répond, pas quelle application appelle.
- Il ne lit ni la base PostgreSQL de MINOS, ni les charges utiles de Qdrant : les nombres d'entrées de MINOS, les signatures, les versions de découpage et le modèle réellement porté par chaque index restent à établir.
- Les valeurs de configuration (dimension de MINOS, modèle de JARVIS) sont celles des dépôts et des conteneurs en fonctionnement, pas celles mesurées sur un index.
- Les essais avec un vrai Ollama (T08 sur deux modèles réels, dépassement réel du contexte, durée d'un lot maximal) sont consignés dans l'[essai réel](essai-reel-vecteurs.md) et tracés dans la [matrice](../../project/TRACEABILITY.md), pas ici.

## 7. Clôture

Le propriétaire valide ce relevé le 23 décembre 2026, avec ce constat :

- MINOS et JARVIS n'emploient pas un même moteur : chacun a le sien.
- Le partage est visé à travers HEIMDALL, qui calcule les vecteurs des deux applications.
- Les données absentes restent **Non déterminé**. Elles passent à [H-11](../../../openspec/changes/archive/2026-12-25-isolation-clients/tasks.md) pour la charge, à [H-13](../../../openspec/changes/qualification-minos/tasks.md) pour l'index de MINOS et à [H-14](../../../openspec/changes/qualification-jarvis/tasks.md) pour l'index et les modèles de vision de JARVIS.

Cette validation clôt la tâche 1.1 de [`contrat-vectoriel`](../../../openspec/changes/archive/2026-12-23-contrat-vectoriel/tasks.md).

[ARCH-008](../../architecture/adr/ARCH-008-isolation-des-applications.md), accepté le 25 décembre 2026, fixe les valeurs de H-11 sans attendre la charge : son relevé revient à H-13 et à H-14 ([section 5](#5-charge-attendue)).

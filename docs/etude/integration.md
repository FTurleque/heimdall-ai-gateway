# Contrats observés et ordre de migration

| Client et preuve | Point d’attention | Transition et preuve de retour |
| --- | --- | --- |
| [ARGOS — FournisseurOllama](https://github.com/FTurleque/argos-tech-platform/blob/18b65104b59bdedf4548b6590df90fab8aeccaaf/argos-server/src/main/java/io/argos/aigateway/ollama/FournisseurOllama.java) | Appel POST /api/chat, stream=false. [ADR-0029](https://github.com/FTurleque/argos-tech-platform/blob/main/docs/architecture/adr/0029-passerelle-ia-ollama-local.md) pour le caractère facultatif et les quotas par espace. | Créer un fournisseur HEIMDALL derrière le même contrat. Garder la limite métier par espace. Désactiver ce fournisseur pour restaurer le chemin antérieur. |
| [MINOS — OllamaEmbeddingProvider](https://github.com/FTurleque/minos-code-intelligence/blob/062da0d95ee884e2b87b33801e125a8023b0bb41/minos-application/src/main/java/com/minos/application/semantic/OllamaEmbeddingProvider.java) | /api/embed en boucle locale ou minos-ollama:11434 dans le runtime Docker géré. Les destinations sont contrôlées. | Ajouter un fournisseur explicite avec destination approuvée et authentification. Préserver les contraintes du fournisseur actuel. Rebasculer sur la configuration et l’index initial. |
| [JARVIS — EmbeddingService](https://github.com/FTurleque/jarvis/blob/1bf2612e616f3323814caf60e76525b4808cd400/jarvis-worker/src/main/java/com/jarvis/worker/service/EmbeddingService.java) et [OllamaClient](https://github.com/FTurleque/jarvis/blob/1bf2612e616f3323814caf60e76525b4808cd400/jarvis-core/src/main/java/com/jarvis/core/infrastructure/ollama/OllamaClient.java) | /api/embed et /api/generate sont deux chemins distincts. Un contrat de conversation ne garantit pas la même réponse. | Deux options d’activation indépendantes. Qualifier les vecteurs avant le texte, conserver les sources des réponses et l’ancienne collection Qdrant. |
| [NEXUS](https://github.com/FTurleque/nexus-context-engine) | Contexte borné et traçable. | Compression facultative après mesure de la perte de références. Sans passerelle conserver le contexte déterministe. |
| [MORPHEUS](https://github.com/FTurleque/morpheus-engine) | Analyse de spécifications autonome. | Aide rédactionnelle sur demande seulement. Aucun appel IA dans les contrôles déterministes. |

## Adaptateur pilote

ARGOS vérifie d’abord ses droits et son quota d’espace. L’adaptateur envoie le texte autorisé et un identifiant de corrélation opaque. HEIMDALL applique un plafond distinct à l’application authentifiée. Une opération refusée avant inférence doit être distinguée d’une consommation engagée. Ne jamais rejouer automatiquement une demande dont l’issue est inconnue. Vérifier les délais réels dans ARGOS avant d’activer le chemin.

## Vecteurs — invariant de lecture et d’écriture

Associer à l’index la signature du modèle (digest immuable), la dimension, la normalisation, la préparation des entrées, la version de découpage et la distance utilisée. Les requêtes et documents d’un index doivent rester compatibles. Une dimension identique seule est insuffisante.

1. Relever les signatures sur les index pgvector et Qdrant. Si une signature manque, bloquer la bascule et qualifier sur une copie.
2. Rejouer un corpus synthétique ordonné contenant accents, doublons, texte long et cas limites. Vérifier le nombre, l’ordre, la dimension et la finitude des valeurs. Demander [truncate=false](https://docs.ollama.com/api/embed) pour détecter les entrées trop longues.
3. À signature inchangée, comparer les dix premiers résultats sur des requêtes de référence, expliquer chaque différence. À signature différente, créer un index parallèle, réindexer et mesurer la pertinence sur les mêmes questions annotées.
4. Geler brièvement les écritures ou rattraper leur journal avant bascule atomique du couple lecteur/index. Conserver l’ancien couple et rejouer les écritures intervenues avant tout retour. Ne jamais mélanger deux espaces vectoriels dans une même recherche.

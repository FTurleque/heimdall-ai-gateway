# Construire, intégrer ou conserver Ollama seul

Résultats : [rapport M0](../benchmarks/m0/rapport-m0.md). Cette page garde la grille et la règle de décision.

## Lecture des offres

| Candidat | Réutilisation vérifiable | Travail restant pour HEIMDALL | Coût et dépendances à vérifier |
| --- | --- | --- | --- |
| Ollama direct | [Conversation](https://docs.ollama.com/api/chat), [vecteurs](https://docs.ollama.com/api/embed), contrôle du parallélisme | Gouvernance par client dans chaque application ou en amont. [API locale sans authentification](https://docs.ollama.com/api/authentication). | Un moteur partagé. [Code MIT](https://github.com/ollama/ollama/blob/main/LICENSE), licence propre à chaque modèle. |
| LiteLLM Proxy | [Clés virtuelles, budgets, suivi des coûts, routage](https://docs.litellm.ai/docs/). Le préfixe [ollama_chat](https://docs.litellm.ai/docs/providers/ollama) cible la conversation Ollama. | Vérifier les droits par client, les journaux, les dépendances hors ligne, l’absence de repli implicite et l’adaptation des erreurs. | Service distinct, inventorier notamment la base nécessaire aux fonctions retenues. [MIT hors périmètre Enterprise](https://github.com/BerriAI/litellm/blob/main/LICENSE). |
| Portkey Gateway | [Routage, reprises et bascules configurables](https://github.com/Portkey-AI/gateway). | Démontrer le chemin Ollama local, l’administration sans compte distant et l’isolation des quotas avec la seule édition testée. Désactiver les reprises automatiques du POC. | [Dépôt MIT](https://github.com/Portkey-AI/gateway/blob/main/LICENSE). Ne créditer aucune fonction hébergée à l’édition locale sans preuve. |
| Quarkus minimal | [Client REST](https://quarkus.io/guides/rest-client), délais configurables et intégration à l’écosystème Java existant. | Développer et maintenir admission, politiques, métriques, traduction des erreurs, gestion des identités et adaptateurs. | [Quarkus Apache 2.0](https://github.com/quarkusio/quarkus/blob/main/LICENSE). Temps de développement et de maintenance à chiffrer. |

Les licences indiquées concernent le code cité. Archiver la version exacte, les licences des dépendances, de chaque poids et les conditions du fournisseur avant toute redistribution. HEIMDALL est sous « tous droits réservés » : voir [LICENSE](../../LICENSE).

## Règle de décision M0

1. Éliminer pour le rôle de passerelle tout candidat qui échoue à un contrôle obligatoire après configuration documentée. Exiger fonctionnement hors ligne après préparation, absence de contenu journalisé, identité isolée, refus avant appel, attente bornée et conservation de la réponse utile. Ollama direct reste le témoin.
2. Pour les candidats admissibles, noter de 0 à 4 la maintenance (30 %), la mémoire additionnelle (25 %), la compatibilité des clients (20 %), la latence ajoutée (15 %) et la réversibilité (10 %). Calculer la somme des produits note × poids / 4 sur 100. Toute donnée absente suspend le classement.
3. Attribuer 4 si la cible est tenue telle quelle, 3 après configuration, 2 avec un adaptateur maintenu, 1 avec une modification du produit amont, 0 si impossible. Pour mémoire et latence utiliser les seuils du [protocole](validation.md). Cibles qualitatives respectives — mise à jour reproductible sans correctif local, contrat ARGOS intact et retour direct par configuration.
4. Si l’écart est inférieur à 5 points, choisir le candidat avec le moins de services persistants, puis le plus simple à restaurer. Consigner les résultats et le désaccord éventuel dans ARCH-001.

**Hypothèse à challenger** — LiteLLM peut réduire le travail si les budgets et fournisseurs distants deviennent prioritaires. Quarkus est intéressant si la file locale et le contrôle des données suffisent. Éviter d’empiler deux passerelles pour le seul résumé.

## Budget

Relever séparément les heures de réalisation, les heures mensuelles de maintenance, les kWh additionnels et les éventuels frais de service. Coût mensuel estimé = heures de maintenance × taux interne + kWh × tarif réel + abonnements + consommation API. Le coût d’installation reste ponctuel. Pour le cloud, calculer par modèle et version du tarif les unités d’entrée, de sortie et de cache dans une devise unique. Aucun prix fournisseur supposé.

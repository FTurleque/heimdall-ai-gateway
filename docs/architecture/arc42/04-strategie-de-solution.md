# 4. Stratégie de solution

## Principes proposés

| Objectif | Principe | Décision |
| --- | --- | --- |
| Confidentialité | Local par défaut, aucun repli distant implicite | [ADR-0002](../adr/ADR-0002-traitement-local-et-acces-distant.md) |
| Continuité | Erreurs stables, aucune répétition automatique, mode dégradé chez le client | [ADR-0003](../adr/ADR-0003-frontiere-entre-metier-et-inference.md) |
| Maîtrise de la charge | Admission bornée avant l'appel au moteur | [ADR-0001](../adr/ADR-0001-choix-du-moteur-de-routage.md) |
| Simplicité | Un contrat étroit et versionné, un seul processus, pas de base de données pour le prototype | [ADR-0003](../adr/ADR-0003-frontiere-entre-metier-et-inference.md) |

## Alternatives comparées en M0

| Option | Ce qu'elle apporte | Ce qu'elle laisse à faire |
| --- | --- | --- |
| Ollama direct | Aucun service supplémentaire | Identité, refus et attribution par client |
| LiteLLM Proxy | Routage, clés, budgets, nombreux fournisseurs | Module d'identité, 120 paquets Python, base pour les clés virtuelles, préparation du mode hors ligne |
| Portkey Gateway | Routage et reprises configurables | Identité et quotas absents de l'édition locale testée |
| Quarkus minimal | File, politique et contrat maîtrisés | Développement et maintenance complets |

Méthode et grille : [comparatif](../../etude/comparatif.md). Résultats et recommandation : [rapport M0](../../benchmarks/m0/rapport-m0.md).

## Forme d'un développement spécifique

Un monolithe à un module Maven suffit. Une séparation hexagonale légère isole le domaine du protocole Ollama ; ArchUnit la contrôle. Un découpage en plusieurs modules attend un deuxième fournisseur ou une deuxième opération.

# Architecture de HEIMDALL

Dossier organisé selon [arc42](https://arc42.org/overview), avec des vues [C4](https://c4model.com/) et UML en Mermaid.

| Chapitre | Contenu |
| --- | --- |
| [1. Introduction et objectifs](arc42/01-introduction-et-objectifs.md) | Besoin, parties prenantes, objectifs qualité |
| [2. Contraintes](arc42/02-contraintes.md) | Technique, organisation, matériel |
| [3. Contexte et périmètre](arc42/03-contexte-et-perimetre.md) | Systèmes voisins, interfaces, responsabilités |
| [4. Stratégie de solution](arc42/04-strategie-de-solution.md) | Principes et alternatives M0 |
| [5. Vue des blocs](arc42/05-vue-des-blocs.md) | Composants, ports, frontières |
| [6. Vue d'exécution](arc42/06-vue-d-execution.md) | Nominal, panne, saturation, annulation |
| [7. Vue de déploiement](arc42/07-vue-de-deploiement.md) | Windows, Docker, WSL, NAS facultatif |
| [8. Concepts transversaux](arc42/08-concepts-transversaux.md) | Confidentialité, politiques, observabilité, budgets |
| [9. Décisions](arc42/09-decisions.md) | Index commenté vers le registre |
| [10. Exigences de qualité](arc42/10-exigences-de-qualite.md) | Arbre et scénarios mesurables |
| [11. Risques et dette](arc42/11-risques-et-dette.md) | Signaux précoces, réponses, responsables |
| [12. Glossaire](arc42/12-glossaire.md) | Termes métier et techniques |

## Lire le niveau de preuve

| Étiquette | Sens |
| --- | --- |
| **Existant** | Vérifiable dans ce dépôt ou sur le poste de mesure |
| **Expérience M0** | Banc ou prototype, sans engagement de qualité de production |
| **Cible proposée** | Conception à valider ; dépend d'ADR au statut proposé |

Aucune capacité HEIMDALL n'est livrée. Les exigences sont dans OpenSpec, les arbitrages dans le [registre des décisions](adr/README.md), les liens entre exigences et preuves dans la [matrice de traçabilité](../project/TRACEABILITY.md).

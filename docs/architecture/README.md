# Architecture — HEIMDALL

> **Version** : 1.4.0  
> **LastUpdate** : 2026-12-25  
> **But** : Servir de point d'entrée à la documentation d'architecture arc42 de HEIMDALL.

Structure [arc42](https://arc42.org/overview), vues [C4](https://c4model.com/) et UML en Mermaid, décisions en ADR.

| Vous voulez | Lisez |
| --- | --- |
| Comprendre à quoi sert le système | [1. Introduction et objectifs](arc42/01-introduction-objectifs.md) |
| Connaître ce qui est imposé | [2. Contraintes](arc42/02-contraintes.md) |
| Savoir avec quoi il dialogue | [3. Contexte et périmètre](arc42/03-contexte-perimetre.md) |
| Comprendre les grands choix | [4. Stratégie de solution](arc42/04-strategie-solution.md) |
| Comprendre sa structure interne | [5. Vue des blocs](arc42/05-vue-blocs.md) |
| Suivre une demande | [6. Vue d'exécution](arc42/06-vue-execution.md) |
| Voir une capacité en détail, en UML | [Réception](diagrams/request-intake.md), [résumé](diagrams/local-summary.md), [vecteurs](diagrams/local-embeddings.md), [génération](diagrams/local-generation.md), [mesures](diagrams/service-observability.md), [stratégie de prompt](diagrams/prompt-strategy.md), [déploiement](diagrams/gateway-deployment.md) |
| Savoir où il s'exécute | [7. Vue de déploiement](arc42/07-vue-deploiement.md) |
| Retrouver un mécanisme commun | [8. Concepts transverses](arc42/08-concepts-transverses.md) |
| Savoir pourquoi un choix est fait | [9. Décisions](arc42/09-decisions.md) |
| Connaître les qualités attendues | [10. Exigences qualité](arc42/10-exigences-qualite.md) et [scénarios](quality/scenarios.md) |
| Voir ce qui peut mal tourner | [11. Risques et dette](arc42/11-risques-dette.md) et [registre](risks/register.md) |
| Comprendre un terme | [12. Glossaire](arc42/12-glossaire.md) |

## Niveau de preuve

- **M0** ou **existant** : vérifiable dans ce dépôt, sans engagement de production.
- **Cible** : conception à valider, dépendante de décisions proposées.
- **Hypothèse à valider** : non confirmé, avec la preuve nécessaire. **Non déterminé** : information absente.

Toute évolution d'architecture met à jour ce dossier dans le même changement : voir `.claude/rules/arc42-architecture.md`.

## Rendu des diagrammes

Mermaid classe les diagrammes `C4*` comme expérimentaux. Constat du 24 décembre 2026 dans GitHub, sur `main` au commit `4da72b3`, dans une fenêtre de 1920 pixels : les sept vues C4 s'affichent sans erreur.

| Chapitre | Vues lues | Constat |
| --- | --- | --- |
| [03](arc42/03-contexte-perimetre.md) | Contexte | Lisible ; en thème sombre, les libellés des relations sont peu contrastés |
| [05](arc42/05-vue-blocs.md) | Conteneurs | Lisible |
| [05](arc42/05-vue-blocs.md) | Composants : réception, résumés, vecteurs | Des libellés de relations se chevauchent ou recouvrent des blocs, surtout pour les résumés et les vecteurs |
| [07](arc42/07-vue-deploiement.md) | Déploiement : Windows natif, Docker Compose | Lisible |

Seule la vue de contexte est lue en thème sombre. Sur un écran étroit, Mermaid empile les blocs en une colonne. Le rendu des vues de `diagrams/` n'est pas constaté : seule leur syntaxe est contrôlée.

# Dossier arc42

Règle à suivre à chaque changement : `.claude/rules/arc42-architecture.md`.

arc42 explique la structure. Entrée : [`docs/architecture/README.md`](../architecture/README.md).

- Dessiner les vues 3, 5 et 7 avec les types `C4*` de Mermaid, jamais en `flowchart`. Garder les mêmes noms d'un chapitre à l'autre.
- Étiqueter chaque vue : existant, expérience M0 ou cible proposée.
- Écrire une obligation dans OpenSpec et un arbitrage dans un ADR ; arc42 y renvoie.
- Garder un diagramme Mermaid par question. Le supprimer s'il ne correspond à aucun code ni à aucune cible décrite.
- Mettre à jour le chapitre 5 quand un composant change, le 6 quand un flux change, le 7 quand un nœud ou un port change, le 11 et le [registre des risques](../architecture/risks/register.md) quand une mesure confirme ou écarte un risque.
- Détailler un scénario dans [`quality/scenarios.md`](../architecture/quality/scenarios.md) ; le chapitre 10 le résume.

`verify --only=mermaid,links` contrôle la syntaxe et les liens. Le rendu visuel se relit dans GitHub.

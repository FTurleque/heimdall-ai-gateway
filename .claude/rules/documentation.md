---
paths:
  - "docs/**"
  - "*.md"
---

# Documentation

Source de vérité : [guide du développeur](../../docs/developer/README.md), `.claude/rules/arc42-architecture.md` pour l'architecture.

- Français. Chemins et liens relatifs, sans lien mort (`verify --only=links` contrôle aussi les ancres) ; un lien vers une proposition la qualifie comme telle.
- Diagrammes en Mermaid uniquement, rendu validé par `verify --only=mermaid`.
- Une affirmation d'état (« terminé », « qualifié », un chiffre) cite sa preuve : rapport, commande, PR ou exécution de CI. Sans preuve : « Non déterminé » ou « Hypothèse à valider ».
- `docs/project/STATUS.md` n'annonce que des faits datés et liés ; ne pas y recopier le contenu des rapports.
- Pas d'historique de modification dans la prose (« auparavant », « ne … plus ») : décrire l'état présent.
- Aucun jeton, chemin personnel, contenu métier ni résumé (`verify --only=privacy`).
- Le dossier arc42 vit uniquement dans `docs/architecture/` ; l'index des ADR est `docs/architecture/arc42/09-decisions.md`.

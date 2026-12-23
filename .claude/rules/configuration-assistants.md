---
paths:
  - ".claude/**"
---

# Configuration des assistants

Guide : [`.claude/README.md`](../README.md).

- Rien de secret dans `.claude/` ; `settings.local.json` reste hors Git.
- `agent-memory/` est versionné dans un dépôt public : une mémoire ne contient ni secret, ni donnée personnelle, ni chemin du poste, ni contenu métier.
- Les permissions de `settings.json` ne sont jamais plus larges que celles du poste : pas de règle `allow` pour `git push`, la fusion de PR, la suppression d'ADR ou l'archivage OpenSpec. Leur validation suit la section Livraison de [`gouvernance`](gouvernance.md).
- Un hook s'écrit en Node (standard seule), échoue ouvert (une erreur interne laisse passer) et n'émet de refus que pour une règle écrite. Chaque règle a au moins un test qui bloque et un test qui laisse passer : `node --test ".claude/hooks/tests/*.test.mjs"`.
- Un agent, un skill ou une commande cités doivent exister ; ne pas dupliquer les skills `openspec-*`, `adr-*` ni Archgate du poste.
- Un agent piloté ne pose aucune question au porteur ; le superviseur les regroupe.
- Noms d'agents, de skills et de commandes en français, préfixe `heimdall` ; code des hooks en anglais.

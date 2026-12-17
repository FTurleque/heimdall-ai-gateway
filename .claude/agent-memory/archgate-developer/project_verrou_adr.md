---
name: verrou-adr-heimdall
description: HEIMDALL a un hook qui demande confirmation au porteur pour accepter ou réécrire un ADR ; la variable HEIMDALL_ADR_DECISION supprime la demande
metadata:
  type: project
---

Le hook `.claude/hooks/rules-paths.mjs` demande confirmation au porteur avant d'accepter un ADR ou d'en réécrire un accepté, sauf si son identifiant est dans `HEIMDALL_ADR_DECISION`. Cette variable vient de `.claude/settings.local.json`, non versionné, et se lit au démarrage de la session : un changement du fichier demande de rouvrir la session. Un worktree n'a pas ce fichier.

**Why:** le porteur s'attend à ce que sa réponse suffise, comme dans ses autres dépôts, qui n'ont pas ce verrou.

**How to apply:** ne tenter l'acceptation d'un ADR que sur une décision écrite du porteur dans la conversation, puis laisser la confirmation du hook se faire. Ne jamais créer ni modifier `settings.local.json` soi-même.

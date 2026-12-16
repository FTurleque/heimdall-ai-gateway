---
name: verrou-adr-heimdall
description: HEIMDALL a un hook qui bloque l'acceptation et la réécriture des ADR ; en worktree, l'autorisation se lit dans le settings.local.json du worktree
metadata:
  type: project
---

Le hook `.claude/hooks/rules-paths.mjs` refuse d'accepter un ADR, ou d'en réécrire un accepté, tant que son identifiant n'est pas dans `HEIMDALL_ADR_DECISION`. Cette variable vient de `.claude/settings.local.json`, non versionné : un worktree n'en a pas, il faut que le porteur y place le fichier.

**Why:** le porteur s'attend à ce que sa réponse suffise, comme dans ses autres dépôts, qui n'ont pas ce verrou.

**How to apply:** avant de proposer l'acceptation d'un ADR, annoncer dès la question le fichier exact à modifier, dans le dossier où la session travaille, et la valeur à y mettre. Ne jamais créer ni modifier ce fichier soi-même.

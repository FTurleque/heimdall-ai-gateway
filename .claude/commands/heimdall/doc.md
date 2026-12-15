---
description: Met à jour la documentation de HEIMDALL (arc42, diagrammes Mermaid, OpenSpec, traçabilité, état du projet) selon la règle « une exigence → OpenSpec, un arbitrage → ADR, une explication → arc42, une mesure → benchmarks »
argument-hint: <sujet ou changement à documenter>
allowed-tools: Agent, Read, Grep, Glob, Bash(git diff*), Bash(git status*), Bash(git log*), Bash(openspec list*), Bash(openspec validate*)
---

Sujet : $ARGUMENTS

Lance l'agent `heimdall-documentaliste` (skill `heimdall-routage-documentaire`, règle `.claude/rules/arc42-architecture.md`). Il annonce d'abord les sections arc42 touchées, les ADR à créer, les diagrammes à mettre à jour, les hypothèses et les incohérences, puis écrit.

Il peut préparer un ADR au statut `Proposé` ; il n'accepte, ne remplace ni ne supprime aucun ADR. Fais ensuite passer `heimdall-controleur` (`verify`, `archgate check`) et rends le compte rendu avec les contrôles non exécutés en « indéterminé ».

---
description: Décide si un ADR est justifié et prépare, au statut Proposé, le brouillon et sa ligne d'index ; ne l'accepte jamais
argument-hint: <décision à tracer, ou ADR à clarifier>
allowed-tools: Agent, Read, Grep, Glob, Skill, Bash(archgate adr list*), Bash(archgate adr show*), Bash(archgate review-context*), Bash(git diff*), Bash(git status*)
---

Décision : $ARGUMENTS

1. Lis `docs/architecture/arc42/09-decisions.md` et l'ADR concerné s'il existe (`archgate adr show <ID>`).
2. Applique le filtre de pertinence du skill du poste `adr-author` (six critères de la règle arc42) : la réponse peut être « aucun nouvel ADR nécessaire » (documentation, convention ou tâche suffit).
3. Si un ADR est justifié : confie la rédaction à `heimdall-documentaliste`, au statut `Proposé`, avec critères, options (dont « ne rien faire »), conséquences positives, négatives et neutres, méthode de validation et liens, plus la ligne d'index dans `09-decisions.md` (même statut, même date).
4. Rappelle au porteur que seul lui accepte, remplace ou supprime un ADR : un ADR accepté ne se réécrit pas, un nouvel ADR le remplace. L'acceptation passe par la confirmation du hook, que le propriétaire accorde dans l'application, ou par l'identifiant listé dans `HEIMDALL_ADR_DECISION` de `.claude/settings.local.json` (non versionné).
5. `verify --only=registry,rules,links` puis `archgate check`.

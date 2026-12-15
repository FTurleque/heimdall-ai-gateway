---
description: État court et factuel de HEIMDALL — branche, travail local, PR ouvertes, changements OpenSpec, état de H-10 et des portes, prochaines actions
allowed-tools: Bash(git status*), Bash(git log*), Bash(git branch --show-current*), Bash(git worktree list*), Bash(gh pr list*), Bash(gh pr checks*), Bash(openspec list*), Read, Grep
---

Donne un état court, sans rien modifier.

1. Git : branche courante, `git status --short`, avance et retard sur `origin/main`, `git worktree list` (ne toucher à aucun worktree ni stash).
2. GitHub : `gh pr list` et, pour chaque PR ouverte, `gh pr checks <n>`. Un job en attente ou absent est « indéterminé ».
3. OpenSpec : `openspec list` (changements actifs, tâches faites sur total).
4. Jalons : lire `docs/project/STATUS.md` ; dire où en sont H-10 et les portes M2 et M3, et quels ADR restent `Proposé` (`docs/architecture/arc42/09-decisions.md`).
5. Terminer par **les trois prochaines actions utiles** (par exemple : décision du propriétaire attendue, PR à relire, contrôle à rejouer), sans les exécuter.

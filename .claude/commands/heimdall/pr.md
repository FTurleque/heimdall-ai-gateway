---
description: Prépare la livraison d'un travail terminé — contrôles, commits Conventional Commits en français, branche thématique, pull request avec le modèle du dépôt ; ne fusionne jamais
argument-hint: [titre ou tâche H-xx]
allowed-tools: Agent, Read, Grep, Glob, Bash(git status*), Bash(git diff*), Bash(git log*), Bash(git branch --show-current*), Bash(gh pr view*), Bash(gh pr checks*)
---

Livraison : $ARGUMENTS

Applique le skill `heimdall-pr-ci` :

1. `heimdall-controleur` sur la portée du diff ; les contrôles non exécutés iront dans la PR en « indéterminé ».
2. Confirme la branche thématique (jamais `main`). Ajoute les fichiers du sujet un par un ; commits `type(portée): verbe à l'infinitif`, en français, un sujet par commit.
3. `git push` et `gh pr create` demandent une validation : ne les exécute qu'avec l'accord du porteur, puis remplis le modèle `.github/pull_request_template.md` (contrôles exécutés, absents, retour arrière, ADR et portes).
4. Lis la CI avec `gh pr checks`. **Ne fusionne pas** : la fusion revient au porteur. Rends le lien de la PR et l'état des contrôles exigés.

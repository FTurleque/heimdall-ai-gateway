---
description: Corrige un bug de HEIMDALL — reproduction par un test, cause racine, correctif minimal, non-régression, relecture et contrôles
argument-hint: <symptôme, test rouge, message d'erreur ou PR>
allowed-tools: Agent, Read, Grep, Glob, Bash(git status*), Bash(git diff*), Bash(git log*), Bash(gh pr checks*), Bash(gh run view*), AskUserQuestion
---

Symptôme : $ARGUMENTS

1. Rassembler le contexte en lecture seule : sortie ou test en échec, dernier état sain (`git log`, `gh pr checks`), tâche H-xx et exigence concernées.
2. Si une information indispensable manque (profil, version, jeu de données), la demander en un seul `AskUserQuestion` ; sinon ne rien demander.
3. Lancer `heimdall-correcteur` (skill `heimdall-correction-bug`) avec le symptôme, les fichiers soupçonnés, les portes (H-10, M3, ADR intouchables) et l'interdiction de poser des questions.
4. Lancer `heimdall-relecteur` sur le diff, puis `heimdall-controleur` pour les contrôles de la portée.
5. Rendre : cause racine, correctif, preuve (test rouge puis vert), contrôles, indéterminés, documentation à mettre à jour. Pas de push ni de fusion.

---
description: Relecture indépendante d'un diff, d'une branche ou d'une PR de HEIMDALL (justesse, tests, portes, confidentialité, documentation, commits)
argument-hint: [numéro de PR | branche | chemin ; vide = branche courante contre origin/main]
allowed-tools: Agent, Read, Grep, Glob, Bash(git diff*), Bash(git log*), Bash(git status*), Bash(gh pr view*), Bash(gh pr diff*), Bash(gh pr checks*), Bash(archgate review-context*)
---

Cible : $ARGUMENTS

Lance l'agent `heimdall-relecteur` sur cette cible (PR : `gh pr diff`, sinon `git diff origin/main...<branche>`). Ne lui transmets pas la conclusion de l'auteur ni sa description du changement : il juge sur le diff.

Rends son verdict et ses constats (bloquants, réserves, à vérifier). Ne corrige rien ; ne poste aucun commentaire sur GitHub sans demande explicite du porteur.

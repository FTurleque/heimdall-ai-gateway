---
description: Lit la CI d'une pull request de HEIMDALL, classe les échecs (changement, externe, indéterminé) et dit quoi corriger, sans rien modifier
argument-hint: [numéro de PR ; vide = PR de la branche courante]
allowed-tools: Agent, Bash(gh pr view*), Bash(gh pr checks*), Bash(gh run view*), Bash(gh run list*), Bash(git branch --show-current*), Read, Grep
---

PR : $ARGUMENTS

Lance `heimdall-controleur` en mode CI : `gh pr checks`, puis `gh run view <id> --log-failed` pour chaque job en échec. Jobs exigés : « Fondations (Windows) », « Fondations (Linux) », « Banc », « Prototype », « Mutation », « Dépendances », « Secrets ».

Rends, par job : état, cause probable avec fichier et ligne, nature (échec du changement, panne externe, en attente ou annulé = indéterminé) et la commande locale qui le rejoue. Ne corrige rien ; pour corriger, `/heimdall:corriger`.

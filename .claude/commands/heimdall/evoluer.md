---
description: Fait évoluer HEIMDALL — exigence OpenSpec, porte de jalon, développement test d'abord, relecture indépendante, documentation et contrôles
argument-hint: <besoin ou tâche H-xx>
allowed-tools: Agent, Read, Grep, Glob, Bash(git status*), Bash(git diff*), Bash(git log*), Bash(openspec list*), Bash(openspec status*), Bash(archgate review-context*), AskUserQuestion
---

Besoin : $ARGUMENTS

Applique le protocole de `.claude/agents/heimdall-superviseur.md` pour une évolution :

1. **Cadrer** : lire `docs/project/STATUS.md`, la tâche H-xx dans `docs/etude/backlog.md`, le changement `openspec/changes/<nom>/`, `archgate review-context`.
2. **Portes** : H-10 clos pour du code M2 ; ADR accepté pour du M3 ; exigence OpenSpec validée pour un comportement nouveau. Porte fermée = arrêt avec la voie conforme.
3. **Questions** : toutes en un seul `AskUserQuestion`, avant de déléguer.
4. **Exigence d'abord** : si elle manque, `heimdall-documentaliste` prépare ou complète le changement OpenSpec (skills `openspec-*` du poste).
5. **Développer** : `heimdall-developpeur` (tests d'abord) sur des fichiers disjoints de ceux des autres agents.
6. **Relire** : `heimdall-relecteur`, sans lui donner la conclusion de l'auteur.
7. **Documenter** : `heimdall-documentaliste` si l'architecture ou un état publié change (arc42, ADR `Proposé`, traçabilité).
8. **Contrôler** : `heimdall-controleur`. Terminer par le compte rendu du superviseur ; pas de push ni de fusion (voir `/heimdall:pr`).

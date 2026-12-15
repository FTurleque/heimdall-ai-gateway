---
description: Prépare ou rejoue la qualification d'un profil de HEIMDALL (Windows, Compose) en boucle locale, recettes T01 à T10, rapport dans docs/benchmarks/
argument-hint: <windows | compose>
allowed-tools: Agent, Read, Grep, Glob, Bash(git status*), Bash(git log*), Bash(node --version*), Bash(java -version*), Bash(mvn --version*), AskUserQuestion
---

Profil : $ARGUMENTS

1. Lis `docs/project/STATUS.md` et `docs/benchmarks/m1/qualification.md`. Si une autre session mène H-10 (le superviseur ou le porteur le dit), n'écris ni dans `docs/benchmarks/m1/` ni dans `openspec/changes/resume-local/` : prépare et rends un plan.
2. Pose en un seul `AskUserQuestion` ce qui manque (profil, moteur à utiliser, autorisation de lancer Docker) ; sinon rien.
3. Lance `heimdall-qualification` (skill `heimdall-qualification-mesures`) : prérequis lus sans rien installer ni télécharger, un profil à la fois, boucle locale seulement, corpus synthétique.
4. Fais relire le rapport par `heimdall-relecteur`, puis `heimdall-controleur` pour les contrôles documentaires.
5. Rends les recettes T01 à T10 avec preuve, les indéterminés, et les décisions qui reviennent au propriétaire (SEC-001, ARCH-002).

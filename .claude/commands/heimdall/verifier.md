---
description: Exécute les contrôles de HEIMDALL adaptés aux fichiers modifiés (ou à une portée donnée) et rend un compte rendu qui sépare réussi, échoué et indéterminé
argument-hint: [documentation | banc | prototype | config | tout]
allowed-tools: Agent, Read, Grep, Glob, Bash(git diff*), Bash(git status*)
---

Portée demandée : $ARGUMENTS (vide : déduire la portée de `git diff --name-only origin/main...HEAD` et des fichiers non commités).

Lance l'agent `heimdall-controleur` avec cette portée et le skill `heimdall-verification` : `documentation` = `verify` des fondations et `archgate check` ; `banc` = `node --test "benchmarks/tests/*.test.mjs"` ; `prototype` = `mvn -f prototypes/quarkus-gateway/pom.xml verify` (JDK 21) ; `config` = `node --test ".claude/hooks/tests/*.test.mjs"` ; `tout` = l'ensemble.

Reprends son compte rendu tel quel : un contrôle non exécuté reste « indéterminé », jamais « réussi ». Ne corrige rien ; propose la commande ou l'agent qui corrigerait (`/heimdall:corriger`).

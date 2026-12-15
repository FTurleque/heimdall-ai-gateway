---
description: Rejoue une mesure du banc de HEIMDALL (M0 ou passerelle M1) après un changement de paramètre, avec publication honnête des échecs et des données absentes
argument-hint: <m0 | m1 | test> [paramètre modifié]
allowed-tools: Agent, Read, Grep, Glob, Bash(git status*), Bash(node --test*), Bash(node --version*), AskUserQuestion
---

Mesure : $ARGUMENTS

- `test` : `node --test "benchmarks/tests/*.test.mjs"` seulement (via `heimdall-controleur`).
- `m1` : `node benchmarks/m1.mjs` après `mvn -f prototypes/quarkus-gateway/pom.xml package` (JDK 21) ; lancer `heimdall-qualification`, qui consigne dans `docs/benchmarks/m1/mesures-passerelle.*` seulement si aucune autre session n'y écrit.
- `m0` : étapes de `benchmarks/run.ps1` ; `preparer` télécharge des outils : ne le lancer qu'avec l'accord explicite du porteur (un seul `AskUserQuestion`).

Règles : boucle locale, corpus synthétique, aucun appel payant ; simulé et réel séparés ; absent n'est pas zéro ; non exécuté = « indéterminé ». Rends les chiffres avec commande, versions et horodatage.

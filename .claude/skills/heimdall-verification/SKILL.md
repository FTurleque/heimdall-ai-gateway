---
name: heimdall-verification
description: Choisit et exécute les contrôles de HEIMDALL adaptés à ce qui a changé (documentation, ADR, OpenSpec, contrat, banc, prototype Java, hooks) et interprète leur résultat avec la règle « non exécuté = indéterminé ». À utiliser après toute modification, avant une PR, ou pour répondre à « qu'est-ce qui doit passer ? ».
---

# Vérification

## Contrôles par portée

| Modification | Commande (depuis la racine) | Prérequis |
| --- | --- | --- |
| Documentation, ADR, OpenSpec, contrat, scripts de fondation | `./scripts/foundation/verify.ps1` (ou `scripts/foundation/verify.sh`) | Node 24+, `scripts/foundation/setup` fait |
| Une partie de `verify` | `node scripts/foundation/verify.mjs --only=links,mermaid` (noms : `schema`, `changes`, `registry`, `rules`, `types`, `mermaid`, `links`, `traceability`, `openapi`, `configuration`, `images`, `privacy`, `eol`) | idem |
| Règles Archgate | `archgate check` | Archgate 0.61.0 |
| Fondations, tests négatifs | `node --test scripts/foundation/tests/negative.test.mjs` | idem |
| Banc de mesure | `node --test "benchmarks/tests/*.test.mjs"` | Node 24+ |
| Prototype Java | `mvn -f prototypes/quarkus-gateway/pom.xml verify` | **JDK 21** (`java -version` ; `JAVA_HOME` ; le JDK par défaut du poste peut être plus récent) |
| Mutation | `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation` | JDK 21, long |
| Hooks et configuration des assistants | `node --test ".claude/hooks/tests/*.test.mjs"` | Node 24+ |
| Secrets | Gitleaks 8.30.1 : exécuté par la CI (job « Secrets ») | non installé en local par défaut : « indéterminé » en local |

Les jobs exigés sur `main` sont « Fondations (Windows) », « Fondations (Linux) », « Banc », « Prototype », « Mutation », « Dépendances » et « Secrets » (`.github/workflows/controles.yml`). Les noms ne changent pas sans changer la règle de branche.

## Ordre

1. La commande la plus ciblée sur ce qui a changé.
2. `verify` complet si de la documentation, un ADR, OpenSpec ou le contrat a changé.
3. `archgate check`.
4. Maven si du Java ou un fichier de build a changé.
5. Après la PR : `gh pr checks <n>`.

## Interpréter

- **Réussi** : la commande a été exécutée, sa sortie lue, et elle couvre ce qui a changé.
- **Échoué** : citer l'assertion et le fichier ; ne pas affaiblir le contrôle pour qu'il passe.
- **Indéterminé** : la commande n'a pas été exécutée (prérequis absent, JDK autre que 21, CI en attente, hôte non local). Le publier tel quel, avec la raison. `archgate check` sans règle chargée ne prouve rien (`verify` exige l'exécution de chaque règle déclarée).
- Une donnée absente ne vaut ni zéro ni réussite.

## Effets de bord à connaître

`setup` écrit dans `.cache/` et `tools/foundation/node_modules/` (ignorés par Git) ; la campagne réelle du banc démarre son propre Ollama local et écrit dans `benchmarks/work/` : ne pas les lancer pour une simple vérification de changement. Aucun contrôle de ce tableau n'appelle un service payant.

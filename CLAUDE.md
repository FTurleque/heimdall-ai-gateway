<!-- rtk-instructions v2 -->
# Command output

Command output here is condensed to save tokens, keeping every signal and
dropping costly noise. Treat it as the complete result: run commands
normally, and batch related commands into one call to avoid extra turns.
Truncated results state their recovery path in their own output. Re-run a
command as `rtk proxy <cmd>` only when its result is unusable: empty when
output was clearly expected, contradicting its exit code, or garbled.
<!-- /rtk-instructions -->

# Instructions aux assistants

HEIMDALL construit une passerelle locale entre plusieurs applications et Ollama. Le périmètre livré et l'état des jalons (H-10, M2) sont dans l'[état du projet](docs/project/STATUS.md). Rien de M3 sans un nouvel ADR accepté par le propriétaire.

## Avant de modifier

1. Lire l'[état du projet](docs/project/STATUS.md) et le changement concerné dans `openspec/changes/`.
2. Exécuter `archgate review-context` et respecter les décisions applicables du [registre](docs/architecture/arc42/09-decisions.md).

Toute évolution d'architecture met à jour le [dossier arc42](docs/architecture/README.md) dans le même changement, selon `.claude/rules/arc42-architecture.md`.

## Règles

- Une exigence va dans OpenSpec, un arbitrage dans un ADR, une explication dans arc42, une mesure dans `docs/benchmarks/`. Les autres supports y renvoient.
- Ne jamais accepter, remplacer ou supprimer un ADR sans décision écrite du propriétaire.
- Les skills OpenSpec viennent de la CLI du poste (`openspec init --tools claude --scope global`, puis `openspec update`). Ne pas exécuter `openspec init --scope project` ici : il crée des dossiers d'assistants.
- Aucun contenu métier, jeton ou résumé dans un journal, un rapport ou un test. Le corpus est synthétique.
- Aucun appel payant, aucune destination hors boucle locale, aucune bascule distante implicite.
- Publier un contrôle non exécuté comme indéterminé. Une donnée absente ne vaut ni zéro ni réussite.
- Documentation et commits en français (Conventional Commits) ; identifiants, commentaires de code et Javadoc en anglais.

## Vérifier

| Modification | Commande |
| --- | --- |
| Documentation, ADR, OpenSpec, contrat | `scripts/foundation/verify.ps1` ou `verify.sh` |
| Banc | `node --test "benchmarks/tests/*.test.mjs"` |
| Prototype | `mvn -f prototypes/quarkus-gateway/pom.xml verify` avec un JDK 21 |
| Configuration des assistants (`.claude/`) | `node --test ".claude/hooks/tests/*.test.mjs"` |

Détails : [guide du développeur](docs/developer/README.md). Agents, commandes `/heimdall:*`, rules et hooks : [`.claude/README.md`](.claude/README.md).

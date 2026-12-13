# Instructions aux assistants

HEIMDALL étudie une passerelle locale entre plusieurs applications et Ollama. Aucune capacité n'est livrée ; seul le jalon M0 (mesurer et décider) est engagé. Ne pas commencer M1 avant la décision du propriétaire sur ADR-0001.

## Avant de modifier

1. Lire l'[état du projet](docs/project/STATUS.md) et le changement concerné dans `openspec/changes/`.
2. Exécuter `archgate review-context` et respecter les décisions applicables du [registre](docs/architecture/adr/README.md).

## Règles

- Une exigence va dans OpenSpec, un arbitrage dans un ADR, une explication dans arc42, une mesure dans `docs/benchmarks/`. Les autres supports y renvoient.
- Ne jamais accepter, remplacer ou supprimer un ADR sans décision écrite du propriétaire.
- Ne pas modifier à la main les skills `openspec*` des dossiers d'assistants : `scripts/foundation/setup` les produit.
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

Détails : [guide du développeur](docs/developer/README.md).

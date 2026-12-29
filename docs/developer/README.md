# Guide du développeur

| Besoin | Page |
| --- | --- |
| Spécifier un changement | [OpenSpec](openspec.md) |
| Prendre ou contrôler une décision | [Archgate](archgate.md) |
| Décrire l'architecture | [arc42](arc42.md) |
| Changer de version, publier une version, comprendre le client de référence | [Version et client](versions.md) |
| Savoir quel contrôle s'exécute, et quand | [Contrôles](controles.md) |
| Rejouer les mesures | [Banc de mesure](../benchmarks/README.md) |
| Utiliser les assistants (agents, commandes, hooks) | [Configuration Claude Code](../../.claude/README.md) |

## Installer et vérifier

Prérequis : Git, Node.js 24.15 ou plus récent en version 24, ou 26 et suivantes ([intervalle](controles.md#versions-figées)), et npm. Les outils épinglés vont dans des dossiers ignorés par Git ; les réglages globaux du poste ne changent pas.

```powershell
./scripts/foundation/setup.ps1
```

```powershell
./scripts/foundation/verify.ps1
```

Sous Linux : `scripts/foundation/setup.sh`, puis `scripts/foundation/verify.sh`. `setup --check` diagnostique sans écrire.

Les tests négatifs abîment une copie isolée et vérifient que chaque contrôle détecte le défaut :

```powershell
node --test scripts/foundation/tests/negative.test.mjs
```

## Restaurer

Toute modification produite par `setup` est visible dans `git diff` et s'annule avec `git restore <chemin>`. Supprimer `.cache/` et `tools/foundation/node_modules/` efface les outils installés.

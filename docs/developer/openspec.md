# OpenSpec

OpenSpec porte le comportement exigé. Version épinglée dans `tools/foundation/package.json`.

## Où écrire quoi

| Dossier | Contenu |
| --- | --- |
| `openspec/changes/<nom>/` | Changement en cours : `proposal.md`, deltas de `specs/`, `design.md`, `tasks.md` |
| `openspec/specs/` | Exigences consolidées, produites par l'archivage |
| `docs/` | Explications durables : architecture, protocole, exploitation |

Le schéma par défaut est `detailed-uml`, dérivé de `spec-driven` 2.2.0. Le champ `schema` de `.openspec.yaml` fixe celui d'un changement : `resume-local` reste en `spec-driven`.

## Commandes

Après `setup`, depuis la racine :

```powershell
npm --prefix tools/foundation exec -- openspec validate --all --strict
```

Remplacer la fin par `status --change <nom>`, `instructions design --change <nom>` ou `schema validate detailed-uml`.

## Ce que l'archivage conserve

Essai mené sur un changement fictif dans une copie temporaire :

- `## Purpose` et les blocs d'exigence sont copiés dans `openspec/specs/`, y compris un diagramme placé **dans** une exigence ;
- une section libre du delta disparaît, et `openspec archive -y` réussit même si la validation stricte échoue ;
- `design.md` reste dans l'archive, dont le déplacement casse les liens relatifs.

Avant d'archiver : valider en mode strict, reporter les diagrammes et règles détaillées dans `docs/`, puis corriger les liens.

## Skills de Claude Code

Le dépôt ne versionne que `.claude/skills/openspec*`. `setup` les génère dans `.cache/` avec une configuration utilisateur isolée, puis les copie. Ils ne se modifient pas à la main ; le contrôle `integrations` signale tout écart. OpenSpec 2.x n'installe pas de commande `/opsx:*`.

Ne pas exécuter `openspec init` ou `openspec update` à la racine : la CLI y ajoute `.agents/`, et une cinquantaine de dossiers avec `--tools all`.

## Mettre à niveau

1. Changer la version dans `tools/foundation/package.json`, puis exécuter `npm install --package-lock-only` et `npm audit` dans ce dossier.
2. Comparer le schéma `spec-driven` installé à `openspec/schemas/detailed-uml/`, adapter, puis reporter les empreintes dans `tools/foundation/versions.json`.
3. Relancer `setup`, relire le diff généré dans un commit séparé, puis `verify`.

Retour : annuler ces commits et relancer `setup`.

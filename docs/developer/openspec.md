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

Les skills `openspec*` viennent de l'installation personnelle (`~/.claude/skills/`) ; le dépôt n'en versionne aucun. Ils appellent la commande `openspec` du poste, alors que `verify` utilise la version épinglée. Après une mise à jour personnelle, `verify --only=schema,changes` confirme que les changements restent valides.

Installation : `openspec init --tools claude --scope global`. Mise à jour : `openspec update`, qui réécrit les skills du poste sans toucher au dépôt. Ne pas exécuter `openspec init --scope project` à la racine : la CLI y ajoute des dossiers d'assistants.

## Mettre à niveau

1. Changer la version dans `tools/foundation/package.json`, puis exécuter `npm install --package-lock-only` et `npm audit` dans ce dossier.
2. Comparer le schéma `spec-driven` installé à `openspec/schemas/detailed-uml/`, adapter, puis reporter les empreintes dans `tools/foundation/versions.json`.
3. Relancer `setup`, puis `verify`.

Retour : annuler ces commits et relancer `setup`.

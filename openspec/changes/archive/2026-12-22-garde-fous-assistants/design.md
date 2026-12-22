# Design

## Context

Besoin et preuves : `proposal.md`. Le hook d'édition refuse déjà un fichier de secret et demande confirmation pour la configuration des assistants (`.claude/hooks/rules-paths.mjs`).

## Goals / Non-Goals

**Goals:** même décision pour la même action, quel que soit l'outil.

**Non-Goals:** contenir un attaquant déterminé qui dispose du shell.

## Composants et contrats

| Commande | Décision |
| --- | --- |
| Écriture, déplacement ou suppression visant `.env*`, `*.pem`, `*.key`, `*.p12`, `*.pfx`, `*.jks` | refus |
| Lecture de ces fichiers (`cat`, `type`, `head`, `tail`, `less`, `Get-Content`) | refus |
| Écriture, déplacement ou suppression visant `.claude/hooks/`, `.claude/settings.json`, `.claude/settings.local.json` | confirmation |
| `curl`, `wget` et équivalents vers un hôte sans schéma hors boucle locale | confirmation ; refus pour une API de modèle payante |
| `node -e`, `python -c`, `nc` | confirmation |
| `eval <texte>` | le texte est jugé comme une commande |
| `gh api` avec `-f`, `-F` ou `--input` et sans méthode | confirmation, comme un POST |
| `git diff`, `git log`, `git show` avec `--output` | confirmation |
| `gh pr checkout` | confirmation |
| `.env.example`, boucle locale, lecture des hooks | passe |

## Flux et états

Non applicable : chaque commande se juge seule, sans état.

## Decisions

- **D1 — Une seule liste de chemins protégés**, placée dans `_common.mjs` et lue par les deux hooks. Écarté : une copie dans `rules-bash.mjs`, qui divergerait.
- **D2 — Garder `node --test`, `verify` et `mvn verify` autorisés.** Ces commandes servent à chaque changement et une permission ne connaît pas l'origine de la branche. Le risque vient de l'arrivée d'un code non relu : la confirmation porte sur `gh pr checkout`, et une règle écrite demande de lire une PR externe ou de Dependabot par `gh pr diff`. Écarté : les passer en confirmation, qui habitue à accepter sans lire.
- **D3 — Tester la lecture de la vraie page d'état.** Un test appelle `h10State` sur le dépôt et échoue sur `unknown`. Écarté : un fichier d'état séparé, seconde source à tenir.
- **D4 — Documenter les angles restants** dans `.claude/README.md`, à côté de l'échec ouvert.

## Sécurité et confidentialité

Un motif de refus cite le chemin, jamais le contenu du fichier.

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable : la raison de la décision s'affiche dans l'assistant.

## Vérification

Pour chaque ligne de la table, un cas qui bloque et un cas qui passe dans `.claude/hooks/tests/hooks.test.mjs`, sous Bash et sous PowerShell quand la syntaxe diffère. Les tests s'exécutent en CI, sous Windows et Linux.

## Migration Plan

Fusionner, puis ouvrir une nouvelle session. Retour : annuler les commits. Aucun client n'est concerné : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Confirmations trop fréquentes sur `node -e`] → relever les cas pendant une semaine, puis ajuster la table.
- [Faux refus sur un nom de fichier proche] → cas passants obligatoires dans les tests.

## Open Questions

Aucune.

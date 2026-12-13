# Matrice des intégrations OpenSpec

Fichier produit par `scripts/foundation/setup` à partir de la CLI OpenSpec 2.2.0. Ne pas le modifier à la main.

- 87 intégrations, 52 dossiers distincts : plusieurs outils lisent le même dossier.
- 12 workflows partout : `explore`, `propose`, `new-change`, `continue-change`, `ff-change`, `apply-change`, `update-change`, `verify-change`, `sync-specs`, `archive-change`, `bulk-archive-change`, `onboard`. Le skill d'entrée `openspec` s'y ajoute.
- Format unique : OpenSpec 2.x n'installe que des skills. Aucune commande `/opsx:*` n'est générée, pour aucun outil.
- « Générée » signifie que les fichiers existent et sont identiques à ceux de la CLI. « Non testée » signifie qu'aucun essai n'a eu lieu dans l'outil.
- « Action requise » : l'outil demande un réglage décrit par la sortie de `openspec init`.

| Outil | Identifiant | Workflows | Format | Chemin | Génération | Exécution |
| --- | --- | --- | --- | --- | --- | --- |
| Amp | `amp` | 12 | skill | `.agents/skills/` | générée | non testée |
| Antigravity | `antigravity` | 12 | skill | `.agents/skills/` | générée | non testée |
| AtomCode | `atomcode` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Auggie (Augment CLI) | `auggie` | 12 | skill | `.augment/skills/` | générée | non testée |
| IBM Bob | `bob` | 12 | skill | `.bob/skills/` | générée | non testée |
| Claude Code | `claude` | 12 | skill | `.claude/skills/` | générée | Claude Code 2.x, skills visibles en session |
| Cline | `cline` | 12 | skill | `.agents/skills/` | générée | non testée |
| Command Code | `command-code` | 12 | skill | `.commandcode/skills/` | générée | non testée |
| CodeArts | `codeartsagent` | 12 | skill | `.codeartsdoer/skills/` | générée | non testée |
| Codex | `codex` | 12 | skill | `.agents/skills/` | générée | non testée |
| DeepSeek Harness | `dsh` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Devin Desktop (formerly Windsurf) | `devin` | 12 | skill | `.devin/skills/` | générée | non testée |
| ForgeCode | `forgecode` | 12 | skill | `.forge/skills/` | générée | non testée |
| CodeBuddy Code (CLI) | `codebuddy` | 12 | skill | `.codebuddy/skills/` | générée | non testée |
| Code Studio | `codestudio` | 12 | skill | `.codestudio/skills/` | générée | non testée |
| Continue | `continue` | 12 | skill | `.continue/skills/` | générée | non testée |
| CoStrict | `costrict` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Crush | `crush` | 12 | skill | `.crush/skills/` | générée | non testée |
| Cursor | `cursor` | 12 | skill | `.agents/skills/` | générée | non testée |
| EasyCode | `easycode` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Factory Droid | `factory` | 12 | skill | `.agents/skills/` | générée | non testée |
| Gemini CLI | `gemini` | 12 | skill | `.agents/skills/` | générée | non testée |
| GitHub Copilot | `github-copilot` | 12 | skill | `.agents/skills/` | générée | non testée |
| GigaCode | `gigacode` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Grok Build | `grok` | 12 | skill | `.grok/skills/` | générée | non testée |
| GSD | `gsd` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Hermes Agent | `hermes` | 12 | skill | `.hermes/skills/` | générée, action requise | non testée |
| iFlow | `iflow` | 12 | skill | `.iflow/skills/` | générée | non testée |
| Junie | `junie` | 12 | skill | `.junie/skills/` | générée | non testée |
| Kilo Code | `kilocode` | 12 | skill | `.agents/skills/` | générée | non testée |
| Kimi Code | `kimi` | 12 | skill | `.agents/skills/` | générée | non testée |
| Kiro | `kiro` | 12 | skill | `.kiro/skills/` | générée | non testée |
| Lingma | `lingma` | 12 | skill | `.lingma/skills/` | générée | non testée |
| MiniMax Code | `minimax-code` | 12 | skill | `.minimax/skills/` | générée | non testée |
| Mistral Vibe | `vibe` | 12 | skill | `.vibe/skills/` | générée | non testée |
| Oh My Pi | `oh-my-pi` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| OpenCode | `opencode` | 12 | skill | `.agents/skills/` | générée | non testée |
| Pi | `pi` | 12 | skill | `.agents/skills/` | générée | non testée |
| SourceCraft Code Assistant | `codeassistant` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Qoder | `qoder` | 12 | skill | `.qoder/skills/` | générée | non testée |
| Qwen Code | `qwen` | 12 | skill | `.qwen/skills/` | générée | non testée |
| Rovo Dev CLI | `rovodev` | 12 | skill | `.rovodev/skills/` | générée | non testée |
| Zoo Code | `roocode` | 12 | skill | `.roo/skills/` | générée | non testée |
| Trae | `trae` | 12 | skill | `.trae/skills/` | générée | non testée |
| Veai | `veai` | 12 | skill | `.agents/skills/` | générée, action requise | non testée |
| Warp | `warp` | 12 | skill | `.agents/skills/` | générée | non testée |
| Zed Agent | `zed` | 12 | skill | `.agents/skills/` | générée | non testée |
| ZCode | `zcode` | 12 | skill | `.zcode/skills/` | générée | non testée |
| Other / Universal (shared .agents skills) | `agents` | 12 | skill | `.agents/skills/` | générée | non testée |
| AiderDesk | `aider-desk` | 12 | skill | `.aider-desk/skills/` | générée | non testée |
| Antigravity CLI | `antigravity-cli` | 12 | skill | `.agents/skills/` | générée | non testée |
| AstrBot | `astrbot` | 12 | skill | `data/skills/` | générée | non testée |
| Autohand Code CLI | `autohand-code` | 12 | skill | `.autohand/skills/` | générée | non testée |
| OpenClaw | `openclaw` | 12 | skill | `skills/` | générée | non testée |
| Codemaker | `codemaker` | 12 | skill | `.codemaker/skills/` | générée | non testée |
| Cortex Code | `cortex` | 12 | skill | `.cortex/skills/` | générée | non testée |
| Deep Agents | `deepagents` | 12 | skill | `.agents/skills/` | générée | non testée |
| Dexto | `dexto` | 12 | skill | `.agents/skills/` | générée | non testée |
| Eve | `eve` | 12 | skill | `agent/skills/` | générée | non testée |
| Firebender | `firebender` | 12 | skill | `.agents/skills/` | générée | non testée |
| fx | `fx` | 12 | skill | `.agents/skills/` | générée | non testée |
| Goose | `goose` | 12 | skill | `.goose/skills/` | générée | non testée |
| inference.sh | `inference-sh` | 12 | skill | `.inferencesh/skills/` | générée | non testée |
| Jazz | `jazz` | 12 | skill | `.jazz/skills/` | générée | non testée |
| Kimchi | `kimchi` | 12 | skill | `.kimchi/skills/` | générée | non testée |
| Kode | `kode` | 12 | skill | `.kode/skills/` | générée | non testée |
| Loaf | `loaf` | 12 | skill | `.agents/skills/` | générée | non testée |
| MCPJam | `mcpjam` | 12 | skill | `.mcpjam/skills/` | générée | non testée |
| Moxby | `moxby` | 12 | skill | `.moxby/skills/` | générée | non testée |
| Mux | `mux` | 12 | skill | `.mux/skills/` | générée | non testée |
| OpenHands | `openhands` | 12 | skill | `.openhands/skills/` | générée | non testée |
| Ona | `ona` | 12 | skill | `.ona/skills/` | générée | non testée |
| Posit Assistant | `posit-assistant` | 12 | skill | `.posit/assistant/skills/` | générée | non testée |
| Qoder CN | `qoder-cn` | 12 | skill | `.qoder/skills/` | générée | non testée |
| Replit | `replit` | 12 | skill | `.agents/skills/` | générée | non testée |
| Reasonix | `reasonix` | 12 | skill | `.reasonix/skills/` | générée | non testée |
| Sarvam Code | `sarvam-code` | 12 | skill | `.agents/skills/` | générée | non testée |
| Tabnine CLI | `tabnine-cli` | 12 | skill | `.tabnine/agent/skills/` | générée | non testée |
| Terramind | `terramind` | 12 | skill | `.terramind/skills/` | générée | non testée |
| Tinycloud | `tinycloud` | 12 | skill | `.tinycloud/skills/` | générée | non testée |
| Trae CN | `trae-cn` | 12 | skill | `.trae/skills/` | générée | non testée |
| Zencoder | `zencoder` | 12 | skill | `.zencoder/skills/` | générée | non testée |
| Zenflow | `zenflow` | 12 | skill | `.zencoder/skills/` | générée | non testée |
| Neovate | `neovate` | 12 | skill | `.neovate/skills/` | générée | non testée |
| Pochi | `pochi` | 12 | skill | `.pochi/skills/` | générée | non testée |
| PromptScript | `promptscript` | 12 | skill | `.agents/skills/` | générée | non testée |
| AdaL | `adal` | 12 | skill | `.adal/skills/` | générée | non testée |

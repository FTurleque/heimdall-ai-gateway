# Tasks

## 1. Hooks

- [ ] 1.1 H-46 — Refuser une référence qui commence par `+` dans `judgePush` (AUD-QUA-08). Parties : Garde-fous des assistants. Fin : `+branche` et `+HEAD:branche` refusés, `branche` accepté, sous Bash et PowerShell. Preuve : `.claude/hooks/tests/hooks.test.mjs`
- [ ] 1.2 H-46 — Exiger que chaque dossier possible soit dans le worktree de la campagne pour archiver sans confirmation (AUD-SEC-17). Parties : Garde-fous des assistants. Fin : un `cd` qui sort du worktree demande confirmation ; `(cd <worktree> && openspec archive <changement> --yes)`, lancé depuis le dossier principal, passe : après `cd X &&`, seul X est possible, après `;`, `||` ou `|`, chaque dossier le reste. Preuve : même fichier de tests
- [ ] 1.3 H-46 — Faire cesser l'accord quand chaque changement du plan est archivé (AUD-SEC-18). Parties : Garde-fous des assistants. Fin : plan entièrement archivé, archivage et ADR ouvert demandent confirmation ; plan en cours, ils passent. Preuve : même fichier de tests
- [ ] 1.4 H-46 — Refuser l'écriture d'un manifeste par le shell et renvoyer vers l'édition (AUD-SEC-19). Parties : Garde-fous des assistants. Fin : redirection, `tee` et copie d'une source non confirmée refusés ; copie d'un manifeste confirmé acceptée ; l'édition affiche les ADR ouverts. Preuve : même fichier de tests

## 2. Consignes

- [ ] 2.1 H-46 — Donner la commande de `prototypes/java-client/` dans `CLAUDE.md`, `.claude/rules/java-prototype.md`, les skills `heimdall-verification` et `heimdall-audit` et les agents concernés ; ajouter `versions` à la liste `--only` (AUD-DOC-28). Fin : la liste du skill égale celle de `verify.mjs`. Preuve : test qui compare les deux listes, dans `.claude/hooks/tests/`
- [ ] 2.2 H-46 — Remplacer la porte H-10 écrite dans les consignes par un renvoi à `docs/project/STATUS.md`, et citer ARCH-009 à ARCH-012 et ARCH-015 où ils s'appliquent (AUD-DOC-28). Fin : le hook garde sa lecture de l'état. Preuve : recherche de « fin de H-10 » dans `.claude/` et `CLAUDE.md`, dont chaque résultat est justifié

## 3. Clôture

- [ ] 3.1 H-46 — Mettre à jour « Garde-fous » et l'effet de l'accord dans `.claude/README.md`, avec les deux vues du design. Preuve : `verify --only=links,mermaid`
- [ ] 3.2 H-46 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=links`
- [ ] 3.3 H-46 — Exécuter les tests des hooks et `scripts/foundation/verify`. Fin : sortie 0, nombre de tests supérieur à celui de `main`

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

# Langue, commits et branches

- Documentation, messages de commit, descriptions de PR : **français**.
- Identifiants, commentaires de code et Javadoc : **anglais**. Un commentaire décrit ce que le code fait ou pourquoi ; il ne raconte ni le changement ni l'état précédent.
- Commits au format Conventional Commits : `type(portée): verbe à l'infinitif…`, un sujet par commit. Types : `feat`, `fix`, `docs`, `chore`, `refactor`, `test`, `ci`, `build`, `perf`, `style`, `revert`.
- Branche thématique (`docs/`, `feat/`, `fix/`, `ci/`, `chore/`, `refactor/`, `test/`) ; jamais de commit direct sur `main`. Un worktree se crée sous `.claude/worktrees/<nom>` (ignoré par Git), jamais à côté du dépôt.
- Ajouter à chaque commit les lignes d'attribution demandées par l'environnement.
- Fichiers temporaires dans le scratchpad de la session ; artefacts à conserver dans un dossier de build ignoré par Git (`target/`, `.cache/`, `benchmarks/work/`).
- Prose durable (ADR, arc42, README) : décrire l'état présent, jamais l'historique de la modification (« auparavant », « extrait de », « ne… plus »). Git porte l'historique.

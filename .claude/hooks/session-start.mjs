// SessionStart: short briefing with the gates of the project, read from the repository (no network, no write).
import { execFileSync } from 'node:child_process';
import { additionalContext, emit, h10State, projectRoot, run } from './_common.mjs';

function branch() {
  try {
    return execFileSync('git', ['branch', '--show-current'], { cwd: projectRoot(), encoding: 'utf8', timeout: 3000, stdio: ['ignore', 'pipe', 'ignore'] }).trim() || '(HEAD détachée)';
  } catch {
    // no git, no repository or too slow: the briefing says so and goes on
    return 'non déterminée';
  }
}

function briefing(root = projectRoot(), currentBranch = branch()) {
  const gate = h10State(root);
  return [
    `HEIMDALL — branche ${currentBranch}. H-10 : ${gate.text} (${gate.state === 'closed' ? 'M2 ouvrable' : 'aucun code M2 avant sa fin'}). Rien de M3 sans nouvel ADR accepté.`,
    'Portes : une exigence va dans OpenSpec, un arbitrage dans un ADR (jamais accepté ni remplacé sans décision écrite du propriétaire), une explication dans arc42, une mesure dans docs/benchmarks/.',
    'Contrôle non exécuté = « indéterminé ». Aucun contenu métier ni jeton ; aucun appel payant ni destination hors boucle locale.',
    'Point d\'entrée : /heimdall:superviser <objectif>, ou /heimdall:statut. Guide : .claude/README.md.',
  ];
}

run(() => emit(additionalContext('SessionStart', briefing())));

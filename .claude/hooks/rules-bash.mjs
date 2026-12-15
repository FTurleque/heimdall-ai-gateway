// Rules of the Bash / PowerShell guard: Git, GitHub, OpenSpec and network governance of HEIMDALL.
//
// Refuses: forced push, push that updates `main`, `--no-verify`, `openspec init` outside the global scope,
// `gh pr merge --admin`, deletion or rewrite of an ADR from the shell, calls to a paid model API.
// Asks: `git reset --hard`, `git clean -f`, discarding the whole tree, `git push --force-with-lease`,
// `openspec init --scope global`, `archgate init`, mutating `gh api`, any HTTP call to a non-loopback host.
// Warns (context for the model): a commit message that is not a Conventional Commit.
//
// The guard judges what is listed here and passes the rest: command substitutions, `eval`, aliases,
// functions and `xargs` are not followed. Permissions in settings.json stay the first line of defence.
import { execFileSync } from 'node:child_process';
import path from 'node:path';
import { ADR_DIRECTORY, PROTECTED_BRANCHES, authorizedAdrs } from './_common.mjs';

const WRAPPERS = new Set(['rtk', 'proxy', 'env', 'command', 'time', 'nohup', 'sudo', 'exec', 'call']);
const SHELLS = new Set(['bash', 'sh', 'zsh', 'pwsh', 'powershell', 'cmd']);
const SHELL_FLAGS = new Set(['-c', '-command', '/c']);
const HTTP_PROGRAMS = new Set(['curl', 'wget', 'invoke-webrequest', 'iwr', 'invoke-restmethod', 'irm', 'http', 'https']);
const MUTATORS = new Set(['rm', 'rmdir', 'del', 'erase', 'remove-item', 'ri', 'rd', 'mv', 'move', 'move-item', 'mi',
  'cp', 'copy', 'copy-item', 'ci', 'sed', 'tee', 'set-content', 'sc', 'add-content', 'ac', 'out-file', 'clear-content',
  'rename-item', 'rni', 'truncate', 'dd', 'install']);
const PAID_HOSTS = /(^|\.)(openai\.com|openai\.azure\.com|anthropic\.com|mistral\.ai|cohere\.(ai|com)|groq\.com|openrouter\.ai|together\.(ai|xyz)|perplexity\.ai|deepseek\.com|x\.ai|fireworks\.ai|replicate\.com|generativelanguage\.googleapis\.com|aiplatform\.googleapis\.com)$/i;
const CONVENTIONAL = /^(feat|fix|docs|chore|refactor|test|ci|build|perf|style|revert)(\([^)\s]+\))?!?: \S/;
const PUSH_VALUE_OPTIONS = new Set(['-o', '--push-option', '--receive-pack', '--exec', '--repo']);
const GIT_VALUE_OPTIONS = new Set(['-c', '--git-dir', '--work-tree', '--namespace', '--exec-path', '--config-env']);

/** Text of heredocs and here-strings replaced, so that their prose is not read as commands. */
function maskHeredocs(text) {
  return text
    .replace(/<<-?[ \t]*(['"]?)([A-Za-z_]\w*)\1([^\n]*)\n[\s\S]*?\n[ \t]*\2[ \t]*(?=\r?\n|$|\)|"|')/g, (_m, _q, tag, rest) => `<<${tag}${rest}\n${tag}`)
    .replace(/@(['"])[ \t]*\r?\n[\s\S]*?\r?\n\1@/g, "''");
}

/** The simple commands of a shell text, each as its list of unquoted words. */
export function splitCommands(command, powershell = false) {
  const text = maskHeredocs(command ?? '');
  const escape = powershell ? '`' : '\\';
  const commands = [];
  let words = [];
  let word = null;
  let quote = null;
  const pushWord = () => { if (word !== null) { words.push(word); word = null; } };
  const endCommand = () => { pushWord(); if (words.length) commands.push(words); words = []; };
  for (let index = 0; index < text.length; index++) {
    const char = text[index];
    const next = text[index + 1];
    if (quote) {
      if (char === quote) {
        if (powershell && quote === "'" && next === "'") { word += "'"; index++; } else quote = null;
      } else if (quote === '"' && char === escape && next !== undefined && (powershell || /["\\$`]/.test(next))) {
        word += next;
        index++;
      } else word += char;
      continue;
    }
    if (char === "'" || char === '"') { quote = char; word ??= ''; continue; }
    if (char === escape && next !== undefined && (powershell || /[\s"'\\$]/.test(next))) {
      word = (word ?? '') + next;
      index++;
      continue;
    }
    if (char === '#' && word === null) { while (index < text.length && text[index] !== '\n') index++; index--; continue; }
    if (char === '\n') { endCommand(); continue; }
    if (/[ \t\r]/.test(char)) { pushWord(); continue; }
    if (char === ';' || char === '|') { endCommand(); continue; }
    if (char === '&' && text[index - 1] !== '>' && !powershell) { endCommand(); continue; }
    if (char === '&' && powershell && next === '&') { endCommand(); index++; continue; }
    word = (word ?? '') + char;
  }
  endCommand();
  return commands;
}

const programName = (word) => path.basename(String(word).replace(/\\/g, '/')).toLowerCase().replace(/\.(exe|cmd|bat|ps1)$/, '');

/** The words without leading assignments and wrappers (`rtk proxy git ...` reads `git ...`). */
function unwrap(words) {
  let rest = words;
  while (rest.length && (/^[A-Za-z_]\w*=/.test(rest[0]) || WRAPPERS.has(programName(rest[0])))) rest = rest.slice(1);
  return rest;
}

function currentBranch(directory) {
  try {
    return execFileSync('git', ['-C', directory, 'branch', '--show-current'], { encoding: 'utf8', timeout: 3000, stdio: ['ignore', 'pipe', 'ignore'] }).trim();
  } catch {
    return '';
  }
}

const globToRegExp = (glob) => new RegExp(`^${glob.replace(/[.+^${}()|\\]/g, '\\$&').replace(/\*/g, '.*').replace(/\?/g, '.')}$`);

function parseGit(words, cwd) {
  let index = 1;
  let directory = cwd;
  while (index < words.length && words[index].startsWith('-')) {
    const option = words[index];
    if (option === '-C') { directory = path.resolve(directory || '.', words[index + 1] ?? ''); index += 2; }
    else index += GIT_VALUE_OPTIONS.has(option) ? 2 : 1;
  }
  return { sub: words[index] ?? '', args: words.slice(index + 1), directory };
}

function positionalArguments(args, valueOptions) {
  const found = [];
  for (let index = 0; index < args.length; index++) {
    if (args[index].startsWith('-')) { if (valueOptions.has(args[index])) index++; }
    else found.push(args[index]);
  }
  return found;
}

/** Message of the first `git commit`, from the raw command text; null when it cannot be read. */
export function commitMessage(raw) {
  const heredoc = /commit[\s\S]*?<<-?\s*['"]?(\w+)['"]?[^\n]*\n([\s\S]*?)\n\s*\1/.exec(raw);
  if (heredoc) return heredoc[2].split(/\r?\n/).find((line) => line.trim())?.trim() ?? null;
  const hereString = /-m\s+@(['"])\s*\r?\n([\s\S]*?)\r?\n\1@/.exec(raw);
  if (hereString) return hereString[2].split(/\r?\n/).find((line) => line.trim())?.trim() ?? null;
  const inline = /(?:-m|--message)[ =]+(?:"((?:[^"\\]|\\.)*)"|'([^']*)')/.exec(raw);
  return inline ? (inline[1] ?? inline[2]).trim() : null;
}

class Verdict {
  constructor() { this.deny = null; this.ask = null; this.context = []; }
  refuse(reason) { this.deny ??= reason; }
  confirm(reason) { this.ask ??= reason; }
  note(text) { this.context.push(text); }
  result() {
    if (this.deny) return { decision: 'deny', reason: this.deny, context: this.context };
    if (this.ask) return { decision: 'ask', reason: this.ask, context: this.context };
    return this.context.length ? { decision: null, reason: '', context: this.context } : null;
  }
}

function judgePush(args, directory, verdict, deps) {
  const flags = args.filter((arg) => arg.startsWith('-'));
  if (flags.some((arg) => arg === '--force' || arg.startsWith('--force=') || /^-[A-Za-z]*f[A-Za-z]*$/.test(arg))) {
    verdict.refuse('Push forcé refusé : les branches partagées ne se réécrivent pas. Corriger par un nouveau commit.');
  }
  if (flags.some((arg) => arg.startsWith('--force-with-lease'))) {
    verdict.confirm('Push avec --force-with-lease : confirmer que la réécriture de l\'historique est voulue.');
  }
  if (flags.includes('--no-verify')) verdict.refuse('--no-verify refusé : les hooks et contrôles ne se contournent pas.');
  if (flags.some((arg) => ['--all', '--mirror', '--branches'].includes(arg))) {
    verdict.refuse('Push de toutes les branches refusé : il inclut main. Nommer la branche thématique.');
  }
  const [, ...refspecs] = positionalArguments(args, PUSH_VALUE_OPTIONS);
  if (!refspecs.length) {
    const branch = deps.branch(directory);
    if (PROTECTED_BRANCHES.includes(branch) && !flags.includes('--tags')) {
      verdict.refuse(`La branche courante est ${branch} : pousser depuis une branche thématique puis ouvrir une PR.`);
    }
    return;
  }
  for (const spec of refspecs) {
    let destination = (spec.replace(/^\+/, '').includes(':') ? spec.replace(/^\+/, '').split(':').pop() : spec.replace(/^\+/, ''));
    destination = destination.replace(/^refs\/heads\//, '').replace(/^heads\//, '');
    if (destination === 'HEAD' || destination === '@') destination = deps.branch(directory);
    const isGlob = /[*?[]/.test(destination);
    if (PROTECTED_BRANCHES.includes(destination) || (isGlob && PROTECTED_BRANCHES.some((name) => globToRegExp(destination).test(name)))) {
      verdict.refuse(`Push direct vers ${destination} refusé : passer par une branche thématique et une PR.`);
    }
  }
}

function judgeGit(words, cwd, verdict, deps, raw) {
  const { sub, args, directory } = parseGit(words, cwd);
  if (sub === 'push') judgePush(args, directory, verdict, deps);
  else if (['commit', 'merge', 'rebase', 'cherry-pick', 'revert', 'pull', 'am'].includes(sub)) {
    if (args.includes('--no-verify') || (sub === 'commit' && args.some((arg) => /^-[A-Za-z]*n[A-Za-z]*$/.test(arg) && !arg.startsWith('--')))) {
      verdict.refuse('--no-verify refusé : les hooks et contrôles ne se contournent pas.');
    }
    if (sub === 'commit' && !args.includes('--amend')) {
      const message = commitMessage(raw);
      if (message && !CONVENTIONAL.test(message)) {
        verdict.note(`Message de commit « ${message.slice(0, 60)} » : le dépôt exige Conventional Commits en français, \`type(portée): verbe à l'infinitif\`.`);
      }
    }
  } else if (sub === 'reset' && args.includes('--hard')) verdict.confirm('git reset --hard perd le travail local non commité. Confirmer.');
  else if (sub === 'clean' && args.some((arg) => /^-[A-Za-z]*f/.test(arg) || arg === '--force')) verdict.confirm('git clean supprime des fichiers non suivis. Confirmer.');
  else if ((sub === 'checkout' || sub === 'restore') && (args.at(-1) === '.' || args.slice(-2).join(' ') === '-- .')) verdict.confirm('Restaurer tout l\'arbre de travail perd les modifications locales. Confirmer.');
}

function judgeGh(words, verdict) {
  const positional = words.slice(1).filter((word) => !word.startsWith('-'));
  const [group, action] = positional;
  if (group === 'pr' && action === 'merge' && words.some((word) => word === '--admin' || word.startsWith('--admin='))) {
    verdict.refuse('gh pr merge --admin refusé : les contrôles exigés de la branche main ne se contournent pas.');
  }
  if (group === 'repo' && action === 'delete') verdict.refuse('Suppression d\'un dépôt refusée.');
  if (group === 'api') {
    const method = words.findIndex((word) => word === '-X' || word === '--method');
    const verb = (method >= 0 ? words[method + 1] : words.find((word) => /^(-X|--method=)/.test(word))?.replace(/^(-X|--method=)/, '') ?? 'GET').toUpperCase();
    if (verb !== 'GET') verdict.confirm(`gh api ${verb} modifie l'état de GitHub. Confirmer.`);
  }
}

function judgeOpenspec(words, verdict) {
  const start = words.indexOf('openspec');
  const sub = words.slice(start + 1).find((word) => !word.startsWith('-'));
  if (sub === 'init') {
    const scopeIndex = words.findIndex((word) => word === '--scope' || word.startsWith('--scope='));
    const scope = scopeIndex < 0 ? '' : words[scopeIndex].includes('=') ? words[scopeIndex].split('=')[1] : words[scopeIndex + 1];
    if (scope === 'global') verdict.confirm('openspec init --scope global change les skills du poste, hors dépôt. Confirmer.');
    else verdict.refuse('`openspec init` hors du scope global refusé : il crée des dossiers d\'assistants dans le dépôt. Utiliser `openspec init --tools claude --scope global` sur demande du propriétaire.');
  }
  if (sub === 'archive') verdict.confirm('openspec archive déplace le changement et fige son historique : ne l\'exécuter que sur demande explicite du propriétaire.');
}

function judgeNetwork(words, verdict) {
  for (const word of words) {
    for (const [url] of word.matchAll(/https?:\/\/[^\s"'<>]+/gi)) {
      let host;
      try { host = new URL(url).hostname.toLowerCase(); } catch { continue; }
      const loopback = host === 'localhost' || host.endsWith('.localhost') || /^127\./.test(host) || host === '[::1]' || host === '::1';
      if (PAID_HOSTS.test(host)) verdict.refuse(`Appel vers ${host} refusé : aucun appel payant ni destination hors boucle locale.`);
      else if (!loopback) verdict.confirm(`Appel HTTP vers ${host} : hors de la boucle locale. Confirmer que la destination est voulue.`);
    }
  }
}

const normalizePath = (word) => String(word).replace(/\\/g, '/').toLowerCase();
const isAdrPath = (word) => normalizePath(word).includes(ADR_DIRECTORY);

function judgeAdrMutation(program, words, verdict, environment) {
  const operands = words.slice(1);
  const targets = operands.filter(isAdrPath);
  if (!targets.length) return;
  const destination = operands.filter((word) => !word.startsWith('-')).at(-1);
  const redirected = operands.some((word, index) => /^\d*>>?(?!&)/.test(word) && (isAdrPath(word) || isAdrPath(operands[index + 1] ?? '')));
  let mutates = redirected;
  if (['cp', 'copy', 'copy-item', 'ci', 'install'].includes(program)) mutates ||= isAdrPath(destination ?? '');
  else if (program === 'sed') mutates ||= operands.some((word) => /^-[A-Za-z]*i/.test(word) || word.startsWith('--in-place'));
  else if (program === 'git') mutates ||= ['rm', 'mv'].includes(operands.find((word) => !word.startsWith('-')));
  else mutates ||= MUTATORS.has(program);
  const allowed = authorizedAdrs(environment);
  const decided = targets.every((target) => allowed.some((id) => normalizePath(target).includes(id.toLowerCase())));
  if (mutates && !decided) {
    verdict.refuse('Un ADR ne se supprime, ne se déplace ni ne se réécrit depuis le shell : modifier un ADR Proposé avec l\'outil d\'édition ; un ADR Accepté se remplace par un nouvel ADR, sur décision écrite du propriétaire.');
  }
}

function judgeSimple(words, cwd, verdict, deps, raw, depth) {
  const unwrapped = unwrap(words);
  if (!unwrapped.length) return;
  const program = programName(unwrapped[0]);
  if (SHELLS.has(program) && depth < 3) {
    const flag = unwrapped.findIndex((word) => SHELL_FLAGS.has(word.toLowerCase()));
    if (flag >= 0 && unwrapped[flag + 1]) {
      judgeText(unwrapped[flag + 1], cwd, verdict, deps, program.startsWith('p'), unwrapped[flag + 1], depth + 1);
      return;
    }
  }
  if (program === 'git') judgeGit(unwrapped.map((word, i) => (i === 0 ? 'git' : word)), cwd, verdict, deps, raw);
  else if (program === 'gh') judgeGh(unwrapped, verdict);
  else if (program === 'archgate' && unwrapped[1] === 'init') verdict.confirm('archgate init crée des dossiers de gouvernance dans le dépôt. Confirmer.');
  if (unwrapped.includes('openspec') && (program === 'openspec' || ['npm', 'npx', 'pnpm', 'yarn', 'node'].includes(program))) judgeOpenspec(unwrapped, verdict);
  if (HTTP_PROGRAMS.has(program)) judgeNetwork(unwrapped, verdict);
  judgeAdrMutation(program, unwrapped, verdict, deps.environment);
}

function judgeText(text, cwd, verdict, deps, powershell, raw, depth) {
  for (const words of splitCommands(text, powershell)) judgeSimple(words, cwd, verdict, deps, raw, depth);
}

/**
 * Judges the command of a PreToolUse event.
 * @returns {{decision: 'deny'|'ask'|null, reason: string, context: string[]}|null} null when the command passes silently.
 */
export function evaluateCommand(event, deps = {}) {
  const command = event?.tool_input?.command ?? '';
  const settled = { branch: currentBranch, environment: process.env, ...deps };
  const verdict = new Verdict();
  judgeText(command, event?.cwd || process.cwd(), verdict, settled, event?.tool_name === 'PowerShell', command, 0);
  return verdict.result();
}

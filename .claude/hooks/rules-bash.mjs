// Rules of the Bash / PowerShell guard: Git, GitHub, OpenSpec and network governance of HEIMDALL.
//
// Refuses: forced push, push that updates `main`, `--no-verify`, `openspec init` outside the global scope,
// `gh pr merge --admin`, deletion or rewrite of an ADR from the shell, reading or writing a secret file, calls
// to a paid model API.
// Asks: `git reset --hard`, `git clean -f`, discarding the whole tree, `git push --force-with-lease`,
// `openspec init --scope global`, `archgate init`, mutating `gh api`, `gh pr checkout`, `--output` of `git diff`,
// `git log` and `git show`, writing to the hooks, the settings or a FURY campaign manifest, inline code (`node -e`, `python -c`), `nc`, any
// call to a non-loopback host.
// Warns (context for the model): a commit message that is not a Conventional Commit.
//
// The text of `eval` is judged as a command. The guard judges what is listed here and passes the rest: command
// substitutions, variables, aliases, functions and `xargs` are not followed. Permissions in settings.json stay the
// first line of defence.
import { execFileSync } from 'node:child_process';
import path from 'node:path';
import { ADR_DIRECTORY, PROTECTED_BRANCHES, approvedPlan, authorizedAdrs, isAssistantConfiguration, isCampaignPath, isSecretFile, plansChange, repoRelative } from './_common.mjs';

/** Words that run the command after them, with their options that take a value. */
const WRAPPERS = new Map([
  ...['rtk', 'proxy', 'command', 'nohup', 'call', 'winpty', 'setsid', '&', '{', '!', 'if', 'then', 'elif', 'else', 'while', 'until', 'do'].map((name) => [name, []]),
  ['env', ['-u', '--unset', '-C', '--chdir']],
  ['exec', ['-a']],
  ['nice', ['-n', '--adjustment']],
  ['stdbuf', ['-i', '-o', '-e']],
  ['sudo', ['-u', '--user', '-g', '--group', '-h', '--host', '-p', '--prompt', '-C', '-D', '--chdir', '-U', '-r', '-t', '-T']],
  ['time', ['-f', '--format', '-o', '--output']],
  ['timeout', ['-s', '--signal', '-k', '--kill-after']],
]);
const SHELLS = new Set(['bash', 'sh', 'zsh', 'pwsh', 'powershell', 'cmd']);
const SHELL_FLAGS = new Set(['-c', '-command', '/c', '//c']);
const EVALUATORS = new Set(['eval', 'invoke-expression', 'iex']);
const POWERSHELL_WEB = new Set(['invoke-webrequest', 'iwr', 'invoke-restmethod', 'irm']);
const HTTP_PROGRAMS = new Set(['curl', 'wget', 'http', 'https', ...POWERSHELL_WEB]);
const COPIERS = new Set(['cp', 'copy', 'copy-item', 'ci', 'install']);
const MOVERS = new Set(['mv', 'move', 'move-item', 'mi']);
const DELETERS = new Set(['rm', 'rmdir', 'del', 'erase', 'remove-item', 'ri', 'rd', 'unlink', 'shred']);
const DIRECTORY_CHANGERS = new Set(['cd', 'chdir', 'pushd', 'set-location', 'sl', 'push-location']);
const CONTENT_SETTERS = new Set(['set-content', 'sc', 'add-content', 'ac']);
const MUTATORS = new Set(['rm', 'rmdir', 'del', 'erase', 'remove-item', 'ri', 'rd', 'mv', 'move', 'move-item', 'mi',
  'sed', 'tee', 'tee-object', 'out-file', 'clear-content', 'rename-item', 'rni', 'truncate', 'dd', ...COPIERS, ...CONTENT_SETTERS]);
/** Programs that write, move or delete the files they are given. */
const WRITERS = new Set([...MUTATORS, 'new-item', 'ni', 'touch', 'ren', 'unlink', 'shred', 'ln', 'set-item', 'export-csv', 'export-clixml']);
/** Programs that print the files they are given; `read` is the reader of the `rtk` wrapper. */
const READERS = new Set(['cat', 'type', 'head', 'tail', 'less', 'more', 'get-content', 'gc', 'read', 'nl', 'tac', 'bat', 'strings', 'xxd', 'od', 'base64']);
const POWERSHELL_SWITCHES = ['recurse', 'force', 'whatif', 'confirm', 'passthru', 'nonewline', 'append', 'noclobber', 'verbose', 'debug',
  'asbytestream', 'usebasicparsing', 'skipcertificatecheck', 'allowunencryptedauthentication', 'usedefaultcredentials',
  'disablekeepalive', 'resume', 'skiphttperrorcheck', 'skipheadervalidation', 'noproxy', 'container'];
/** PowerShell parameters whose value is not a path that the command writes or reads. */
const POWERSHELL_TEXT_PARAMETERS = ['value', 'exclude', 'include', 'filter', 'itemtype', 'encoding', 'erroraction', 'inputobject'];
// Options of curl and wget that take a value: without them, the value would be read as a host.
const CURL_OPTIONS = {
  short: 'AbcCdDeEFhHKmoPQrtTuUwxXyYz',
  long: new Set(['--output', '--header', '--data', '--data-raw', '--data-binary', '--data-urlencode', '--data-ascii', '--json', '--form',
    '--form-string', '--request', '--user', '--user-agent', '--cookie', '--cookie-jar', '--max-time', '--connect-timeout', '--retry',
    '--retry-delay', '--retry-max-time', '--write-out', '--upload-file', '--referer', '--cacert', '--capath', '--cert', '--cert-type', '--key',
    '--key-type', '--pass', '--config', '--resolve', '--connect-to', '--range', '--dump-header', '--output-dir', '--limit-rate', '--interface',
    '--max-filesize', '--max-redirs', '--unix-socket', '--noproxy', '--proxy', '--preproxy', '--proxy-user', '--socks5', '--socks5-hostname',
    '--socks4', '--socks4a', '--oauth2-bearer', '--ciphers', '--stderr', '--trace', '--trace-ascii', '--variable', '--url', '--url-query',
    '--time-cond', '--aws-sigv4', '--proto', '--proto-default', '--tls-max', '--keepalive-time', '--speed-limit', '--speed-time',
    '--continue-at', '--netrc-file', '--hsts', '--alt-svc', '--etag-save', '--etag-compare', '--doh-url', '--crlfile', '--pinnedpubkey',
    '--request-target', '--rate', '--expect100-timeout', '--happy-eyeballs-timeout-ms', '--local-port', '--create-file-mode', '--curves',
    '--tls13-ciphers', '--proxy-header', '--proxy-cacert', '--proxy-cert', '--proxy-key', '--proto-redir', '--dns-servers', '--engine', '--libcurl']),
  outputs: new Set(['-o', '--output', '--output-dir', '--hsts', '--alt-svc', '--etag-save', '--libcurl', '-D', '--dump-header', '-c', '--cookie-jar', '--stderr', '--trace', '--trace-ascii']),
  inputs: new Set(['-T', '--upload-file', '-K', '--config', '--key', '-E', '--cert', '--netrc-file']),
  hosts: new Set(['--url', '-x', '--proxy', '--preproxy', '--socks5', '--socks5-hostname', '--socks4', '--socks4a']),
};
const WGET_OPTIONS = {
  short: 'aABDeGiIloOPQRtTUwX',
  long: new Set(['--output-document', '--output-file', '--append-output', '--directory-prefix', '--header', '--post-data', '--post-file',
    '--body-data', '--body-file', '--method', '--timeout', '--tries', '--wait', '--user-agent', '--user', '--password', '--referer',
    '--level', '--accept', '--reject', '--domains', '--input-file', '--execute', '--load-cookies', '--save-cookies', '--ca-certificate',
    '--certificate', '--private-key', '--limit-rate', '--quota', '--base']),
  outputs: new Set(['-P', '--directory-prefix', '-O', '--output-document', '-o', '--output-file', '-a', '--append-output', '--save-cookies']),
  inputs: new Set(['--post-file', '--body-file', '-i', '--input-file', '--load-cookies', '--private-key', '--certificate']),
  hosts: new Set(),
};
const NODE_VALUE_OPTIONS = new Set(['-r', '--require', '--import', '--loader', '--experimental-loader', '-C', '--conditions',
  '--input-type', '--env-file', '--env-file-if-exists', '--title', '--max-old-space-size', '--max-semi-space-size', '--stack-trace-limit',
  '--test-name-pattern', '--test-skip-pattern', '--test-reporter', '--test-reporter-destination', '--test-concurrency', '--test-timeout',
  '--test-shard', '--watch-path', '--icu-data-dir', '--openssl-config', '--redirect-warnings', '--trace-event-categories',
  '--unhandled-rejections', '--dns-result-order', '--disable-warning', '--inspect-port', '--diagnostic-dir', '--secure-heap']);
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

/** The simple commands of a shell text: unquoted words, and the files that redirections write and read. */
function parseCommands(command, powershell = false) {
  const text = maskHeredocs(command ?? '');
  const escape = powershell ? '`' : '\\';
  const commands = [];
  let current = { words: [], writes: [], reads: [] };
  let word = null;
  let quote = null;
  let redirection = null;
  const pushWord = () => {
    if (word === null) return;
    if (redirection === null) current.words.push(word);
    else if (redirection === '<') current.reads.push(word);
    else if (redirection.includes('>') && !(redirection === '>&' && /^(\d+|-)$/.test(word)) && word !== '$null') current.writes.push(word);
    redirection = null;
    word = null;
  };
  const endCommand = () => {
    pushWord();
    redirection = null;
    if (current.words.length || current.writes.length || current.reads.length) commands.push(current);
    current = { words: [], writes: [], reads: [] };
  };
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
    const ansiQuoted = !powershell && /^\$'((?:[^'\\]|\\[\s\S])*)'/.exec(char === '$' && next === "'" ? text.slice(index) : '');
    if (ansiQuoted) {
      word = (word ?? '') + ansiQuoted[1].replace(/\\([\s\S])/g, '$1');
      index += ansiQuoted[0].length - 1;
      continue;
    }
    if (char === "'" || char === '"') { quote = char; word ??= ''; continue; }
    const continuation = char === escape ? /^\r?\n/.exec(text.slice(index + 1, index + 3)) : null;
    if (continuation) {
      if (powershell) pushWord();
      index += continuation[0].length;
      continue;
    }
    if (char === escape && next !== undefined && (powershell || /[\s"'\\$<>();]/.test(next))) {
      word = (word ?? '') + next;
      index++;
      continue;
    }
    if (char === '#' && word === null) { while (index < text.length && text[index] !== '\n') index++; index--; continue; }
    if (char === '\n') { endCommand(); continue; }
    if (/[ \t\r]/.test(char)) { pushWord(); continue; }
    if (char === ';' || char === '|') { endCommand(); continue; }
    if (char === '&' && next === '>' && !powershell) { pushWord(); continue; }
    if (char === '&' && !powershell) { endCommand(); continue; }
    if (char === '&' && powershell && next === '&') { endCommand(); index++; continue; }
    const operator = /^(?:<<<|<<-?|<>|<&|<|>>|>\||>&|>)(?!\()/.exec(text.slice(index, index + 4))?.[0];
    if (operator) {
      if (/^(\d+|\*)$/.test(word ?? '')) word = null; // file descriptor of the redirection
      else pushWord();
      redirection = operator;
      index += operator.length - 1;
      continue;
    }
    // Parentheses that group commands are not part of a word; those of a substitution stay in it.
    if (char === '(' && word === null && !current.words.length) continue;
    if (char === ')' && !word?.includes('(') && (next === undefined || /[\s;|&)]/.test(next))) continue;
    word = (word ?? '') + char;
  }
  endCommand();
  return commands;
}

/** The simple commands of a shell text, each as its list of unquoted words without redirections. */
export function splitCommands(command, powershell = false) {
  return parseCommands(command, powershell).map(({ words }) => words).filter((words) => words.length);
}

const programName = (word) => path.basename(String(word).replace(/\\/g, '/')).toLowerCase().replace(/^\(/, '').replace(/\.(exe|cmd|bat|ps1)$/, '');

/** The words without leading assignments, keywords and wrappers (`rtk proxy git ...` reads `git ...`). */
function unwrap(words) {
  let rest = words;
  while (rest.length) {
    const variable = /^\$[\w:]+(\+?=)?/.exec(rest[0]);
    if (variable?.[1]) rest = [rest[0].slice(variable[0].length), ...rest.slice(1)].filter(Boolean);
    else if (variable && /^\+?=$/.test(rest[1] ?? '')) rest = rest.slice(2);
    else if (/^[A-Za-z_]\w*=/.test(rest[0])) rest = rest.slice(1);
    else if (WRAPPERS.has(programName(rest[0]))) rest = afterWrapper(rest);
    else break;
  }
  return rest;
}

/** The words that follow a wrapper, its options and, for `timeout`, its duration. */
function afterWrapper(words) {
  const name = programName(words[0]);
  let index = 1;
  while (index < words.length && words[index].startsWith('-')) index += WRAPPERS.get(name).includes(words[index]) ? 2 : 1;
  return words.slice(name === 'timeout' ? index + 1 : index);
}

function currentBranch(directory) {
  try {
    return execFileSync('git', ['-C', directory, 'branch', '--show-current'], { encoding: 'utf8', timeout: 3000, stdio: ['ignore', 'pipe', 'ignore'] }).trim();
  } catch {
    // no git, no repository or too slow: the branch is unknown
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
    if (PROTECTED_BRANCHES.includes(destination) || globMatches(destination, PROTECTED_BRANCHES)) {
      verdict.refuse(`Push direct vers ${destination} refusé : passer par une branche thématique et une PR.`);
    }
  }
}

/** File named by `--output` of `git diff`, `git log` or `git show`; undefined without that option. */
function gitOutput({ sub, args }) {
  if (!['diff', 'log', 'show'].includes(sub)) return undefined;
  const index = args.findIndex((arg) => arg === '--output' || arg.startsWith('--output='));
  if (index < 0) return undefined;
  return args[index] === '--output' ? args[index + 1] ?? '' : args[index].slice('--output='.length);
}

function judgeGit(words, cwd, verdict, deps, raw) {
  const { sub, args, directory } = parseGit(words, cwd);
  if (gitOutput({ sub, args }) !== undefined) verdict.confirm(`git ${sub} --output écrit un fichier. Confirmer la destination.`);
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
  const [group, action] = positionalArguments(words.slice(1), new Set(['-R', '--repo']));
  if ((group === 'pr' && action === 'checkout') || group === 'co') {
    verdict.confirm('gh pr checkout place le code d\'une PR dans l\'arbre de travail, où les contrôles autorisés l\'exécutent. Lire d\'abord `gh pr diff`, puis confirmer.');
  }
  if (group === 'pr' && action === 'merge' && words.some((word) => word === '--admin' || word.startsWith('--admin='))) {
    verdict.refuse('gh pr merge --admin refusé : les contrôles exigés de la branche main ne se contournent pas.');
  }
  if (group === 'repo' && action === 'delete') verdict.refuse('Suppression d\'un dépôt refusée.');
  if (group === 'api') {
    const method = words.findIndex((word) => word === '-X' || word === '--method');
    const implicit = words.some((word) => /^(-[fF]|--(raw-field|field|input)(=|$))/.test(word)) ? 'POST' : 'GET';
    const verb = (method >= 0 ? words[method + 1] ?? '' : words.find((word) => /^(-X|--method=)/.test(word))?.replace(/^(-X|--method=)/, '') ?? implicit).toUpperCase();
    if (verb !== 'GET') verdict.confirm(`gh api ${verb} modifie l'état de GitHub. Confirmer.`);
  }
}

/** Change that `openspec archive` names, when the approved campaign of the current worktree delivers it. */
function archivesPlannedChange(words, start, directories) {
  const names = words.slice(start + 1).filter((word) => !word.startsWith('-'));
  if (names.length !== 2) return false;
  return plansChange(approvedPlan(directories.at(-1)), names[1]);
}

function judgeOpenspec(words, verdict, directories) {
  const start = words.indexOf('openspec');
  const sub = words.slice(start + 1).find((word) => !word.startsWith('-'));
  if (sub === 'init') {
    const scopeIndex = words.findIndex((word) => word === '--scope' || word.startsWith('--scope='));
    const scope = scopeIndex < 0 ? '' : words[scopeIndex].includes('=') ? words[scopeIndex].split('=')[1] : words[scopeIndex + 1];
    if (scope === 'global') verdict.confirm('openspec init --scope global change les skills du poste, hors dépôt. Confirmer.');
    else verdict.refuse('`openspec init` hors du scope global refusé : il crée des dossiers d\'assistants dans le dépôt. Utiliser `openspec init --tools claude --scope global` sur demande du propriétaire.');
  }
  if (sub === 'archive' && !archivesPlannedChange(words, start, directories)) verdict.confirm('openspec archive déplace le changement et fige son historique : ne l\'exécuter que sur demande explicite du propriétaire.');
}

/** Named values (lower-case names) and positional arguments of a PowerShell command. */
function parsePowershell(args) {
  const named = new Map();
  const positional = [];
  for (let index = 0; index < args.length; index++) {
    const option = /^-([A-Za-z]+)(?::(.*))?$/s.exec(args[index]);
    if (!option) { positional.push(args[index]); continue; }
    const name = option[1].toLowerCase();
    if (option[2]) named.set(name, option[2]);
    else if (!POWERSHELL_SWITCHES.some((known) => known.startsWith(name))) named.set(name, args[++index]);
  }
  // PowerShell accepts any prefix of a parameter name.
  const value = (...names) => [...named].find(([name]) => names.some((full) => full.startsWith(name)))?.[1];
  return { value, positional };
}

/** Addresses, written files and read files of an HTTP program. */
function httpArguments(program, args) {
  const urls = [];
  const writes = [];
  const reads = [];
  if (POWERSHELL_WEB.has(program)) {
    // A hashtable is one value, whatever its spaces.
    const { value, positional } = parsePowershell(mergeHashtables(args));
    urls.push(value('uri') ?? positional[0]);
    writes.push(value('outfile'));
    reads.push(value('infile'));
  } else if (program === 'http' || program === 'https') {
    const [first, second] = args.filter((arg) => !arg.startsWith('-'));
    urls.push(/^[a-z]+$/i.test(first ?? '') && second !== undefined && !/[=@]/.test(second) ? second : first);
  } else {
    const options = program === 'curl' ? CURL_OPTIONS : WGET_OPTIONS;
    const record = (name, value) => {
      if (value === undefined) return;
      if (options.outputs.has(name)) writes.push(value);
      else if (options.hosts.has(name)) urls.push(value);
      else if (options.inputs.has(name)) reads.push(value);
      else {
        const file = /^(?:[^=@<]*=)?[@<]([^;]+)/.exec(value)?.[1]; // `-d @file`, `-F name=@file;type=...`
        if (file) reads.push(file);
      }
    };
    let remoteName = program === 'wget'; // the file takes the last segment of the address
    for (let index = 0; index < args.length; index++) {
      const arg = args[index];
      if (arg.startsWith('--')) {
        const [name] = arg.split('=', 1);
        if (name.startsWith('--remote-name')) remoteName = true;
        if (options.long.has(name)) record(name, arg.includes('=') ? arg.slice(name.length + 1) : args[++index]);
      } else if (arg.startsWith('-') && arg.length > 1) {
        const letter = [...arg].findIndex((char, position) => position > 0 && options.short.includes(char));
        if (program === 'curl' && arg.slice(0, letter > 0 ? letter : undefined).includes('O')) remoteName = true;
        if (letter > 0) record(`-${arg[letter]}`, arg.slice(letter + 1) || args[++index]);
      } else urls.push(arg);
    }
    if (remoteName) writes.push(...urls.map((url) => path.posix.basename(url.replace(/[?#].*$/s, ''))));
  }
  reads.push(...urls.filter((url) => /^file:/i.test(url ?? '')));
  return { urls: urls.filter(Boolean), writes: writes.filter(Boolean), reads: reads.filter(Boolean) };
}

/** The words with each `@{ ... }` hashtable reduced to one word. */
function mergeHashtables(args) {
  const words = [];
  let inside = false;
  for (const arg of args) {
    if (!inside) words.push(arg.startsWith('@{') ? '@{}' : arg);
    if (arg.startsWith('@{')) inside = true;
    if (inside && arg.endsWith('}')) inside = false;
  }
  return words;
}

/** Host of an address with or without a scheme; null for a variable, a local path or an unreadable address. */
function hostOf(address) {
  const schemed = /^[a-z][a-z0-9+.-]*:\/\//i.test(address);
  if (!schemed && /^[/:]|[$(){}]/.test(address)) return null;
  try {
    return new URL(schemed ? address : `http://${address}`).hostname.toLowerCase().replace(/\.$/, '') || null;
  } catch {
    // not an address: there is no host to judge
    return null;
  }
}

function judgeNetwork(words, urls, verdict) {
  const embedded = words.flatMap((word) => [...word.matchAll(/https?:\/\/[^\s"'<>]+/gi)].map(([url]) => url));
  for (const host of [...embedded, ...urls].map(hostOf)) {
    if (host === null) continue;
    const loopback = host === 'localhost' || host.endsWith('.localhost') || /^127(\.\d{1,3}){3}$/.test(host) || host === '[::1]';
    if (PAID_HOSTS.test(host)) verdict.refuse(`Appel vers ${host} refusé : aucun appel payant ni destination hors boucle locale.`);
    else if (!loopback) verdict.confirm(`Appel vers ${host} : hors de la boucle locale. Confirmer que la destination est voulue.`);
  }
}

/** True when an interpreter is given its program on the command line (`node -e`, `python -c`). */
function runsInlineCode(program, args) {
  const node = program === 'node' || program === 'nodejs';
  if (!node && !/^(python[\d.]*|py)$/.test(program)) return false;
  for (let index = 0; index < args.length; index++) {
    const arg = args[index];
    if (!arg.startsWith('-') || arg === '--' || arg === '-m') return false; // the rest belongs to the script
    if (node ? /^(-e|-p|-pe|--eval|--print)(=|$)/.test(arg) : /^-[bBdEiIOPqsSuvx]*c/.test(arg)) return true;
    if (node ? NODE_VALUE_OPTIONS.has(arg) : /^-[WX]$/.test(arg)) index++;
  }
  return false;
}

const normalizePath = (word) => String(word).replace(/\\/g, '/').toLowerCase();
const isAdrPath = (word) => normalizePath(word).includes(ADR_DIRECTORY);

function globMatches(glob, names) {
  if (!/[*?[]/.test(glob)) return false;
  try {
    const pattern = globToRegExp(glob.replace(/\*+/g, '*').toLowerCase());
    return names.some((name) => pattern.test(name));
  } catch {
    return false; // unreadable character class
  }
}

const absolutePath = (word, cwd) => path.resolve(cwd, String(word).replace(/\\/g, '/')).replace(/\\/g, '/');

function targetsSecret(word, cwd) {
  const file = absolutePath(word, cwd);
  const name = path.posix.basename(file);
  return isSecretFile(file) || (name.startsWith('.') && globMatches(name, ['.env']));
}

/** True for the protected configuration, for the `.claude` directory that holds it and for a pattern that covers it. */
function targetsConfiguration(word, cwd) {
  const file = absolutePath(word, cwd);
  if (isAssistantConfiguration(file)) return true;
  const segments = file.toLowerCase().split('/');
  const child = segments[segments.lastIndexOf('.claude') + 1];
  return segments.includes('.claude') && (child === undefined || globMatches(child, ['hooks', 'settings.json', 'settings.local.json']));
}

/** Arguments without the PowerShell parameters whose value is a text (`-Value`, `-Exclude a, b`). */
function withoutTextParameters(args) {
  const kept = [];
  for (let index = 0; index < args.length; index++) {
    const option = /^-([A-Za-z]+)(:.*)?$/s.exec(args[index]);
    const name = option?.[1].toLowerCase();
    if (!name || !POWERSHELL_TEXT_PARAMETERS.some((known) => known.startsWith(name))) { kept.push(args[index]); continue; }
    if (!option[2]) index++;
    while (args[index]?.endsWith(',')) index++;
  }
  return kept;
}

/** Path operands of a command: options removed, values of `-Path:value`, `--target-directory=value` and `of=value` kept. */
function pathOperands(args, powershell) {
  return (powershell ? withoutTextParameters(args) : args)
    .map((arg) => arg.replace(powershell ? /^-[A-Za-z]+:/ : /^(--target-directory=|[io]f=)/, ''))
    .filter((arg) => arg && !arg.startsWith('-'))
    .flatMap((arg) => (powershell ? arg.split(',').filter(Boolean) : [arg]));
}

/** Files of a `sed` command: its script is not a path. */
function sedFiles(args) {
  const files = [];
  let script = false;
  for (let index = 0; index < args.length; index++) {
    if (/^(-[A-Za-z]*[ef]|--expression|--file)$/.test(args[index])) { script = true; index++; }
    else if (/^(-e|-f|--expression=|--file=)/.test(args[index])) script = true;
    else if (args[index] && !args[index].startsWith('-')) files.push(args[index]);
  }
  return script ? files : files.slice(1);
}

function copyDestination(args, powershell) {
  if (powershell) {
    const { value, positional } = parsePowershell(args);
    return value('destination') ?? positional[value('path', 'literalpath') === undefined ? 1 : 0];
  }
  const option = args.findIndex((arg) => /^-[A-Za-z]*t$/.test(arg) || arg.startsWith('--target-directory'));
  if (option >= 0) return args[option].includes('=') ? args[option].split('=')[1] : args[option + 1];
  return args.filter((arg) => !arg.startsWith('-')).at(-1);
}

const createsDirectory = (program, words) => ['new-item', 'ni'].includes(program)
  && /^directory$/i.test(parsePowershell(words.slice(1)).value('itemtype', 'type') ?? '');

const editsInPlace =(args) => args.some((arg) => /^-[A-Za-z]*i/.test(arg) || arg.startsWith('--in-place'));

/** Files that a git command writes, moves or deletes in the working tree. */
function gitWrites(words, cwd) {
  const { sub, args, directory } = parseGit(words, cwd);
  // `git -C <directory>` resolves its paths from that directory.
  const fromCwd = (file) => (directory === cwd ? file : path.relative(cwd, path.resolve(directory, file.replace(/\\/g, '/'))) || '.');
  const output = gitOutput({ sub, args });
  if (output) return [fromCwd(output)];
  const indexOnly = (sub === 'rm' && args.includes('--cached'))
    || (sub === 'restore' && args.some((arg) => arg === '--staged' || arg === '-S') && !args.some((arg) => arg === '--worktree' || arg === '-W'));
  return ['rm', 'mv', 'checkout', 'restore'].includes(sub) && !indexOnly ? pathOperands(args, false).map(fromCwd) : [];
}

/** Files that a simple command writes and reads, as far as its arguments name them. */
function fileAccess(program, words, redirections, http, cwd, powershell) {
  const args = words.slice(1);
  const operands = pathOperands(args, powershell);
  const writes = [...redirections.writes, ...http.writes];
  const reads = [...redirections.reads, ...http.reads];
  if (COPIERS.has(program)) {
    writes.push(copyDestination(args, powershell));
    reads.push(...operands);
  } else if (CONTENT_SETTERS.has(program)) {
    const { value, positional } = parsePowershell(args);
    writes.push(...pathOperands([value('path', 'literalpath') ?? positional[0] ?? ''], true));
  } else if (program === 'sed') (editsInPlace(args) ? writes : reads).push(...sedFiles(args));
  else if (program === 'git') writes.push(...gitWrites(words, cwd));
  else if (WRITERS.has(program)) writes.push(...operands);
  else if (READERS.has(program)) reads.push(...operands);
  return { writes: writes.filter(Boolean), reads };
}

function judgeProtectedPaths({ writes, reads }, cwd, verdict) {
  const secret = 'est un fichier de secret ou de configuration locale ; un assistant ne le lit ni ne l\'écrit, quel que soit l\'outil.';
  for (const target of writes) {
    if (targetsSecret(target, cwd)) verdict.refuse(`Écriture refusée : ${target} ${secret}`);
    if (targetsConfiguration(target, cwd)) {
      verdict.confirm(`${target} porte les garde-fous des assistants : confirmer la modification, puis relancer \`node --test ".claude/hooks/tests/*.test.mjs"\`.`);
    }
  }
  for (const target of reads) if (targetsSecret(target, cwd)) verdict.refuse(`Lecture refusée : ${target} ${secret}`);
}

/** Path that Node reads: on Windows, Git Bash writes the drive `N:/` as `/n/`. */
const nativePath = (word) => (process.platform === 'win32' ? String(word).replace(/^\/([A-Za-z])(\/|$)/, '$1:/') : String(word));

/** Directories where the rest of the text may run: the end of a subshell is not followed, so earlier ones stay possible. */
function followDirectoryChange(program, args, powershell, directories) {
  if (!DIRECTORY_CHANGERS.has(program)) return;
  const target = pathOperands(args, powershell)[0];
  if (!target || directories.length > 32) return;
  directories.push(...directories.map((directory) => path.resolve(directory, nativePath(target))));
}

/** Asks before a shell command writes a campaign manifest, except a copy of a manifest that is already confirmed. */
function judgeCampaign(program, words, command, access, directories, powershell, verdict) {
  const git = program === 'git' ? parseGit(words, directories[0]) : null;
  const from = git ? [git.directory, ...directories] : directories;
  const anywhere = (word, accepts) => from.some((directory) => accepts(absolutePath(nativePath(word), directory)));
  // A manifest of this repository or of one of its worktrees was confirmed when it was written.
  const confirmed = (word) => anywhere(word, (file) => isCampaignPath(file) && repoRelative(file) !== null);
  const targets = [...command.writes];
  if (COPIERS.has(program) || MOVERS.has(program) || git?.sub === 'mv') {
    const args = git ? git.args : words.slice(1);
    const destination = copyDestination(args, powershell && !git);
    const sources = pathOperands(args, powershell && !git).filter((operand) => operand !== destination);
    if (!sources.length || !sources.every(confirmed)) targets.push(destination);
  } else if (!git && !DELETERS.has(program) && !createsDirectory(program, words)) targets.push(...access.writes);
  const target = targets.find((file) => file && anywhere(file, isCampaignPath));
  if (target) {
    verdict.confirm(`${target} peut porter l'accord du propriétaire sur une campagne FURY, qui vaut validation du push et de la fusion. Confirmer que cet accord a été donné.`);
  }
}

function judgeAdrMutation(program, words, redirected, verdict, environment) {
  const operands = words.slice(1);
  const targets = [...operands, ...redirected].filter(isAdrPath);
  if (!targets.length) return;
  const destination = operands.filter((word) => !word.startsWith('-')).at(-1);
  let mutates = redirected.some(isAdrPath);
  if (COPIERS.has(program)) mutates ||= isAdrPath(destination ?? '');
  else if (program === 'sed') mutates ||= editsInPlace(operands);
  else if (program === 'git') mutates ||= ['rm', 'mv'].includes(parseGit(words, '').sub);
  else mutates ||= MUTATORS.has(program);
  const allowed = authorizedAdrs(environment);
  const decided = targets.every((target) => allowed.some((id) => normalizePath(target).includes(id.toLowerCase())));
  if (mutates && !decided) {
    verdict.refuse('Un ADR ne se supprime, ne se déplace ni ne se réécrit depuis le shell : modifier un ADR Proposé avec l\'outil d\'édition ; un ADR Accepté se remplace par un nouvel ADR, sur décision écrite du propriétaire.');
  }
}

function judgeSimple(command, cwd, verdict, deps, powershell, raw, depth) {
  const unwrapped = unwrap(command.words);
  const program = programName(unwrapped[0] ?? '');
  const http = HTTP_PROGRAMS.has(program) ? httpArguments(program, unwrapped.slice(1)) : { urls: [], writes: [], reads: [] };
  const access = fileAccess(program, unwrapped, command, http, cwd, powershell);
  judgeProtectedPaths(access, cwd, verdict);
  judgeCampaign(program, unwrapped, command, access, deps.directories, powershell, verdict);
  followDirectoryChange(program, unwrapped.slice(1), powershell, deps.directories);
  judgeAdrMutation(program, unwrapped, command.writes, verdict, deps.environment);
  if (!unwrapped.length) return;
  if (SHELLS.has(program) && depth < 3) {
    const posix = !/^(p|cmd)/.test(program);
    const flag = unwrapped.findIndex((word) => SHELL_FLAGS.has(word.toLowerCase()) || (posix && /^-[a-z]+c$/.test(word)));
    if (flag >= 0 && unwrapped[flag + 1]) {
      // PowerShell and cmd run all the remaining words, a POSIX shell only the first one.
      const text = posix ? unwrapped[flag + 1] : unwrapped.slice(flag + 1).join(' ');
      judgeText(text, cwd, verdict, deps, program.startsWith('p'), text, depth + 1);
      return;
    }
  }
  if (program === 'find' && depth < 3) {
    const start = unwrapped.findIndex((word) => /^-(exec|ok)(dir)?$/.test(word));
    if (start >= 0) judgeSimple({ words: unwrapped.slice(start + 1), writes: [], reads: [] }, cwd, verdict, deps, powershell, raw, depth + 1);
  }
  if (EVALUATORS.has(program) && depth < 3) {
    const text = unwrapped.slice(1).filter((word) => word.toLowerCase() !== '-command').join(' ');
    judgeText(text, cwd, verdict, deps, powershell, text, depth + 1);
    return;
  }
  if (program === 'git') judgeGit(unwrapped.map((word, i) => (i === 0 ? 'git' : word)), cwd, verdict, deps, raw);
  else if (program === 'gh') judgeGh(unwrapped, verdict);
  else if (program === 'archgate' && unwrapped[1] === 'init') verdict.confirm('archgate init crée des dossiers de gouvernance dans le dépôt. Confirmer.');
  if (unwrapped.includes('openspec') && (program === 'openspec' || ['npm', 'npx', 'pnpm', 'yarn', 'node'].includes(program))) judgeOpenspec(unwrapped, verdict, deps.directories);
  if (HTTP_PROGRAMS.has(program)) judgeNetwork(unwrapped, http.urls, verdict);
  if (['nc', 'ncat', 'netcat'].includes(program)) verdict.confirm(`${program} ouvre une connexion réseau brute. Confirmer la destination.`);
  if (runsInlineCode(program, unwrapped.slice(1))) verdict.confirm(`${program} évalue du code passé en ligne de commande, que le hook ne lit pas. Confirmer.`);
}

function judgeText(text, cwd, verdict, deps, powershell, raw, depth) {
  for (const command of parseCommands(text, powershell)) {
    try {
      judgeSimple(command, cwd, verdict, deps, powershell, raw, depth);
    } catch {
      // fail open for this command only: the verdict on the others stands
    }
  }
}

/**
 * Judges the command of a PreToolUse event.
 * @returns {{decision: 'deny'|'ask'|null, reason: string, context: string[]}|null} null when the command passes silently.
 */
export function evaluateCommand(event, deps = {}) {
  const command = event?.tool_input?.command ?? '';
  const cwd = event?.cwd || process.cwd();
  const settled = { branch: currentBranch, environment: process.env, ...deps, directories: [cwd] };
  const verdict = new Verdict();
  judgeText(command, cwd, verdict, settled, event?.tool_name === 'PowerShell', command, 0);
  return verdict.result();
}

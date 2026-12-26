// Shared helpers of the Claude Code hooks of HEIMDALL (Node.js, standard library only).
//
// Conduct rule: a hook never blocks work by accident. Any internal error (unreadable input, missing git,
// timeout) lets the action through; only the explicit refusals written in the rules are emitted.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

export const PROTECTED_BRANCHES = ['main'];
export const ADR_DIRECTORY = 'docs/architecture/adr';
/** ADR statuses that freeze the decision text: only a new ADR changes it. */
export const FROZEN_STATUSES = ['Accepté', 'Rejeté', 'Remplacé', 'Déprécié'];

// Protected paths, read by the edit guard and by the shell guard. Both take a POSIX path, relative or absolute.
const SECRET_FILE = /(^|\/)(\.env(\..*)?|[^/]*\.(pem|key|p12|pfx|jks))$/i;
const SECRET_EXAMPLE = /\.env\.example$/i;
const ASSISTANT_CONFIGURATION = /(^|\/)\.claude\/(settings\.json|settings\.local\.json|hooks)(\/|$)/i;
const CAMPAIGNS = /(^|\/)docs\/project\/sprints\/campaigns(\/|$)/i;

/** Secret or local configuration file; the committed `.env.example` is not one. */
export const isSecretFile = (file) => SECRET_FILE.test(file) && !SECRET_EXAMPLE.test(file);
/** Hooks and settings that carry the guard rails of the assistants. */
export const isAssistantConfiguration = (file) => ASSISTANT_CONFIGURATION.test(file);
/** Directory of the FURY campaign manifests, or a file in it: `"approved": true` there stands for the owner's approval. */
export const isCampaignPath = (file) => CAMPAIGNS.test(file);

/** True when a manifest carries the owner's approval; a text that is not JSON is searched for it. */
export function grantsApproval(text) {
  try {
    return JSON.parse(text)?.approved === true;
  } catch {
    return /"approved"\s*:\s*true\b/.test(text ?? '');
  }
}

/**
 * Plan the owner approved for the FURY campaign that runs in the worktree of `location`, or null.
 * The worktree is `.claude/worktrees/fury-<campaign>`, or `fury-<campaign>-c<rank>` for one change: the manifest of
 * another campaign gives nothing, and the approval ends with the worktree.
 */
export function approvedPlan(location, root = projectRoot()) {
  const inside = path.relative(root, location).split(path.sep).join('/');
  const folder = /^\.claude\/worktrees\/(fury-[^/]+)/.exec(inside)?.[1];
  if (!folder) return null;
  const campaign = folder.slice('fury-'.length).replace(/-c\d+$/, '');
  const catalog = path.join(root, '.claude/worktrees', folder, 'docs/project/sprints/campaigns');
  let names = [];
  try { names = fs.readdirSync(catalog); } catch { return null; /* no manifest: nothing was approved */ }
  for (const name of names.filter((file) => file.endsWith('.json'))) {
    try {
      const plan = JSON.parse(fs.readFileSync(path.join(catalog, name), 'utf8'));
      if (plan?.approved === true && plan.campaign === campaign) return plan;
    } catch {
      // unreadable manifest: it approves nothing
    }
  }
  return null;
}

/** Protected files that an approved plan names in `authorized_files`: exact paths, no pattern. */
export const authorizedFiles = (plan) => (Array.isArray(plan?.authorized_files) ? plan.authorized_files.filter((file) => typeof file === 'string') : []);

/** True when an approved plan delivers this OpenSpec change. */
export const plansChange = (plan, name) => plan?.delivery === 'merge' && (plan.sprints ?? []).some((sprint) => (sprint.changes ?? []).some((change) => change.id === name));

export function readEvent() {
  try {
    return JSON.parse(fs.readFileSync(0, 'utf8'));
  } catch {
    return {}; // absent or unreadable input: decide nothing
  }
}

export function projectRoot() {
  const fromEnvironment = process.env.CLAUDE_PROJECT_DIR;
  return path.resolve(fromEnvironment || path.join(path.dirname(fileURLToPath(import.meta.url)), '..', '..'));
}

/** Repository-relative POSIX path of `filePath`, or null when it is outside the project. */
export function repoRelative(filePath, cwd = '', root = projectRoot()) {
  if (!filePath) return null;
  const absolute = path.resolve(path.isAbsolute(filePath) ? filePath : path.join(cwd || root, filePath));
  const relative = path.relative(root, absolute);
  if (!relative || relative.startsWith('..') || path.isAbsolute(relative)) return null;
  // A file of a linked worktree under the main checkout is judged by its path inside that worktree.
  return relative.split(path.sep).join('/').replace(/^\.claude\/worktrees\/[^/]+\//, '');
}

/** Status word of an ADR (`**Statut : Accepté (date).**`), or null when the text declares none. */
export function adrStatus(content) {
  return /^\*\*Statut\s*:\s*([^\s(*.]+)/m.exec(content ?? '')?.[1] ?? null;
}

/** ADR identifiers the owner authorised to change, from `HEIMDALL_ADR_DECISION` (comma or space separated). */
export function authorizedAdrs(environment = process.env) {
  return (environment.HEIMDALL_ADR_DECISION ?? '').split(/[\s,;]+/).filter(Boolean).map((id) => id.toUpperCase());
}

/** State of H-10 read from the status page: `closed`, `open` or `unknown` (a missing datum is never `closed`). */
export function h10State(root = projectRoot()) {
  try {
    const status = fs.readFileSync(path.join(root, 'docs/project/STATUS.md'), 'utf8');
    const row = status.split(/\r?\n/).find((line) => /^\|[^|]*H-10[^|]*\|/.test(line));
    if (!row) return { state: 'unknown', text: 'ligne H-10 absente de STATUS.md' };
    const cell = row.split('|')[2]?.trim() ?? '';
    return { state: /^Terminé/.test(cell) ? 'closed' : 'open', text: cell || 'état illisible' };
  } catch {
    return { state: 'unknown', text: 'STATUS.md illisible' };
  }
}

/** PreToolUse decision (`deny` or `ask`) or context; null when the action passes silently. */
export function preToolOutput(result) {
  if (!result) return null;
  const output = { hookEventName: 'PreToolUse' };
  if (result.decision) {
    output.permissionDecision = result.decision;
    output.permissionDecisionReason = result.reason;
  }
  if (result.context?.length) output.additionalContext = result.context.join('\n');
  return { hookSpecificOutput: output };
}

export function emit(payload) {
  if (payload) process.stdout.write(JSON.stringify(payload));
}

export function additionalContext(eventName, lines) {
  return lines.length ? { hookSpecificOutput: { hookEventName: eventName, additionalContext: lines.join('\n') } } : null;
}

/** Runs `main` and lets the action through on any internal error. */
export function run(main) {
  try {
    main();
  } catch {
    // fail open: a broken hook must not stop the work
  }
  process.exitCode = 0; // no process.exit(): it may cut a pending write to a pipe
}

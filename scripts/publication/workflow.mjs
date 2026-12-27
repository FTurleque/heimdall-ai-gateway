// What the publication workflow must never become (ARCH-014): started by something else than a version tag, using an
// action that can change, or holding a write permission outside the job that publishes.
import { REQUIRED_CHECKS } from './rules.mjs';

export const PUBLISHER = 'publier';
const WRITES = new Set(['contents', 'packages']);
const same = (left, right) => JSON.stringify(left) === JSON.stringify(right);

function permissionProblems(name, permissions) {
  if (permissions === undefined) return [];
  // "read-all" and "write-all" are texts: each right must be named.
  if (permissions === null || typeof permissions !== 'object') return [`${name} : droits non détaillés`];
  return Object.entries(permissions).flatMap(([scope, level]) => {
    if (['read', 'none'].includes(level) || (level === 'write' && name === PUBLISHER && WRITES.has(scope))) return [];
    return [`${name} : droit ${scope}: ${level}`];
  });
}

function jobProblems(name, job) {
  const problems = permissionProblems(name, job.permissions);
  if (REQUIRED_CHECKS.includes(job.name ?? name)) problems.push(`${name} : nom d'un contrôle obligatoire`);
  if (job.if !== undefined || job['continue-on-error'] !== undefined) problems.push(`${name} : condition ou échec toléré`);
  for (const step of job.steps ?? []) {
    if (/\$\{\{/.test(step.run ?? '')) problems.push(`${name} : expression dans un script`);
    if (step.if !== undefined || step['continue-on-error'] !== undefined) problems.push(`${name} : étape conditionnelle ou échec toléré`);
  }
  return problems;
}

/** The publishing job starts only after every other job succeeded. */
function orderProblems(jobs) {
  const others = jobs.map(([name]) => name).filter((name) => name !== PUBLISHER);
  const needs = new Set([jobs.find(([name]) => name === PUBLISHER)?.[1].needs ?? []].flat());
  return others.length === 0 || others.some((name) => !needs.has(name)) ? [`${PUBLISHER} n'attend pas les autres jobs`] : [];
}

/** Every action used is pinned to a commit, with its version as a comment. */
function actionProblems(jobs, text) {
  const used = jobs.flatMap(([, job]) => [job.uses, ...(job.steps ?? []).map((step) => step.uses)]).filter((action) => action !== undefined);
  const pinned = new Set(text.split('\n').map((line) => /^(?:- )?uses: ([\w.-]+(?:\/[\w.-]+)+@[0-9a-f]{40}) # v\d+\.\d+\.\d+$/.exec(line.trim())?.[1]));
  return used.filter((action) => !pinned.has(action)).map((action) => `action non figée ou sans version : ${action}`);
}

/** `workflow` is the parsed file, `text` its source: a version comment exists only in the source. */
export function workflowProblems(workflow, text) {
  const problems = [];
  if (!same(workflow.on, { push: { tags: ['v*'] } })) problems.push('déclencheur différent de l\'étiquette v*');
  if (!same(workflow.permissions, { contents: 'read' })) problems.push('droits par défaut différents de contents: read');
  const jobs = Object.entries(workflow.jobs ?? {});
  problems.push(...jobs.flatMap(([name, job]) => jobProblems(name, job)), ...orderProblems(jobs), ...actionProblems(jobs, text));
  if (/\bsecrets\b/.test(text)) problems.push('secret autre que le jeton du dépôt');
  if (/\blatest\b/.test(text)) problems.push('étiquette flottante latest');
  return problems;
}

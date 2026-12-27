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

/** `workflow` is the parsed file, `text` its source: a version comment exists only in the source. */
export function workflowProblems(workflow, text) {
  const problems = [];
  if (!same(workflow.on, { push: { tags: ['v*'] } })) problems.push('déclencheur différent de l\'étiquette v*');
  if (!same(workflow.permissions, { contents: 'read' })) problems.push('droits par défaut différents de contents: read');
  const jobs = Object.entries(workflow.jobs ?? {});
  for (const [name, job] of jobs) {
    problems.push(...permissionProblems(name, job.permissions));
    if (REQUIRED_CHECKS.includes(job.name ?? name)) problems.push(`${name} : nom d'un contrôle obligatoire`);
    if (job.if !== undefined || job['continue-on-error'] !== undefined) problems.push(`${name} : condition ou échec toléré`);
    for (const step of job.steps ?? []) {
      if (/\$\{\{/.test(step.run ?? '')) problems.push(`${name} : expression dans un script`);
      if (step.if !== undefined || step['continue-on-error'] !== undefined) problems.push(`${name} : étape conditionnelle ou échec toléré`);
    }
  }
  const others = jobs.map(([name]) => name).filter((name) => name !== PUBLISHER);
  const needs = [workflow.jobs?.[PUBLISHER]?.needs ?? []].flat();
  if (others.length === 0 || others.some((name) => !needs.includes(name))) problems.push(`${PUBLISHER} n'attend pas les autres jobs`);

  const used = jobs.flatMap(([, job]) => [job.uses, ...(job.steps ?? []).map((step) => step.uses)]).filter((action) => action !== undefined);
  const pinned = [...text.matchAll(/^\s*(?:- )?uses: ([\w.-]+(?:\/[\w.-]+)+@[0-9a-f]{40}) # v\d+\.\d+\.\d+$/gm)].map((match) => match[1]);
  for (const action of used) if (!pinned.includes(action)) problems.push(`action non figée ou sans version : ${action}`);
  if (/\bsecrets\b/.test(text)) problems.push('secret autre que le jeton du dépôt');
  if (/\blatest\b/.test(text)) problems.push('étiquette flottante latest');
  return problems;
}

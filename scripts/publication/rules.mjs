// Publication rules (REL-02, ARCH-014). Pure functions over what the GitHub API answered: each returns the reasons
// to refuse, an empty list when there is none. What is missing or cannot be read is a reason to refuse.
import { CONTRACT } from '../foundation/versions.mjs';

/** Names of the jobs of controles.yml that the main branch requires; a test compares both lists. */
export const REQUIRED_CHECKS = ['Fondations (Windows)', 'Fondations (Linux)', 'Banc', 'Prototype', 'Mutation', 'Dépendances', 'Secrets'];
/** Skipped on main: its result is the one of the pull request that produced the commit. */
export const PULL_REQUEST_CHECK = 'Dépendances';
export const MAIN = 'main';
/** GitHub gives this slug to the check runs of GitHub Actions; any other application can post a run of the same name. */
const ACTIONS_APP = 'github-actions';
const COMMIT = /^[0-9a-f]{40}$/;
const FAILURES = new Set(['failure', 'cancelled', 'timed_out', 'action_required', 'neutral', 'stale', 'startup_failure']);

export function versionProblems({ tag, contract, modules }) {
  if (!contract) return [`${CONTRACT} : aucune version lisible`];
  const problems = tag === `v${contract}` ? [] : [`étiquette ${tag || 'absente'}, attendue v${contract} d'après ${CONTRACT}`];
  for (const { file, version } of modules) {
    if (version !== contract) problems.push(`${file} : version ${version ?? 'illisible'}, différente de ${contract} dans ${CONTRACT}`);
  }
  return problems;
}

/** The tag must still designate the commit that was checked out. */
export function tagProblems({ tag, tagged, commit }) {
  if (!COMMIT.test(commit ?? '')) return ['commit étiqueté illisible'];
  return tagged === commit ? [] : [`étiquette ${tag} : elle désigne ${tagged ?? 'aucun commit lisible'}, pas ${commit}`];
}

/** `comparison` is GitHub's comparison from the commit to the head of main. */
export function mainProblems({ commit, comparison }) {
  const contained = ['ahead', 'identical'].includes(comparison?.status) && comparison.merge_base_commit?.sha === commit;
  return contained ? [] : [`commit ${commit} hors de ${MAIN}, ou comparaison illisible`];
}

/** The one pull request whose merge into main created the commit. */
export function mergedPullRequest(pulls, { commit, repository }) {
  if (!Array.isArray(pulls)) return { problems: ['pull requests du commit illisibles'] };
  const merged = pulls.filter((pull) => pull?.merged_at && pull.merge_commit_sha === commit && pull.base?.ref === MAIN && pull.base.repo?.full_name === repository);
  if (merged.length !== 1) return { problems: [`${merged.length} pull request fusionnée dans ${MAIN} par le commit ${commit}, une attendue`] };
  const { number, head } = merged[0];
  if (!COMMIT.test(head?.sha ?? '')) return { problems: [`pull request ${number} : dernière tête illisible`] };
  return { number, head: head.sha, problems: [] };
}

function runProblem(run) {
  if (run.status !== 'completed') return typeof run.status === 'string' ? `en cours (${run.status})` : 'illisible';
  if (run.conclusion === 'success') return null;
  if (run.conclusion === 'skipped') return 'ignoré';
  return FAILURES.has(run.conclusion) ? `non réussi (${run.conclusion})` : 'illisible';
}

/** Each named check must have succeeded on the commit. Of several runs of one name, the last created counts. */
export function checkProblems(names, runs, commit) {
  if (!Array.isArray(runs)) return names.map((name) => `contrôle « ${name} » illisible sur ${commit}`);
  return names.flatMap((name) => {
    const named = runs.filter((run) => run?.name === name && run.app?.slug === ACTIONS_APP && run.head_sha === commit);
    if (named.length === 0) return [`contrôle « ${name} » absent de GitHub Actions sur ${commit}`];
    // The identifier grows with each run; a queued run has no start time to compare.
    if (!named.every(({ id }) => Number.isSafeInteger(id))) return [`contrôle « ${name} » illisible sur ${commit}`];
    const problem = runProblem(named.reduce((last, run) => (run.id > last.id ? run : last), named[0]));
    return problem ? [`contrôle « ${name} » ${problem} sur ${commit}`] : [];
  });
}

/** A published number is never used again: neither as a GitHub release nor as an image tag. */
export function reuseProblems({ tag, version, release, imageVersions }) {
  const problems = release ? [`version GitHub ${tag} déjà publiée`] : [];
  if (!Array.isArray(imageVersions) || !imageVersions.every((entry) => Array.isArray(entry?.metadata?.container?.tags))) {
    return [...problems, 'versions publiées de l\'image illisibles'];
  }
  if (imageVersions.some((entry) => entry.metadata.container.tags.includes(version))) problems.push(`image ${version} déjà publiée`);
  return problems;
}

/** Every reason to refuse, so that one run tells them all. `github` reads the API, and throws when it cannot. */
export async function publicationProblems({ tag, commit, repository, versions, github }) {
  const problems = versionProblems({ tag, ...versions });
  const collect = async (rule) => {
    try {
      problems.push(...await rule());
    } catch (error) {
      problems.push(`lecture impossible, ${error.message}`);
    }
  };
  await collect(async () => tagProblems({ tag, tagged: await github.taggedCommit(tag), commit }));
  await collect(async () => mainProblems({ commit, comparison: await github.compareWithMain(commit) }));
  await collect(async () => checkProblems(REQUIRED_CHECKS.filter((name) => name !== PULL_REQUEST_CHECK), await github.checkRuns(commit), commit));
  await collect(async () => {
    const pull = mergedPullRequest(await github.pullRequests(commit), { commit, repository });
    if (pull.problems.length) return pull.problems.map((problem) => `contrôle « ${PULL_REQUEST_CHECK} » : ${problem}`);
    return checkProblems([PULL_REQUEST_CHECK], await github.checkRuns(pull.head), pull.head);
  });
  await collect(async () => reuseProblems({ tag, version: versions.contract, release: await github.release(tag), imageVersions: await github.imageVersions() }));
  return problems;
}

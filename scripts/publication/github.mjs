// Read-only access to the GitHub REST API, for the publication rules. An answer that is not complete is an error:
// the caller refuses the publication. Errors name the route and the status, never the token nor the body.
import { MAIN } from './rules.mjs';

export const IMAGE_PACKAGE = 'heimdall-gateway';
const PAGE = 100;
const MAX_PAGES = 50;
const TIMEOUT_MS = 30_000;

export function githubReader({ apiUrl, repository, token, fetch = globalThis.fetch }) {
  const headers = { accept: 'application/vnd.github+json', authorization: `Bearer ${token}`, 'x-github-api-version': '2022-11-28' };

  /** With `optional`, a 404 is an answer: the resource does not exist. */
  async function get(route, { optional = false } = {}) {
    let response;
    try {
      response = await fetch(`${apiUrl}/${route}`, { headers, redirect: 'error', signal: AbortSignal.timeout(TIMEOUT_MS) });
    } catch {
      throw new Error(`${route} : aucune réponse`);
    }
    if (optional && response.status === 404) return null;
    if (response.status !== 200) throw new Error(`${route} : réponse ${response.status}`);
    try {
      return await response.json();
    } catch {
      throw new Error(`${route} : réponse illisible`);
    }
  }

  /** Every item of a paginated route. `field` holds the items of an answer that also counts them. */
  async function getAll(route, { field, optional } = {}) {
    const items = [];
    for (let page = 1; page <= MAX_PAGES; page++) {
      const answer = await get(`${route}${route.includes('?') ? '&' : '?'}per_page=${PAGE}&page=${page}`, { optional: optional && page === 1 });
      if (answer === null) return [];
      const batch = field ? answer[field] : answer;
      if (!Array.isArray(batch)) throw new Error(`${route} : liste illisible`);
      items.push(...batch);
      if (batch.length === PAGE) continue;
      if (field && answer.total_count !== items.length) throw new Error(`${route} : ${items.length} éléments lus sur ${answer.total_count}`);
      return items;
    }
    throw new Error(`${route} : plus de ${MAX_PAGES} pages`);
  }

  const repo = `repos/${repository}`;
  const commitOf = (object) => (object?.type === 'commit' ? object.sha : undefined);
  return {
    /** Commit that a tag designates, through the tag object when it is annotated. */
    async taggedCommit(tag) {
      const { object } = await get(`${repo}/git/ref/tags/${encodeURIComponent(tag)}`);
      return commitOf(object?.type === 'tag' ? (await get(`${repo}/git/tags/${object.sha}`)).object : object);
    },
    async compareWithMain(commit) {
      const { object } = await get(`${repo}/git/ref/heads/${MAIN}`);
      return get(`${repo}/compare/${commit}...${object?.sha}`);
    },
    // filter=all: the runs that a new attempt replaced are listed too, the rules keep the last one.
    checkRuns: (commit) => getAll(`${repo}/commits/${commit}/check-runs?filter=all`, { field: 'check_runs' }),
    pullRequests: (commit) => getAll(`${repo}/commits/${commit}/pulls`),
    release: (tag) => get(`${repo}/releases/tags/${encodeURIComponent(tag)}`, { optional: true }),
    // 404 before the first publication. A package that this token cannot see would also refuse the push.
    imageVersions: () => getAll(`users/${repository.split('/')[0]}/packages/container/${IMAGE_PACKAGE}/versions`, { optional: true }),
  };
}

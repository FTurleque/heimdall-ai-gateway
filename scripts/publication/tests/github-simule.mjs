// Synthetic GitHub API: the answers of a tag that may be published, which each test then changes.
export const REPOSITORY = 'exemple/heimdall';
export const VERSION = '1.2.3';
export const TAG = `v${VERSION}`;
export const COMMIT = 'c'.repeat(40);
export const HEAD = 'd'.repeat(40);
export const MAIN_HEAD = 'e'.repeat(40);
const ON_MAIN = ['Fondations (Windows)', 'Fondations (Linux)', 'Banc', 'Prototype', 'Mutation', 'Secrets'];

export const checkRun = (id, name, commit, changes = {}) =>
  ({ id, name, head_sha: commit, status: 'completed', conclusion: 'success', app: { slug: 'github-actions' }, ...changes });

/** State of a repository where every rule holds. */
export function publishable({ commit = COMMIT, tag = TAG } = {}) {
  return {
    commit,
    tag,
    tagObject: { type: 'commit', sha: commit },
    annotated: undefined,
    comparison: { status: 'ahead', merge_base_commit: { sha: commit } },
    // On main, « Dépendances » exists and is skipped: its result must come from the pull request.
    runs: {
      [commit]: [...ON_MAIN.map((name, index) => checkRun(index + 1, name, commit)), checkRun(90, 'Dépendances', commit, { conclusion: 'skipped' })],
      [HEAD]: [checkRun(50, 'Dépendances', HEAD)],
    },
    pulls: [{ number: 7, merged_at: '2026-01-01T00:00:00Z', merge_commit_sha: commit, base: { ref: 'main', repo: { full_name: REPOSITORY } }, head: { sha: HEAD } }],
    release: null,
    imageVersions: null,
    /** Status that a route answers instead of its data, by fragment of its path. */
    broken: {},
  };
}

/** Status and body that the state gives to a path, pages included. */
export function answer(state, url) {
  const { pathname, searchParams } = new URL(url, 'http://127.0.0.1');
  const broken = Object.entries(state.broken).find(([fragment]) => pathname.includes(fragment));
  if (broken) return { status: broken[1], body: {} };
  const page = (items) => {
    const size = Number(searchParams.get('per_page'));
    return items.slice((Number(searchParams.get('page')) - 1) * size).slice(0, size);
  };
  const found = (body) => (!body ? { status: 404, body: { message: 'Not Found' } } : { status: 200, body });
  const [, route] = /^\/repos\/exemple\/heimdall\/(.+)$/.exec(pathname) ?? [];
  if (route?.startsWith('git/ref/tags/')) return found(route.endsWith(`/${state.tag}`) && { object: state.tagObject });
  if (route?.startsWith('git/tags/')) return found(state.annotated && { object: state.annotated });
  if (route === 'git/ref/heads/main') return found({ object: { type: 'commit', sha: MAIN_HEAD } });
  if (route === `compare/${state.commit}...${MAIN_HEAD}`) return found(state.comparison);
  if (route === `commits/${state.commit}/pulls`) return found(page(state.pulls));
  if (route?.startsWith('releases/tags/')) return found(route.endsWith(`/${state.tag}`) && state.release);
  const [, commit] = /^commits\/([0-9a-f]{40})\/check-runs$/.exec(route ?? '') ?? [];
  if (commit) return found({ total_count: state.total ?? (state.runs[commit] ?? []).length, check_runs: page(state.runs[commit] ?? []) });
  if (pathname === '/users/exemple/packages/container/heimdall-gateway/versions') return found(state.imageVersions && page(state.imageVersions));
  throw new Error(`route inattendue : ${pathname}`);
}

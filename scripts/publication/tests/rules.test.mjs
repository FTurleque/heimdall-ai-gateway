// REL-02-S2, REL-02-S3 and the accepted case of REL-02-S1, on synthetic answers of the GitHub API.
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import http from 'node:http';
import os from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { REPO, importTool, run } from '../../foundation/lib.mjs';
import { VERSIONED_MODULES, declaredVersions } from '../../foundation/versions.mjs';
import { githubReader } from '../github.mjs';
import { PULL_REQUEST_CHECK, REQUIRED_CHECKS, publicationProblems } from '../rules.mjs';
import { COMMIT, HEAD, REPOSITORY, TAG, VERSION, answer, checkRun, publishable } from './github-simule.mjs';

const VERSIONS = { contract: VERSION, modules: VERSIONED_MODULES.map((file) => ({ file, version: VERSION })) };

function problemsOf(state, { tag = state.tag, versions = VERSIONS } = {}) {
  const fetch = async (url) => {
    const { status, body } = answer(state, url);
    return new Response(JSON.stringify(body), { status });
  };
  const github = githubReader({ apiUrl: 'http://127.0.0.1', repository: REPOSITORY, token: 'jeton-fictif', fetch });
  return publicationProblems({ tag, commit: state.commit, repository: REPOSITORY, versions, github });
}

const changed = (change) => {
  const state = publishable();
  change(state);
  return state;
};
const onMain = (name, changes) => (state) => Object.assign(state.runs[COMMIT].find((run) => run.name === name), changes);

test('REL-02-S1 : une étiquette conforme est acceptée', async () => {
  assert.deepEqual(await problemsOf(publishable()), []);
});

test('REL-02-S1 : une étiquette annotée, posée sur la tête de main, est acceptée', async () => {
  const state = changed((it) => {
    it.tagObject = { type: 'tag', sha: 'a'.repeat(40) };
    it.annotated = { type: 'commit', sha: COMMIT };
    it.comparison.status = 'identical';
  });
  assert.deepEqual(await problemsOf(state), []);
});

for (const tag of ['v1.2.4', '1.2.3', 'v1.2', 'v1.2.3-rc.1', 'version']) {
  test(`REL-02-S2 : étiquette ${tag} refusée`, async () => {
    const problems = await problemsOf(publishable({ tag }));
    assert.equal(problems.length, 1, problems.join('\n'));
    assert.match(problems[0], /^étiquette .+, attendue v1\.2\.3/);
  });
}

for (const file of VERSIONED_MODULES) {
  for (const version of ['1.2.4', undefined]) {
    test(`REL-02-S2 : ${file} de version ${version ?? 'illisible'} refusé`, async () => {
      const modules = VERSIONS.modules.map((module) => (module.file === file ? { file, version } : module));
      const problems = await problemsOf(publishable(), { versions: { contract: VERSION, modules } });
      assert.equal(problems.length, 1, problems.join('\n'));
      assert.ok(problems[0].startsWith(`${file} : version ${version ?? 'illisible'}`), problems[0]);
    });
  }
}

test('REL-02-S2 : contrat sans version lisible refusé', async () => {
  const problems = await problemsOf(publishable(), { versions: { ...VERSIONS, contract: undefined } });
  assert.match(problems[0], /heimdall\.yaml : aucune version lisible/);
});

const DEFECTS = {
  absent: ['absent', null],
  ignoré: ['ignoré', { conclusion: 'skipped' }],
  'en file': ['en cours', { status: 'queued', conclusion: null }],
  'en cours': ['en cours', { status: 'in_progress', conclusion: null }],
  échoué: ['non réussi', { conclusion: 'failure' }],
  annulé: ['non réussi', { conclusion: 'cancelled' }],
  neutre: ['non réussi', { conclusion: 'neutral' }],
  'sans conclusion': ['illisible', { conclusion: null }],
  'de conclusion inconnue': ['illisible', { conclusion: 'reussi' }],
  'sans état': ['illisible', { status: undefined }],
  'sans identifiant': ['illisible', { id: undefined }],
  "d'une autre application": ['absent', { app: { slug: 'autre-application' } }],
  'sans application': ['absent', { app: null }],
  "d'un autre commit": ['absent', { head_sha: 'f'.repeat(40) }],
};
for (const name of REQUIRED_CHECKS) {
  const commit = name === PULL_REQUEST_CHECK ? HEAD : COMMIT;
  for (const [label, [reason, changes]] of Object.entries(DEFECTS)) {
    test(`REL-02-S3 : ${name} ${label} refusé`, async () => {
      const problems = await problemsOf(changed(({ runs }) => {
        const index = runs[commit].findIndex((run) => run.name === name);
        if (changes) Object.assign(runs[commit][index], changes);
        else runs[commit].splice(index, 1);
      }));
      assert.equal(problems.length, 1, problems.join('\n'));
      assert.ok(problems[0].startsWith(`contrôle « ${name} » ${reason}`), problems[0]);
    });
  }
}

test('REL-02-S3 : après une relance, le dernier résultat compte, quel que soit son rang dans la liste', async () => {
  const again = (id, changes) => (state) => state.runs[COMMIT].unshift(checkRun(id, 'Banc', COMMIT, changes));
  const failedFirst = changed((state) => { onMain('Banc', { conclusion: 'failure' })(state); again(200, {})(state); });
  assert.deepEqual(await problemsOf(failedFirst), []);
  assert.match((await problemsOf(changed(again(200, { conclusion: 'failure' })))).join(), /« Banc » non réussi/);
  assert.match((await problemsOf(changed(again(200, { status: 'queued', conclusion: null })))).join(), /« Banc » en cours/);
});

test('REL-02-S3 : une réussite d’une autre application ne remplace pas un échec de GitHub Actions', async () => {
  const problems = await problemsOf(changed((state) => {
    onMain('Secrets', { conclusion: 'failure' })(state);
    state.runs[COMMIT].push(checkRun(300, 'Secrets', COMMIT, { app: { slug: 'autre-application' } }));
  }));
  assert.match(problems.join(), /« Secrets » non réussi/);
});

test('REL-02-S3 : les contrôles se lisent sur toutes les pages', async () => {
  const others = (state) => state.runs[COMMIT].unshift(...Array.from({ length: 230 }, (_, index) => checkRun(1000 + index, `Autre ${index}`, COMMIT)));
  assert.deepEqual(await problemsOf(changed(others)), []);
  const failure = changed((state) => { onMain('Mutation', { conclusion: 'failure' })(state); others(state); });
  assert.match((await problemsOf(failure)).join(), /« Mutation » non réussi/);
  assert.match((await problemsOf(changed((state) => { state.total = 300; }))).join(), /éléments lus sur 300/);
});

const PULL_DEFECTS = {
  'aucune pull request': (state) => { state.pulls = []; },
  'pull request non fusionnée': (state) => { state.pulls[0].merged_at = null; },
  'pull request d’un autre commit de fusion': (state) => { state.pulls[0].merge_commit_sha = 'f'.repeat(40); },
  'pull request vers une autre branche': (state) => { state.pulls[0].base.ref = 'autre'; },
  'pull request d’un autre dépôt': (state) => { state.pulls[0].base.repo.full_name = 'autre/heimdall'; },
  'deux pull requests': (state) => { state.pulls.push({ ...state.pulls[0], number: 8 }); },
  'tête illisible': (state) => { state.pulls[0].head = null; },
};
for (const [label, change] of Object.entries(PULL_DEFECTS)) {
  test(`REL-02-S3 : ${label}, « Dépendances » refusé`, async () => {
    const problems = await problemsOf(changed(change));
    assert.equal(problems.length, 1, problems.join('\n'));
    assert.match(problems[0], /^contrôle « Dépendances » : /);
  });
}

const OTHER_DEFECTS = {
  'commit hors de main': [(state) => { state.comparison.status = 'diverged'; }, /hors de main/],
  'commit en avance sur main': [(state) => { state.comparison.status = 'behind'; }, /hors de main/],
  'ancêtre commun différent': [(state) => { state.comparison.merge_base_commit.sha = 'f'.repeat(40); }, /hors de main/],
  'étiquette déplacée': [(state) => { state.tagObject.sha = 'f'.repeat(40); }, /elle désigne f+, pas c+/],
  'version GitHub déjà publiée': [(state) => { state.release = { id: 1 }; }, /version GitHub v1\.2\.3 déjà publiée/],
  'image déjà publiée': [(state) => { state.imageVersions = [{ metadata: { container: { tags: [VERSION] } } }]; }, /image 1\.2\.3 déjà publiée/],
  'versions de l’image illisibles': [(state) => { state.imageVersions = [{}]; }, /versions publiées de l'image illisibles/],
};
for (const [label, [change, expected]] of Object.entries(OTHER_DEFECTS)) {
  test(`REL-02 : ${label}, refusé`, async () => {
    const problems = await problemsOf(changed(change));
    assert.equal(problems.length, 1, problems.join('\n'));
    assert.match(problems[0], expected);
  });
}

test('REL-02 : une image d’une autre version n’empêche pas la publication', async () => {
  assert.deepEqual(await problemsOf(changed((state) => { state.imageVersions = [{ metadata: { container: { tags: ['1.2.2'] } } }]; })), []);
});

const ROUTES = ['/git/ref/tags/', '/git/ref/heads/', '/compare/', `${COMMIT}/check-runs`, `${HEAD}/check-runs`, '/pulls', '/releases/', '/packages/'];
for (const route of ROUTES) {
  for (const status of [403, 500]) {
    test(`REL-02-S3 : réponse ${status} de ${route.replaceAll(/[cd]{40}/g, '<commit>')} refusée`, async () => {
      const problems = await problemsOf(changed((state) => { state.broken[route] = status; }));
      assert.equal(problems.length, 1, problems.join('\n'));
      assert.match(problems[0], new RegExp(`lecture impossible, .+réponse ${status}$`));
    });
  }
}

test('REL-02-S3 : une API muette ou une réponse sans JSON est refusée, sans le jeton dans le message', async () => {
  for (const fetch of [async () => { throw new Error('jeton-fictif'); }, async () => new Response('<html>')]) {
    const github = githubReader({ apiUrl: 'http://127.0.0.1', repository: REPOSITORY, token: 'jeton-fictif', fetch });
    const problems = await publicationProblems({ tag: TAG, commit: COMMIT, repository: REPOSITORY, versions: VERSIONS, github });
    assert.equal(problems.length, 5, problems.join('\n'));
    assert.doesNotMatch(problems.join(), /jeton-fictif/);
  }
});

test('la liste des contrôles est celle des jobs de controles.yml', async () => {
  const { parse } = (await importTool('yaml/dist/index.js')).default;
  const { jobs } = parse(fs.readFileSync(path.join(REPO, '.github/workflows/controles.yml'), 'utf8'));
  const names = Object.values(jobs).flatMap(({ name, strategy }) =>
    (strategy?.matrix.include ?? [{}]).map((row) => name.replaceAll(/\$\{\{ matrix\.(\w+) \}\}/g, (_, key) => row[key])));
  assert.deepEqual(names.sort(), [...REQUIRED_CHECKS].sort());
  assert.deepEqual(Object.values(jobs).filter((job) => job.if).map(({ name }) => name), [PULL_REQUEST_CHECK]);
});

/** Runs the command line against a loopback server, on the commit and the versions of this repository. */
async function commandLine(change = () => {}, env = {}) {
  const { contract } = await declaredVersions((file) => fs.readFileSync(path.join(REPO, file), 'utf8'));
  const state = publishable({ commit: run('git', ['rev-parse', 'HEAD']).out.trim(), tag: `v${contract}` });
  change(state);
  const tokens = new Set();
  const server = http.createServer((request, response) => {
    tokens.add(request.headers.authorization);
    const { status, body } = answer(state, request.url);
    response.writeHead(status, { 'content-type': 'application/json' }).end(JSON.stringify(body));
  });
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  const output = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'heimdall-publication-')), 'sortie');
  try {
    const child = spawn(process.execPath, [path.join(REPO, 'scripts/publication/check.mjs')], {
      env: { ...process.env, GITHUB_REF_TYPE: 'tag', GITHUB_REF_NAME: state.tag, GITHUB_REPOSITORY: REPOSITORY, GITHUB_API_URL: `http://127.0.0.1:${server.address().port}`,
        GITHUB_TOKEN: 'jeton-fictif', GITHUB_OUTPUT: output, ...env },
    });
    let text = '';
    for (const stream of [child.stdout, child.stderr]) stream.on('data', (chunk) => { text += chunk; });
    const code = await new Promise((resolve) => { child.on('close', resolve); });
    return { code, text, tokens, state, contract, outputs: fs.existsSync(output) ? fs.readFileSync(output, 'utf8') : '' };
  } finally {
    server.close();
    fs.rmSync(path.dirname(output), { recursive: true, force: true });
  }
}

test('ligne de commande : code 0 et sorties du job pour une étiquette conforme', async () => {
  const { code, text, tokens, state, contract, outputs } = await commandLine();
  assert.equal(code, 0, text);
  assert.deepEqual([...tokens], ['Bearer jeton-fictif']);
  assert.equal(outputs, `version=${contract}\ncommit=${state.commit}\n`);
});

const REFUSED = {
  'contrôle échoué': [(state) => { state.runs[state.commit][0].conclusion = 'failure'; }, {}, /non réussi/],
  'étiquette différente': [() => {}, { GITHUB_REF_NAME: 'v0.0.1' }, /attendue v/],
  'branche au lieu d’une étiquette': [() => {}, { GITHUB_REF_TYPE: 'branch' }, /n'est pas une étiquette/],
  'jeton absent': [() => {}, { GITHUB_TOKEN: '' }, /variables absentes : GITHUB_TOKEN/],
};
for (const [label, [change, env, expected]] of Object.entries(REFUSED)) {
  test(`ligne de commande : code 1 et aucune sortie, ${label}`, async () => {
    const { code, text, outputs } = await commandLine(change, env);
    assert.equal(code, 1, text);
    assert.match(text, expected);
    assert.equal(outputs, '');
  });
}

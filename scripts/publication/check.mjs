// Tells whether a version tag may be published (REL-02). Called by .github/workflows/publication.yml.
//   node scripts/publication/check.mjs
// Reads GITHUB_REF_TYPE, GITHUB_REF_NAME, GITHUB_REPOSITORY, GITHUB_API_URL and GITHUB_TOKEN; writes `version` and
// `commit` to GITHUB_OUTPUT. Exit code: 0 when every rule holds, 1 otherwise. Reads only: publishes nothing.
import fs from 'node:fs';
import path from 'node:path';
import { REPO, run } from '../foundation/lib.mjs';
import { declaredVersions } from '../foundation/versions.mjs';
import { githubReader } from './github.mjs';
import { publicationProblems } from './rules.mjs';

async function main(env) {
  const missing = ['GITHUB_REF_NAME', 'GITHUB_REPOSITORY', 'GITHUB_API_URL', 'GITHUB_TOKEN'].filter((name) => !env[name]);
  if (missing.length) return [`variables absentes : ${missing.join(', ')}`];
  if (env.GITHUB_REF_TYPE !== 'tag') return ['la référence poussée n\'est pas une étiquette'];
  const tag = env.GITHUB_REF_NAME;
  const commit = run('git', ['rev-parse', '--verify', 'HEAD^{commit}']).out.trim();
  const versions = await declaredVersions((file) => fs.readFileSync(path.join(REPO, file), 'utf8'));
  const github = githubReader({ apiUrl: env.GITHUB_API_URL, repository: env.GITHUB_REPOSITORY, token: env.GITHUB_TOKEN });
  const problems = await publicationProblems({ tag, commit, repository: env.GITHUB_REPOSITORY, versions, github });
  if (problems.length === 0) {
    if (env.GITHUB_OUTPUT) fs.appendFileSync(env.GITHUB_OUTPUT, `version=${versions.contract}\ncommit=${commit}\n`);
    console.log(`Publication permise : ${tag}, commit ${commit}.`);
  }
  return problems;
}

let problems;
try {
  problems = await main(process.env);
} catch (error) {
  problems = [`contrôle impossible, ${error.message}`];
}
if (problems.length) {
  console.error('Publication refusée :');
  for (const problem of problems) console.error(`- ${problem}`);
  process.exitCode = 1;
}

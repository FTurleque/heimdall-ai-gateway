// Reads publication.yml and proves that each forbidden change is seen.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { test } from 'node:test';
import { REPO, importTool } from '../../foundation/lib.mjs';
import { workflowProblems } from '../workflow.mjs';

const { parse } = (await importTool('yaml/dist/index.js')).default;
const read = (name) => fs.readFileSync(path.join(REPO, '.github/workflows', name), 'utf8');
const TEXT = read('publication.yml');
const problemsOf = (text) => workflowProblems(parse(text), text);

test('publication.yml respecte les règles', () => {
  assert.deepEqual(problemsOf(TEXT), []);
});

const CHECKOUT = 'actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1';
const READ_CHECKS = '      checks: read';
const DEFECTS = {
  'déclenchement à la demande': ['    tags: ["v*"]', '    tags: ["v*"]\n  workflow_dispatch:', /déclencheur/],
  'déclenchement par une branche': ['    tags: ["v*"]', '    tags: ["v*"]\n    branches: [main]', /déclencheur/],
  'toute étiquette': ['["v*"]', '["*"]', /déclencheur/],
  'action désignée par son étiquette': [CHECKOUT, 'actions/checkout@v7', /action non figée/],
  'empreinte abrégée': [CHECKOUT, 'actions/checkout@3d3c42e # v7.0.1', /action non figée/],
  'action sans version en commentaire': [CHECKOUT, CHECKOUT.split(' ')[0], /action non figée/],
  'image d’action': [CHECKOUT, 'docker://alpine:3', /action non figée/],
  'écriture dans la construction': [READ_CHECKS, '      checks: write', /preparer : droit checks: write/],
  'écriture du contenu dans la construction': ['permissions:\n      contents: read', 'permissions:\n      contents: write', /preparer : droit contents: write/],
  'droit de trop dans la publication': ['      actions: read', '      actions: write', /publier : droit actions: write/],
  'droits par défaut élargis': ['permissions:\n  contents: read', 'permissions:\n  contents: write', /droits par défaut/],
  'droits par défaut retirés': ['permissions:\n  contents: read\n', '', /droits par défaut/],
  'droits globaux': ['    permissions:\n      actions: read\n      contents: write\n      packages: write', '    permissions: write-all', /droits non détaillés/],
  'publication sans attendre la vérification': ['    needs: preparer\n', '', /n'attend pas/],
  'publication malgré un échec': ['    needs: preparer\n', '    needs: preparer\n    if: always()\n', /condition/],
  'règles dont l’échec est toléré': ['        id: regles\n', '        id: regles\n        continue-on-error: true\n', /échec toléré/],
  'expression dans un script': ['run: node scripts/publication/check.mjs', 'run: node scripts/publication/check.mjs ${{ github.ref_name }}', /expression dans un script/],
  'autre secret': ['GH_TOKEN: ${{ github.token }}', 'GH_TOKEN: ${{ secrets.AUTRE }}', /secret/],
  'image latest': ['docker push "$image:$VERSION"', 'docker push "$image:latest"', /latest/],
  'nom d’un contrôle obligatoire': ['name: Publier la version', 'name: Secrets', /contrôle obligatoire/],
};
for (const [label, [from, to, expected]] of Object.entries(DEFECTS)) {
  test(`publication.yml : ${label}, refusé`, () => {
    assert.ok(TEXT.includes(from), `motif introuvable : ${from}`);
    const text = TEXT.replace(from, () => to);
    assert.match(problemsOf(text).join('\n'), expected);
  });
}

test('le contrôle précède toute construction, et la publication vient après l’état sain', () => {
  const steps = parse(TEXT).jobs.preparer.steps.map(({ run }) => run ?? '');
  const rank = (pattern) => steps.findIndex((run) => pattern.test(run));
  const order = [/check\.mjs/, /mvnw/, /docker build/, /running healthy/, /docker save/].map(rank);
  assert.ok(order[0] >= 0);
  assert.deepEqual(order, [...order].sort((left, right) => left - right));
  assert.equal(new Set(order).size, order.length);
});

test('les actions sont celles de controles.yml', () => {
  const actions = (text) => [...text.matchAll(/uses: (\S+)/g)].map((match) => match[1]);
  const known = new Set(actions(read('controles.yml')));
  assert.deepEqual(actions(TEXT).filter((action) => !known.has(action)), []);
});

test('controles.yml exécute cette suite, après s’être assuré qu’elle existe', () => {
  const steps = Object.values(parse(read('controles.yml')).jobs).flatMap((job) => job.steps);
  assert.ok(steps.some(({ run }) => run === 'ls scripts/publication/tests/*.test.mjs\nnode --test "scripts/publication/tests/*.test.mjs"\n'));
});

import assert from 'node:assert/strict';
import { test } from 'node:test';
import { aroundInference, describeSeries, EXPECTED, unexpectedReads, warmUp } from '../src/lectures.mjs';

const exchange = (chemin, ms) => ({ chemin, statut: 200, ms });
const request = (paths, ms = 20) => ({ ms, exchanges: paths.map((path) => exchange(path, path === '/api/chat' ? 10 : 1.5)) });

test('l’échauffement s’arrête à la première demande servie et échoue après le dernier essai admis', async () => {
  const served = (at) => {
    const calls = { count: 0 };
    calls.serve = async () => ({ issue: (calls.count += 1) === at ? 'OK' : 'UNAVAILABLE' });
    return calls;
  };
  for (const at of [1, 5]) {
    const calls = served(at);
    await warmUp('resume', 5, calls.serve);
    assert.equal(calls.count, at);
  }
  const never = served(6);
  await assert.rejects(warmUp('resume', 5, never.serve), { message: 'resume : aucune demande servie avant la série' });
  assert.equal(never.count, 5);
});

test('les lectures se séparent autour de la seule inférence de la demande', () => {
  const { avant, inference, apres } = aroundInference(['/api/status', '/api/embed', '/api/tags'].map((path) => exchange(path, 1)));
  assert.deepEqual([avant, apres].map((reads) => reads.map(({ chemin }) => chemin)), [['/api/status'], ['/api/tags']]);
  assert.equal(inference.chemin, '/api/embed');
});

test('une demande sans inférence, à deux inférences ou qui charge un modèle ne se mesure pas', () => {
  for (const paths of [[], ['/api/status'], ['/api/chat', '/api/chat'], ['/api/ps', '/api/generate', '/api/chat']]) {
    assert.throws(() => aroundInference(paths.map((path) => exchange(path, 1))), /seule inférence/);
  }
});

test('une série compte chaque suite de lectures et leurs durées', () => {
  const series = describeSeries([request(['/api/status', '/api/ps', '/api/chat'], 20), request(['/api/status', '/api/chat'], 30)]);
  assert.equal(series.demandes, 2);
  assert.deepEqual(series.avant.suites, { '/api/status /api/ps': 1, '/api/status': 1 });
  assert.deepEqual(series.avant.par_lecture_ms['/api/ps'], { p50: 1.5, p95: 1.5, max: 1.5 });
  assert.deepEqual(series.avant.ensemble_ms, { p50: 1.5, p95: 3, max: 3 });
  assert.deepEqual(series.apres, { suites: { '': 2 }, par_lecture_ms: {}, ensemble_ms: { p50: 0, p95: 0, max: 0 } });
  assert.deepEqual([series.inference_ms.p50, series.demande_ms.max], [10, 30]);
});

test('une lecture en trop, en moins, déplacée ou une série absente est un écart', () => {
  const observed = () => Object.fromEntries(Object.entries(EXPECTED).map(([setting, operations]) => [setting, Object.fromEntries(
    Object.entries(operations).map(([operation, { avant, apres }]) => [operation, { avant: { suites: { [avant.join(' ')]: 3 } }, apres: { suites: { [apres.join(' ')]: 3 } } }]),
  )]));
  assert.deepEqual(unexpectedReads(observed()), []);
  for (const suites of [{}, { '/api/ps /api/status': 3 }, { '/api/status': 3 }, { '/api/status /api/ps': 2, '/api/status /api/ps /api/ps': 1 }]) {
    const changed = observed();
    changed.sans_profil.resume.avant.suites = suites;
    assert.deepEqual(unexpectedReads(changed), ['sans_profil : resume, avant']);
  }
  const { sans_profil: only } = observed();
  assert.equal(unexpectedReads({ sans_profil: only }).length, 8);
});

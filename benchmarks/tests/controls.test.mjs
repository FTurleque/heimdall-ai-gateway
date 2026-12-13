import assert from 'node:assert/strict';
import { hostname, homedir, userInfo } from 'node:os';
import { test } from 'node:test';
import { admissibility, ELIMINATORY } from '../src/controls.mjs';
import { personalData } from '../src/manifest.mjs';

const results = (changes = {}) => Object.fromEntries(ELIMINATORY.map((name) => [name, { resultat: changes[name] ?? 'réussi' }]));

test('EVAL-09-S1 : un seul contrôle échoué élimine le candidat', () => {
  assert.equal(admissibility(results()), true);
  assert.equal(admissibility(results({ refus_avant_appel: 'échoué', hors_ligne: 'indéterminé' })), false);
});

test('EVAL-09-S2 : un contrôle indéterminé ou absent ne vaut pas réussite', () => {
  assert.equal(admissibility(results({ hors_ligne: 'indéterminé' })), null);
  assert.equal(admissibility({}), null);
});

test('EVAL-02-S1 : les données personnelles sont reconnues', () => {
  for (const value of [userInfo().username, hostname(), homedir(), '192.168.10.4']) assert.ok(personalData(JSON.stringify({ value })).length > 0);
  assert.deepEqual(personalData('{"ollama":"0.40.22","adresse":"127.0.0.1:11500"}'), []);
});

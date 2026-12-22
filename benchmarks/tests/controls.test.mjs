import assert from 'node:assert/strict';
import { homedir, hostname, userInfo } from 'node:os';
import { test } from 'node:test';
import { admissibility, ELIMINATORY } from '../src/controls.mjs';
import { localIdentity, personalData } from '../src/manifest.mjs';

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
  const identity = ['prenom', 'POSTE-FICTIF', 'D:\\profils\\prenom'];
  for (const value of [...identity, 'poste-fictif', '192.168.10.4']) assert.ok(personalData(JSON.stringify({ value }), identity).length > 0, value);
  assert.deepEqual(personalData('{"ollama":"0.40.22","adresse":"127.0.0.1:11500"}', identity), []);
});

test('EVAL-02-S1 : sans identité fournie, celle du poste est recherchée', () => {
  assert.deepEqual(localIdentity(), [userInfo().username, hostname(), homedir()]);
  assert.ok(personalData(JSON.stringify({ value: homedir() })).includes(homedir()));
});

test('EVAL-02-S1 : un nom de deux caractères est écarté, un nom de trois caractères est reconnu', () => {
  assert.deepEqual(personalData('{"poste":"pc"}', ['pc']), []);
  assert.deepEqual(personalData('{"poste":"pc1"}', ['pc1']), ['pc1']);
});

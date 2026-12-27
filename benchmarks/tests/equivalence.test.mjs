import assert from 'node:assert/strict';
import { test } from 'node:test';
import { compareVectors, onDevice, rawAnswer, verdictOf } from '../src/equivalence.mjs';

test('des vecteurs égaux ont un cosinus de 1 et aucun écart', () => {
  assert.deepEqual(compareVectors([[1, 0], [0.6, 0.8]], [[1, 0], [0.6, 0.8]]), {
    textes: 2, cosinus_par_texte: [1, 1], cosinus_minimal: 1, textes_sous_le_seuil: 0, vecteurs_identiques: 2, ecart_maximal: 0,
  });
});

test('un seul texte sous le seuil se compte', () => {
  const result = compareVectors([[1, 0], [1, 0]], [[1, 0], [0.9, 0.1]]);
  assert.deepEqual([result.textes_sous_le_seuil, result.vecteurs_identiques, result.cosinus_minimal < 0.999], [1, 1, true]);
  assert.equal(compareVectors([[1, 0]], [[0, 0]]).textes_sous_le_seuil, 1, 'un cosinus non calculable n’atteint pas le seuil');
});

test('des lots absents, vides ou de formes différentes ne se comparent pas', () => {
  for (const [a, b] of [[undefined, [[1]]], [[], []], [[[1]], [[1], [1]]], [[[1, 0]], [[1]]]]) assert.equal(compareVectors(a, b), null);
});

test('le constat reste indéterminé sans mesure ou sans mêmes poids', () => {
  const met = { textes_sous_le_seuil: 0 };
  assert.equal(verdictOf({ gpu: met, cpu: met }, true), 'seuil atteint');
  assert.equal(verdictOf({ gpu: met, cpu: null }, true), 'indéterminé');
  assert.equal(verdictOf({ gpu: met, cpu: met }, false), 'indéterminé');
  assert.equal(verdictOf({ gpu: met, cpu: { textes_sous_le_seuil: 1 } }, true), 'seuil non atteint');
  assert.equal(verdictOf({}, true), 'indéterminé');
});

test('une passe ne compare que deux calculs du même matériel', () => {
  const held = (card) => [{ dont_carte_mio: card }];
  assert.equal(onDevice('gpu', { reference: true, installed: held(309) }), true);
  assert.equal(onDevice('cpu', { reference: false, installed: held(0) }), true);
  assert.equal(onDevice('cpu', { reference: false, installed: held(303) }), false);
  assert.equal(onDevice('gpu', { reference: false, installed: held(309) }), false);
  assert.equal(onDevice('cpu', { reference: false, installed: held(null) }), false);
  assert.equal(onDevice('cpu', { reference: false, installed: [] }), false);
});

test('une réponse brute donne son statut et son corps', () => {
  assert.deepEqual(rawAnswer(Buffer.from('HTTP/1.0 200 OK\r\nContent-Type: application/json\r\n\r\n{"embeddings":[[1]]}')), { statut: 200, corps: { embeddings: [[1]] } });
});

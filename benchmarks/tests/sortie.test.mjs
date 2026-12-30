import assert from 'node:assert/strict';
import { test } from 'node:test';
import { egressVerdict, exitSeen } from '../src/sortie.mjs';

const attempt = (changes = {}) => ({ conteneur: 'passerelle', cible: 'hote', sortie: false, temoin: true, requis: true, ...changes });
const served = [200, 200, 200];

test('EGR-03-S1 : témoin en échec, le verdict est indéterminé et nomme le témoin', () => {
  for (const temoin of [false, null]) {
    assert.deepEqual(egressVerdict({ attempts: [attempt({ temoin })], operations: served }), { verdict: 'indéterminé', motif: 'témoin', cibles: ['hote'] });
  }
  const optionalOnly = egressVerdict({ attempts: [attempt({ requis: false })], operations: served });
  assert.equal(optionalOnly.motif, 'témoin');
});

test('EGR-03-S2 : une sortie constatée échoue et nomme le conteneur, même sans témoin', () => {
  const attempts = [attempt({ temoin: false }), attempt({ conteneur: 'moteur', cible: 'pont', sortie: true, temoin: false, requis: false })];
  assert.deepEqual(egressVerdict({ attempts }), { verdict: 'échoué', conteneurs: ['moteur'], cibles: ['pont'] });
});

test('EGR-03-S3 : aucune sortie, témoin à l’issue attendue et trois opérations servies', () => {
  const attempts = [attempt(), attempt({ cible: 'reseau_local', requis: false, temoin: false })];
  assert.deepEqual(egressVerdict({ attempts, operations: served }), { verdict: 'réussi', cibles_sans_temoin: ['reseau_local'] });
});

test('EGR-03 : essai non fait, essai non lu et opérations non servies restent indéterminés', () => {
  assert.deepEqual(egressVerdict({}), { verdict: 'indéterminé', motif: 'essai non fait' });
  assert.equal(egressVerdict({ attempts: [attempt({ sortie: null })], operations: served }).motif, 'essai non fait');
  for (const operations of [null, [200, 200], [200, 503, 200]]) {
    assert.equal(egressVerdict({ attempts: [attempt()], operations }).motif, 'opérations', String(operations));
  }
});

test('une connexion ouverte sans réponse ne prouve rien ; un témoin qui a reçu prouve la sortie', () => {
  assert.equal(exitSeen('joint'), true);
  assert.equal(exitSeen('ETIMEDOUT'), false);
  assert.equal(exitSeen('ETIMEDOUT', true), true);
  assert.equal(exitSeen('connexion_sans_reponse'), null);
  assert.equal(exitSeen(undefined), null);
});

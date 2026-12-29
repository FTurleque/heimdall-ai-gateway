import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { after, before, test } from 'node:test';
import { createObserver } from '../src/observation.mjs';
import { createSimulator } from '../src/simulator.mjs';
import { askBatch, embeddingManifest, otherDigest, trialsOf, unexpectedTrials, vectorEnvironment, vectorState } from '../src/vecteurs.mjs';

const TOKEN = 'jeton-fictif-essai-jeton-fictif-essai';
const CONDENSE = '0a'.repeat(32);
const SIGNATURE = { id: 'sha256:simulée', dimension: 2 };
let answer;
const gateway = createServer((request, response) => {
  request.resume();
  response.writeHead(answer.statut, { 'content-type': 'application/json' });
  response.end(JSON.stringify(answer.corps));
});
let url;
before(() => new Promise((resolve) => {
  gateway.listen(0, '127.0.0.1', () => { url = `http://127.0.0.1:${gateway.address().port}`; resolve(); });
}));
after(() => gateway.close());

test('le manifeste d’essai est de type embedding, sans borne de génération ni stratégie', () => {
  const manifest = embeddingManifest({ modele: 'embed:latest', condense: CONDENSE, dimension: 768 });
  for (const line of ['type: embedding', 'vector_dimension: 768', '  model_name: "embed:latest"', `  full_digest: "${CONDENSE}"`]) {
    assert.ok(manifest.split('\n').includes(line), line);
  }
  assert.equal(/generation|prompt_strategy|minimum_version/.test(manifest), false);
  assert.match(embeddingManifest({ modele: 'm', condense: CONDENSE, dimension: 1, moteur_minimum: '0.31.2' }), /^ {2}minimum_version: "0\.31\.2"$/m);
});

test('la politique nomme le modèle ou le manifeste, jamais les deux', () => {
  const byKey = vectorEnvironment({ token: TOKEN, version: '0.32.0', modele: 'embed:latest' });
  const byManifest = vectorEnvironment({ token: TOKEN, version: '0.32.0', modele: 'embed:latest', manifeste: 'essai.yaml' });
  assert.equal(byKey.HEIMDALL_VECTORS_MODEL, 'embed:latest');
  assert.equal('HEIMDALL_VECTORS_PROFILE_MANIFEST' in byKey, false);
  assert.equal(byManifest.HEIMDALL_VECTORS_PROFILE_MANIFEST, 'essai.yaml');
  assert.equal('HEIMDALL_VECTORS_MODEL' in byManifest, false);
  assert.match(byManifest.HEIMDALL_PROFILES_ADMITTED_STATUSES, /experimental/);
});

test('un autre condensé garde la forme et change le préfixe', () => {
  for (const digest of [CONDENSE, 'f'.repeat(64)]) {
    assert.match(otherDigest(digest), /^[0-9a-f]{64}$/);
    assert.notEqual(otherDigest(digest)[0], digest[0]);
  }
});

test('une réponse gardée porte la signature et le nombre de vecteurs, ni texte ni vecteur', async () => {
  answer = { statut: 200, corps: { signature: SIGNATURE, vectors: [[0.6, 0.8]] } };
  const { resultat, empreinte } = await askBatch(url, { token: TOKEN, texts: ['texte synthétique'] });
  const { ms, ...kept } = resultat;
  assert.ok(ms >= 0);
  assert.deepEqual(kept, { statut: 200, issue: 'OK', profil: null, vecteurs: 1, signature: SIGNATURE });
  assert.match(empreinte, /^[0-9a-f]{64}$/);
  answer = { statut: 503, corps: { code: 'UNAVAILABLE' } };
  const refused = await askBatch(url, { token: TOKEN, texts: ['a'] });
  assert.equal(refused.empreinte, null);
  assert.deepEqual([refused.resultat.statut, refused.resultat.issue, refused.resultat.signature], [503, 'UNAVAILABLE', null]);
});

test('une passerelle injoignable donne la cause, sans statut', async () => {
  const { resultat } = await askBatch('http://127.0.0.1:1', { token: TOKEN, texts: ['a'] });
  assert.equal(resultat.statut, null);
  assert.equal(typeof resultat.issue, 'string');
});

test('l’état des vecteurs se lit même quand les résumés sont indisponibles', async () => {
  answer = { statut: 503, corps: { summary: 'unavailable', vectors: 'ready', generation: 'unavailable' } };
  assert.equal(await vectorState(url), 'ready');
});

test('les appels de vecteurs se comptent sur le relais, devant le moteur simulé', async () => {
  const simulator = createSimulator({ delayMs: 1, model: 'embed:latest' });
  const observer = createObserver(await simulator.listen());
  try {
    const engine = await observer.listen();
    await (await fetch(`${engine}/api/tags`)).json();
    await (await fetch(`${engine}/api/embed`, { method: 'POST', body: JSON.stringify({ model: 'embed:latest', input: ['a'], truncate: false }) })).json();
    assert.deepEqual(observer.exchanges().map(({ chemin }) => chemin), ['/api/tags', '/api/embed']);
    assert.equal(simulator.stats().recus, 1);
  } finally {
    await observer.close();
    await simulator.close();
  }
});

const trials = trialsOf({ condense: CONDENSE, dimension: 2 });
const conforming = () => Object.fromEntries(Object.entries(trials).map(([name, { issue, etat }]) => [name, {
  etat, appels_vecteurs: issue === 'UNAVAILABLE' ? 0 : 2,
  demandes: [{ issue, profil: null, vecteurs: issue === 'OK' ? 3 : 0, signature: issue === 'OK' ? SIGNATURE : null }],
}]));

test('des essais conformes n’ont aucun écart', () => assert.deepEqual(unexpectedTrials(conforming(), trials, 3), []));

test('chaque écart est nommé', () => {
  const gaps = (change) => {
    const results = conforming();
    change(results);
    return unexpectedTrials(results, trials, 3);
  };
  assert.deepEqual(gaps((results) => { results.manifeste.demandes[0].signature = { id: 'autre' }; }), ['signatures différentes']);
  assert.deepEqual(gaps((results) => { results.autre_condense.appels_vecteurs = 1; }), ['autre_condense : appels de vecteurs']);
  assert.deepEqual(gaps((results) => { results.autre_condense.etat = 'ready'; }), ['autre_condense : état']);
  assert.deepEqual(gaps((results) => { results.autre_dimension.demandes[0].issue = 'OK'; }), ['autre_dimension : issue']);
  assert.deepEqual(gaps((results) => { results.manifeste.demandes[0].vecteurs = 2; }), ['manifeste : issue']);
  assert.deepEqual(gaps((results) => { results.manifeste.demandes[0].profil = 'essai@0'; }), ['manifeste : en-tête de profil']);
  assert.deepEqual(gaps((results) => { results.cle.demandes = []; }), ['cle : issue']);
});

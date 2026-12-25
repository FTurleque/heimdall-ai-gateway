import assert from 'node:assert/strict';
import { after, before, beforeEach, test } from 'node:test';
import { setTimeout as sleep } from 'node:timers/promises';
import { createSimulator, fragmentsOf, SIMULATED_SUMMARY } from '../src/simulator.mjs';

const simulator = createSimulator({ delayMs: 60 });
let url;
before(async () => { url = await simulator.listen(); });
after(() => simulator.close());
beforeEach(() => simulator.configure({ mode: 'ok', delayMs: 60, dimension: 8, defaut: 'aucun', contexte: 4000, contexteStatut: 400, digest: null, version: '0.32.0' }));

test('un corps de chat ou de configuration qui n’est pas un objet reçoit 400 sans arrêter le simulateur', async () => {
  for (const body of ['null', '[]', '5', '{pas du json']) {
    assert.equal((await fetch(url + '/api/chat', { method: 'POST', body })).status, 400, `chat ${body}`);
    assert.equal((await fetch(url + '/_sim/config', { method: 'POST', body })).status, 400, `config ${body}`);
  }
  assert.equal((await chat()).status, 200);
});

test('les fragments d’un texte se lisent bout à bout, un par mot', () => {
  const texts = {
    'Trois faits.': ['Trois ', 'faits.'],
    '\n  Trois\tfaits \u00a0conservés. ': ['\n  Trois\t', 'faits \u00a0', 'conservés. '],
    ' \ufeffmot': [' \ufeffmot'],
    mot: ['mot'],
    '': [],
    ' \n\t': [],
  };
  for (const [text, fragments] of Object.entries(texts)) assert.deepEqual(fragmentsOf(text), fragments, JSON.stringify(text));
});

test('un long blanc se découpe en temps linéaire', () => {
  const blank = ' '.repeat(1_000_000);
  const startedAt = performance.now();
  assert.deepEqual(fragmentsOf(blank), []);
  assert.deepEqual(fragmentsOf(`${blank}mot${blank}`), [`${blank}mot${blank}`]);
  assert.ok(performance.now() - startedAt < 5_000);
});

const chat = (path = '/api/chat', options = {}) => fetch(url + path, { method: 'POST', body: JSON.stringify({ model: 'm', messages: [{ role: 'user', content: 'a' }] }), ...options });

test('EVAL-03-S1 : délai respecté, contenu constant, un appel compté', async () => {
  const start = performance.now();
  const first = await (await chat()).json();
  assert.ok(performance.now() - start >= 55);
  const second = await (await chat('/v1/chat/completions')).json();
  assert.equal(first.message.content, SIMULATED_SUMMARY);
  assert.equal(second.choices[0].message.content, SIMULATED_SUMMARY);
  assert.equal(simulator.stats().recus, 2);
  assert.equal(simulator.stats().empreintes[0].messages, simulator.stats().empreintes[1].messages);
});

test('EVAL-03-S2 : erreur, réponse mal formée, coupure et blocage', async () => {
  simulator.configure({ mode: 'erreur' });
  assert.equal((await chat()).status, 500);
  simulator.configure({ mode: 'malforme' });
  await assert.rejects((await chat()).json());
  simulator.configure({ mode: 'coupure' });
  await assert.rejects(chat());
  simulator.configure({ mode: 'blocage' });
  await assert.rejects(chat('/api/chat', { signal: AbortSignal.timeout(150) }), { name: 'TimeoutError' });
});

test("l'annulation est comptée et libère le moteur", async () => {
  simulator.configure({ delayMs: 5000 });
  await assert.rejects(chat('/api/chat', { signal: AbortSignal.timeout(80) }));
  await sleep(50);
  assert.deepEqual([simulator.stats().annules, simulator.stats().en_cours], [1, 0]);
  simulator.configure({ delayMs: 10 });
  assert.equal((await chat()).status, 200);
});

test('les demandes sont traitées une par une', async () => {
  simulator.configure({ delayMs: 40 });
  const start = performance.now();
  await Promise.all([chat(), chat(), chat()]);
  assert.ok(performance.now() - start >= 110);
  assert.equal(simulator.stats().en_cours_max, 1);
});

const embed = (input, extra = {}) => fetch(`${url}/api/embed`, { method: 'POST', body: JSON.stringify({ model: 'm', input, truncate: false, ...extra }) });
const norm = (vector) => Math.sqrt(vector.reduce((sum, value) => sum + value * value, 0));
const SAMPLE = ['Été à côté.', 'Été à côté.', 'Fenêtre.'];

test('VEC-01 : un vecteur par texte, dans l’ordre, identique pour deux textes identiques', async () => {
  simulator.configure({ dimension: 6 });
  const { embeddings } = await (await embed(SAMPLE)).json();
  assert.equal(embeddings.length, 3);
  assert.ok(embeddings.every((vector) => vector.length === 6 && vector.every(Number.isFinite)));
  assert.ok(embeddings.every((vector) => Math.abs(norm(vector) - 1) < 1e-9));
  assert.deepEqual(embeddings[0], embeddings[1]);
  assert.notDeepEqual(embeddings[0], embeddings[2]);
  const [alone] = (await (await embed(['Fenêtre.'])).json()).embeddings;
  assert.deepEqual(alone, embeddings[2]);
});

test('VEC-01 : une chaîne seule est un lot d’un texte', async () => {
  const { embeddings } = await (await embed('Fenêtre.')).json();
  assert.equal(embeddings.length, 1);
});

test('le compteur retient le chemin, le nombre de textes et la troncature, jamais les textes', async () => {
  await embed(SAMPLE);
  const [seen] = simulator.stats().empreintes;
  assert.equal(seen.chemin, '/api/embed');
  assert.equal(seen.lot, 3);
  assert.equal(seen.troncature, false);
  assert.equal(simulator.stats().termines, 1);
  assert.ok(!JSON.stringify(simulator.stats()).includes('Fenêtre'));
});

test('VEC-02 : les défauts du moteur se reconnaissent dans la réponse', async () => {
  simulator.configure({ dimension: 4, defaut: 'vecteur-manquant' });
  assert.equal((await (await embed(SAMPLE)).json()).embeddings.length, 2);
  simulator.configure({ defaut: 'mauvaise-dimension' });
  assert.deepEqual((await (await embed(SAMPLE)).json()).embeddings.map((vector) => vector.length), [4, 5, 4]);
  simulator.configure({ defaut: 'mal-normalise' });
  assert.ok((await (await embed(SAMPLE)).json()).embeddings.every((vector) => Math.abs(norm(vector) - 1) > 0.5));
  simulator.configure({ defaut: 'non-fini' });
  const raw = await (await embed(SAMPLE)).text();
  assert.match(raw, /1e999/);
  assert.equal(JSON.parse(raw).embeddings[0][0], Infinity);
});

test('VEC-04 : un texte trop long est refusé sans troncature, et tronqué si la troncature est demandée', async () => {
  simulator.configure({ contexte: 10 });
  const refused = await embed(['court', 'x'.repeat(11)]);
  assert.equal(refused.status, 400);
  assert.match((await refused.json()).error, /input length exceeds the context length/);
  simulator.configure({ contexteStatut: 413 });
  assert.equal((await embed(['x'.repeat(11)])).status, 413);
  const truncated = await embed(['x'.repeat(11)], { truncate: true });
  assert.equal(truncated.status, 200);
  const exact = await (await embed(['x'.repeat(10)])).json();
  assert.deepEqual((await truncated.json()).embeddings, exact.embeddings);
});

test('le manifeste et la version du moteur se lisent et se remplacent', async () => {
  simulator.configure({ digest: 'a'.repeat(64), version: '0.32.0' });
  const { models } = await (await fetch(`${url}/api/tags`)).json();
  assert.equal(models[0].digest, 'a'.repeat(64));
  assert.equal((await (await fetch(`${url}/api/version`)).json()).version, '0.32.0');
  const before = (await (await embed(['Fenêtre.'])).json()).embeddings;
  simulator.configure({ digest: 'b'.repeat(64), version: '0.40.22' });
  assert.equal((await (await fetch(`${url}/api/tags`)).json()).models[0].digest, 'b'.repeat(64));
  assert.equal((await (await fetch(`${url}/api/version`)).json()).version, '0.40.22');
  assert.notDeepEqual((await (await embed(['Fenêtre.'])).json()).embeddings, before);
});

test('les modes de panne valent aussi pour les vecteurs', async () => {
  simulator.configure({ mode: 'erreur' });
  assert.equal((await embed(SAMPLE)).status, 500);
  simulator.configure({ mode: 'malforme' });
  await assert.rejects((await embed(SAMPLE)).json());
});

test('une demande de vecteurs sans entrée lisible est refusée par le moteur, pas par une panne du simulateur', async () => {
  for (const body of ['null', '{}', '{"input":null}', '{"input":[1]}', '5', '[]']) {
    const response = await fetch(`${url}/api/embed`, { method: 'POST', body });
    assert.equal(response.status, 400, body);
  }
  assert.equal(simulator.stats().recus, 0);
  assert.equal((await embed(['Fenêtre.'])).status, 200);
});

test('les défauts de vecteurs sur un lot vide rendent un lot vide', async () => {
  for (const defaut of ['vecteur-manquant', 'mauvaise-dimension', 'mal-normalise', 'non-fini']) {
    simulator.configure({ defaut });
    const response = await embed([]);
    assert.equal(response.status, 200, defaut);
    assert.deepEqual((await response.json()).embeddings, [], defaut);
  }
});

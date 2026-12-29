import assert from 'node:assert/strict';
import { after, before, beforeEach, test } from 'node:test';
import { createServer, get } from 'node:http';
import { createObserver, endOfAnswer, errorCause, largestAccepted, loggedRefusals, readinessOver, served, shapeOf } from '../src/observation.mjs';
import { createSimulator, SIMULATED_SUMMARY } from '../src/simulator.mjs';

const simulator = createSimulator({ delayMs: 1 });
let engine;
let observer;
let url;
before(async () => {
  engine = await simulator.listen();
  observer = createObserver(engine);
  url = await observer.listen();
});
after(async () => {
  await observer.close();
  await simulator.close();
});
beforeEach(() => simulator.configure({ delayMs: 1, mode: 'ok', instruction: null }));

const body = (stream) => ({ model: 'm', stream, messages: [{ role: 'user', content: 'été' }], options: { seed: 1, num_ctx: 2 } });
const chat = (stream = false) => fetch(`${url}/api/chat`, { method: 'POST', body: JSON.stringify(body(stream)) });

test('le relais rend la réponse du moteur et ne garde ni message ni sortie', async () => {
  assert.equal((await (await chat()).json()).message.content, SIMULATED_SUMMARY);
  assert.match(await (await chat(true)).text(), /"done":true/);
  for (const [exchange, flux] of [[observer.chats().at(-2), false], [observer.chats().at(-1), true]]) {
    assert.deepEqual(exchange.forme, { champs: ['messages', 'model', 'options', 'stream'], roles: ['user'], flux, options: ['num_ctx', 'seed'], octets_messages: 5 });
    assert.equal(exchange.statut, 200);
    assert.equal(exchange.arret, 'stop');
  }
  const kept = JSON.stringify(observer.exchanges());
  for (const text of ['été', SIMULATED_SUMMARY.slice(0, 12)]) assert.equal(kept.includes(text), false);
});

test('le relais garde les décimales demandées d’une durée, aucune par défaut', async () => {
  await chat();
  assert.equal(Number.isInteger(observer.exchanges().at(-1).ms), true);
  const precise = createObserver(engine, { decimals: 2 });
  try {
    const address = await precise.listen();
    for (let index = 0; index < 5; index += 1) await (await fetch(`${address}/api/version`)).arrayBuffer();
    const durations = precise.exchanges().map(({ ms }) => ms);
    assert.equal(durations.some((ms) => !Number.isInteger(ms)), true);
    assert.deepEqual(durations, durations.map((ms) => Number(ms.toFixed(2))));
  } finally {
    await precise.close();
  }
});

test('le relais refuse un chemin inconnu du moteur, dont une adresse entière', async () => {
  const { port } = new URL(url);
  for (const path of ['/api/pull', '/api/tags?x=1', 'http://127.0.0.1:1/api/tags']) {
    const status = await new Promise((resolve, reject) => {
      get({ host: '127.0.0.1', port, path }, (response) => { response.resume(); resolve(response.statusCode); }).once('error', reject);
    });
    assert.equal(status, 404);
    const { chemin, statut } = observer.exchanges().at(-1);
    assert.deepEqual({ chemin, statut }, { chemin: 'autre', statut: 404 });
  }
});

test('le relais transmet les états du moteur, dont l’instruction du runtime, sans les garder', async () => {
  simulator.configure({ instruction: 'Consigne synthétique.', digest: 'a'.repeat(64) });
  const shown = await (await fetch(`${url}/api/show`, { method: 'POST', body: '{"model":"m"}' })).json();
  assert.equal(shown.system, 'Consigne synthétique.');
  assert.equal((await (await fetch(`${url}/api/tags`)).json()).models[0].digest, 'a'.repeat(64));
  assert.equal(JSON.stringify(observer.exchanges()).includes('Consigne'), false);
});

test('un appel retenu ne parvient pas au moteur', async () => {
  simulator.configure({});
  observer.block(true);
  assert.equal((await chat()).status, 503);
  observer.block(false);
  assert.equal(simulator.stats().recus, 0);
  assert.equal(observer.chats().at(-1).retenu, true);
});

test('une erreur du moteur garde son statut et sa cause, jamais son message', async () => {
  simulator.configure({ mode: 'erreur' });
  assert.equal((await chat()).status, 500);
  const { statut, erreur } = observer.chats().at(-1);
  assert.deepEqual({ statut, erreur }, { statut: 500, erreur: 'autre' });
  assert.equal(errorCause('failed to parse grammar'), 'grammaire du schéma');
  assert.deepEqual(endOfAnswer('{"message":'), { arret: null, jetons_demande: null, jetons: null, erreur: null });
  assert.equal(shapeOf({}).options, null);
});

test('une panne de réseau donne son nom', async () => {
  const { statut, issue, profil } = await served('http://127.0.0.1:9', { path: '/v1/generations', token: 'jeton-fictif-essai-jeton-fictif-essai', body: {} });
  assert.equal(statut, null);
  assert.equal(profil, null);
  assert.notEqual(issue, 'OK');
});

test('le journal donne la cause d’un refus et dit si le profil est celui attendu, sans aucune ligne', () => {
  const line = (id, cause) => `2026-01-01 WARN  [io.hei] (vert-1) profile runtime refused: profile=${id} version=0.1.0 cause=${cause}\n`;
  const log = `démarrage\n${line('essai', 'ANOTHER_DIGEST')}autre ligne\n`;
  assert.deepEqual(loggedRefusals(log, 'essai@0.1.0'), { lignes: 1, profil_attendu: true, causes: ['ANOTHER_DIGEST'] });
  assert.equal(loggedRefusals(log, 'essai@0.1.1').profil_attendu, false);
  assert.deepEqual(loggedRefusals(log + line('voisin', 'ENGINE_TOO_OLD'), 'essai@0.1.0'), { lignes: 2, profil_attendu: false, causes: ['ANOTHER_DIGEST', 'ENGINE_TOO_OLD'] });
  assert.deepEqual(loggedRefusals('démarrage\n', 'essai@0.1.0'), { lignes: 0, profil_attendu: false, causes: [] });
});

test('la disponibilité se compte par statut sur toute la durée', async () => {
  const answers = [503, 503, 200];
  const server = createServer((request, response) => { response.writeHead(answers.shift() ?? 200, { connection: 'close' }).end(); });
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  const { duree_ms: elapsed, statuts } = await readinessOver(`http://127.0.0.1:${server.address().port}`, { durationMs: 1_000, pollMs: 5 });
  await new Promise((resolve) => { server.close(resolve); });
  assert.ok(elapsed >= 1_000);
  assert.equal(statuts[503], 2);
  assert.ok(statuts[200] >= 1);
  assert.deepEqual(Object.keys((await readinessOver('http://127.0.0.1:9', { durationMs: 1, pollMs: 1 })).statuts), ['null']);
});

test('la plus grande entrée admise se trouve par dichotomie', async () => {
  for (const limit of [1, 2, 731, 999, 1_000]) assert.equal(await largestAccepted(async (length) => length <= limit, 1_000), limit);
  assert.equal(await largestAccepted(async () => false, 1_000), null);
});

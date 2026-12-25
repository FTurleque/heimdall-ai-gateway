import assert from 'node:assert/strict';
import { after, before, beforeEach, test } from 'node:test';
import { createObserver, endOfAnswer, errorCause, largestAccepted, served, shapeOf } from '../src/observation.mjs';
import { createSimulator, SIMULATED_SUMMARY } from '../src/simulator.mjs';

const simulator = createSimulator({ delayMs: 1 });
let observer;
let url;
before(async () => {
  observer = createObserver(await simulator.listen());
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
  const { statut, issue, profil } = await served('http://127.0.0.1:9', { path: '/v1/generations', token: 'jeton-fictif-essai', body: {} });
  assert.equal(statut, null);
  assert.equal(profil, null);
  assert.notEqual(issue, 'OK');
});

test('la plus grande entrée admise se trouve par dichotomie', async () => {
  for (const limit of [1, 2, 731, 999, 1_000]) assert.equal(await largestAccepted(async (length) => length <= limit, 1_000), limit);
  assert.equal(await largestAccepted(async () => false, 1_000), null);
});

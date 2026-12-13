import assert from 'node:assert/strict';
import { after, before, beforeEach, test } from 'node:test';
import { setTimeout as sleep } from 'node:timers/promises';
import { createSimulator, SIMULATED_SUMMARY } from '../src/simulator.mjs';

const simulator = createSimulator({ delayMs: 60 });
let url;
before(async () => { url = await simulator.listen(); });
after(() => simulator.close());
beforeEach(() => simulator.configure({ mode: 'ok', delayMs: 60 }));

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

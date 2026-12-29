import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { join } from 'node:path';
import { after, before, test } from 'node:test';
import { createSimulator } from '../src/simulator.mjs';
import { reservedPort } from './ports.mjs';

const SCRIPT = join(import.meta.dirname, '../src/sonde.mjs');
const simulator = createSimulator({ delayMs: 1 });
let url;
before(async () => { url = await simulator.listen(); });
after(() => simulator.close());

/** The simulator answers from this process: the probe must not block it. */
const probe = (target, body = '') => new Promise((resolve) => {
  const child = spawn(process.execPath, [SCRIPT, target, '5000'], { stdio: ['pipe', 'pipe', 'pipe'] });
  const output = { stdout: '', stderr: '' };
  for (const name of ['stdout', 'stderr']) child[name].on('data', (chunk) => { output[name] += chunk; });
  child.once('close', (code) => resolve({ code, ...output }));
  child.stdin.on('error', () => {});
  child.stdin.end(body);
});

test('la sonde refuse une adresse hors du réseau local, sans rien envoyer', async () => {
  for (const target of ['https://example.com/', 'http://8.8.8.8/', 'http://172.32.0.1/', 'http://127.0.0.1.example.com/']) {
    const { code, stdout, stderr } = await probe(target);
    assert.notEqual(code, 0, target);
    assert.equal(stdout, '', target);
    assert.match(stderr, /Destination refusée/, target);
  }
});

test('la sonde rend le statut, le texte et la durée en une ligne', async () => {
  const { code, stdout } = await probe(`${url}/api/version`);
  assert.equal(code, 0);
  const answer = JSON.parse(stdout);
  assert.equal(answer.statut, 200);
  assert.match(answer.texte, /version/);
  assert.equal(typeof answer.ms, 'number');
});

test("la sonde nomme la cause d'une connexion refusée", async () => {
  const closed = createSimulator();
  const address = await closed.listen(await reservedPort());
  await closed.close();
  const answer = JSON.parse((await probe(`${address}/api/version`)).stdout);
  assert.equal(answer.statut, null);
  assert.equal(answer.erreur, 'ECONNREFUSED');
});

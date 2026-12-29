import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import { createServer } from 'node:http';
import { syncBuiltinESMExports } from 'node:module';
import { after, afterEach, before, mock, test } from 'node:test';
import { GATEWAY_JAR, argosClient, failureCode, postSummary, queueTime, readiness, startGateway, untilReady } from '../src/gateway.mjs';
import { leakedSecrets } from '../src/qualification.mjs';

const TOKEN = 'jeton-fictif-jeton-fictif-jeton-fictif';
const servers = [];
async function listen(handler) {
  const server = createServer(handler);
  servers.push(server);
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  return `http://127.0.0.1:${server.address().port}`;
}
/** Address of a port that has just been released: nothing listens there. */
async function closedAddress() {
  const url = await listen(() => {});
  await new Promise((resolve) => { servers.pop().close(resolve); });
  return url;
}
afterEach(() => { for (const server of servers.splice(0)) { server.closeAllConnections(); server.close(); } });

/** Stands for the gateway jar: it answers with its arguments and variables. */
const FAKE_GATEWAY = `require('node:http').createServer((request, response) => {
  response.end(JSON.stringify({ url: request.url, env: process.env }));
}).listen(Number(process.env.HEIMDALL_PORT), '127.0.0.1');`;
const { spawn, spawnSync } = childProcess;
let started;
before(() => {
  mock.method(childProcess, 'spawnSync', (file, args, options) => (args[0] === '-version'
    ? { stderr: 'openjdk version "21.0.1"' }
    : spawnSync(file, args, options)));
  mock.method(childProcess, 'spawn', (file, args, options) => {
    started = args;
    return spawn(process.execPath, ['-e', FAKE_GATEWAY], options);
  });
  syncBuiltinESMExports();
});
after(() => { mock.restoreAll(); syncBuiltinESMExports(); });

test('la passerelle démarre avec le jar, les options et les variables demandés', async () => {
  const port = Number(new URL(await closedAddress()).port);
  const gateway = await startGateway({
    id: 'test-passerelle', port, engine: 'http://127.0.0.1:11500', model: 'm', jvm: ['-Xmx256m'], env: argosClient(TOKEN),
  });
  try {
    assert.deepEqual(started, ['-Xmx256m', '-jar', GATEWAY_JAR]);
    const { env } = await (await fetch(gateway.url)).json();
    assert.equal(env.HEIMDALL_PORT, String(port));
    assert.equal(env.HEIMDALL_ENGINE_URL, 'http://127.0.0.1:11500');
    assert.equal(env.HEIMDALL_ENGINE_MODEL, 'm');
    assert.equal(env.HEIMDALL_CLIENTS_ARGOS_TOKEN, TOKEN);
    assert.equal(env.HEIMDALL_CLIENTS_ARGOS_OPERATIONS, 'summary');
  } finally {
    await gateway.stop();
  }
});

test('une passerelle ne vise jamais un moteur hors de la boucle locale', async () => {
  started = null;
  await assert.rejects(startGateway({ id: 'test-refus', port: 1, engine: 'http://192.168.1.4:11434', model: 'm' }), /boucle locale/);
  assert.equal(started, null);
});

test('une sonde en échec garde sa cause à côté du statut nul', async () => {
  assert.deepEqual(await readiness(await closedAddress()), { statut: null, erreur: 'ECONNREFUSED' });
  assert.deepEqual(await readiness(await listen((_, response) => response.writeHead(503).end())), { statut: 503 });
});

test("un délai dépassé rend un nom d'erreur, que le contrôle de fuite sait lire", async () => {
  const error = await postSummary(await listen(() => {}), { token: TOKEN, body: {}, timeoutMs: 20 }).catch((failure) => failure);
  assert.equal(failureCode(error), 'TimeoutError');
  assert.deepEqual(leakedSecrets([failureCode(error)], { jeton: TOKEN }), []);
});

test("l'attente rend la durée quand la passerelle devient prête", async () => {
  let calls = 0;
  const url = await listen((_, response) => { calls += 1; response.writeHead(calls < 3 ? 503 : 200).end(); });
  assert.ok(await untilReady(url, { timeoutMs: 5000, pollMs: 5 }) >= 0);
  assert.equal(calls, 3);
});

test("l'attente respecte le délai de son appelant et nomme la dernière cause", async () => {
  await assert.rejects(
    untilReady(await listen((_, response) => response.writeHead(503).end()), { timeoutMs: 40, pollMs: 5 }),
    /ne devient pas prête \(statut 503\)/,
  );
  await assert.rejects(untilReady(await closedAddress(), { timeoutMs: 40, pollMs: 5 }), /ECONNREFUSED/);
  await assert.rejects(untilReady('http://127.0.0.1:1', {}), /Délai et intervalle attendus/);
});

test("un résumé s'envoie avec ou sans jeton, et l'attente se lit dans la réponse", async () => {
  const seen = [];
  const url = await listen(async (request, response) => {
    let body = '';
    for await (const chunk of request) body += chunk;
    seen.push({ path: request.url, authorization: request.headers.authorization, type: request.headers['content-type'], body });
    response.writeHead(200, seen.length === 1 ? { 'server-timing': 'queue;dur=12.6, engine;dur=3' } : {}).end();
  });
  const first = await postSummary(url, { token: TOKEN, body: { text: 'a' }, timeoutMs: 5000 });
  const second = await postSummary(url, { raw: 'brut', type: 'text/plain', timeoutMs: 5000, path: '/api/chat' });
  assert.deepEqual([queueTime(first), queueTime(second)], [13, null]);
  assert.deepEqual(seen, [
    { path: '/v1/summaries', authorization: `Bearer ${TOKEN}`, type: 'application/json', body: '{"text":"a"}' },
    { path: '/api/chat', authorization: undefined, type: 'text/plain', body: 'brut' },
  ]);
});

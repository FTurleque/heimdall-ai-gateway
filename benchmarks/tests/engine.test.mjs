import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import { syncBuiltinESMExports } from 'node:module';
import { createServer } from 'node:net';
import { after, afterEach, before, beforeEach, mock, test } from 'node:test';
import { parameters } from '../src/config.mjs';
import { MINIMUM_FREE_BYTES, engineEnvironment, modelsDirectory, requireFreeMemory, startEngine } from '../src/engine.mjs';
import { portOpen } from '../src/processes.mjs';

/** Stands for `ollama serve`: it lists one model, and forgets it when it is unloaded. */
const FAKE_ENGINE = `
const [port] = process.env.OLLAMA_HOST.split(':').slice(-1);
let loaded = [{ name: 'chargé' }];
require('node:http').createServer((request, response) => {
  if (request.url === '/api/generate') loaded = [];
  const bodies = {
    '/api/tags': { models: JSON.parse(process.env.FAKE_MODELS) },
    '/api/ps': { models: loaded },
    '/api/version': { version: '0.0.0' },
  };
  response.end(JSON.stringify(bodies[request.url] ?? {}));
}).listen(Number(port), '127.0.0.1');
`;
const FAKE_FILE = 'ollama-de-test';
const { spawn, spawnSync } = childProcess;
let models;
let environment;

before(() => {
  mock.method(childProcess, 'spawnSync', (file, args, options) => (args[0] === 'ollama'
    ? { status: 0, stdout: `${FAKE_FILE}\n` }
    : spawnSync(file, args, options)));
  mock.method(childProcess, 'spawn', (file, args, options) => {
    // The sampler is replaced too: no system tool is needed.
    if (file !== FAKE_FILE) return spawn(process.execPath, ['-e', ''], options);
    assert.deepEqual(args, ['serve']);
    environment = options.env;
    return spawn(process.execPath, ['-e', FAKE_ENGINE], { ...options, env: { ...options.env, FAKE_MODELS: JSON.stringify(models) } });
  });
  syncBuiltinESMExports();
});
after(() => { mock.restoreAll(); syncBuiltinESMExports(); });

let engine;
let port;
beforeEach(async () => {
  const server = createServer();
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  ({ port } = server.address());
  await new Promise((resolve) => { server.close(resolve); });
  models = [{ name: parameters.modele, digest: 'empreinte-a' }];
});
afterEach(async () => { await engine?.stop(); engine = undefined; });

test('un modèle absent arrête le moteur démarré', async () => {
  models = [{ name: 'autre', digest: 'x' }];
  await assert.rejects(startEngine(undefined, port), new RegExp(`Modèle ${parameters.modele} absent du poste`));
  assert.equal(await portOpen(port), false);
});

test('une empreinte différente de celle du manifeste arrête le moteur démarré', async () => {
  await assert.rejects(startEngine('empreinte-b', port), /Empreinte du modèle différente/);
  assert.equal(await portOpen(port), false);
});

test('le moteur du banc écoute en boucle locale, cloud désactivé, et décharge son modèle', async () => {
  engine = await startEngine('empreinte-a', port);
  assert.equal(environment.OLLAMA_HOST, `127.0.0.1:${port}`);
  assert.equal(engine.url, `http://${environment.OLLAMA_HOST}`);
  const expected = {
    OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1', OLLAMA_NOPRUNE: '1',
    OLLAMA_CONTEXT_LENGTH: '8192', OLLAMA_KEEP_ALIVE: '30m',
  };
  for (const [name, value] of Object.entries(expected)) {
    assert.equal(environment[name], value, name);
    assert.equal(engine.environnement[name], value, name);
  }
  await engine.unload();
  assert.deepEqual((await (await fetch(`${engine.url}/api/ps`)).json()).models, []);
});

test('chaque variante ajoute ses variables à celles du banc', () => {
  assert.deepEqual(engineEnvironment(1), {
    OLLAMA_HOST: '127.0.0.1:1', OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1',
  });
  assert.equal(engineEnvironment(1, { OLLAMA_KEEP_ALIVE: '10m' }).OLLAMA_KEEP_ALIVE, '10m');
  const known = process.env.OLLAMA_MODELS;
  try {
    delete process.env.OLLAMA_MODELS;
    assert.deepEqual(modelsDirectory(), {});
    process.env.OLLAMA_MODELS = 'dossier';
    assert.deepEqual(modelsDirectory(), { OLLAMA_MODELS: 'dossier' });
  } finally {
    if (known === undefined) delete process.env.OLLAMA_MODELS;
    else process.env.OLLAMA_MODELS = known;
  }
});

test('une mémoire libre insuffisante arrête la campagne', () => {
  assert.throws(() => requireFreeMemory(MINIMUM_FREE_BYTES - 1), /Moins de 2 Gio/);
  requireFreeMemory(MINIMUM_FREE_BYTES);
});

import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import { syncBuiltinESMExports } from 'node:module';
import { after, afterEach, before, beforeEach, mock, test } from 'node:test';
import { parameters } from '../src/config.mjs';
import { startEngine } from '../src/engine.mjs';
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
let located;
let environment;

before(() => {
  mock.method(childProcess, 'spawnSync', (file, args, options) => (args[0] === 'ollama' ? { status: 0, stdout: `${located}\n` } : spawnSync(file, args, options)));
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
beforeEach(() => { located = FAKE_FILE; models = [{ name: parameters.modele, digest: 'empreinte-a' }]; });
afterEach(async () => { await engine?.stop(); engine = undefined; });

const portOf = (env) => Number(env.OLLAMA_HOST.split(':').at(-1));

test('un modèle absent arrête le moteur démarré', async () => {
  models = [{ name: 'autre', digest: 'x' }];
  await assert.rejects(startEngine(), new RegExp(`Modèle ${parameters.modele} absent du poste`));
  assert.equal(await portOpen(portOf(environment)), false);
});

test('une empreinte différente de celle du manifeste arrête le moteur démarré', async () => {
  await assert.rejects(startEngine('empreinte-b'), /Empreinte du modèle différente/);
  assert.equal(await portOpen(portOf(environment)), false);
});

test('le moteur du banc écoute en boucle locale, cloud désactivé, et décharge son modèle', async () => {
  engine = await startEngine('empreinte-a');
  assert.match(environment.OLLAMA_HOST, /^127\.0\.0\.1:/);
  assert.equal(engine.url, `http://${environment.OLLAMA_HOST}`);
  const expected = { OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1', OLLAMA_NOPRUNE: '1', OLLAMA_CONTEXT_LENGTH: '8192', OLLAMA_KEEP_ALIVE: '30m' };
  for (const [name, value] of Object.entries(expected)) {
    assert.equal(environment[name], value, name);
    assert.equal(engine.environnement[name], value, name);
  }
  await engine.unload();
  assert.deepEqual((await (await fetch(`${engine.url}/api/ps`)).json()).models, []);
});

test('un exécutable introuvable est signalé', async () => {
  located = '';
  await assert.rejects(startEngine(), /Ollama est introuvable/);
});

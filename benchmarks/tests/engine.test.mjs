import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import { readFileSync } from 'node:fs';
import { syncBuiltinESMExports } from 'node:module';
import { createServer } from 'node:net';
import os from 'node:os';
import { join } from 'node:path';
import { after, afterEach, before, beforeEach, mock, test } from 'node:test';
import { attempt } from '../src/bornes.mjs';
import { parameters } from '../src/config.mjs';
import { benchDir } from '../src/corpus.mjs';
import {
  MINIMUM_FREE_BYTES, engineEnvironment, engineState, holdsDigest, modelsDirectory, requireEngineState, requireFreeMemory, requireModel, startEngine, withEngine,
} from '../src/engine.mjs';
import { portOpen } from '../src/processes.mjs';
import { abandonedLoads } from '../src/reference.mjs';

/** Stands for `ollama serve`: it lists one model, and forgets it when it is unloaded. */
const FAKE_ENGINE = `
console.log('aborting load');
const [port] = process.env.OLLAMA_HOST.split(':').slice(-1);
let loaded = [{ name: 'chargé', size: 4, size_vram: 3, context_length: 8192 }];
require('node:http').createServer((request, response) => {
  if (request.url === '/api/generate') loaded = [];
  const bodies = {
    '/api/tags': { models: JSON.parse(process.env.FAKE_MODELS) },
    '/api/ps': { models: loaded },
    '/api/version': { version: '0.0.0' },
    '/api/status': { cloud: { disabled: true } },
  };
  response.end(JSON.stringify(bodies[request.url] ?? {}));
}).listen(Number(port), '127.0.0.1');
`;
const DIGEST = 'ab'.repeat(32);
const OTHER_DIGEST = 'cd'.repeat(32);
/** Declared values that name no digest: empty, too short, too long, or not in lower-case hexadecimal. */
const UNREADABLE = ['', 'a', 'ab'.repeat(5), `${DIGEST}ab`, 'AB'.repeat(6), 'xy'.repeat(6), `sha256:${DIGEST}`];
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
  mock.method(os, 'freemem', () => free);
  syncBuiltinESMExports();
});
after(() => { mock.restoreAll(); syncBuiltinESMExports(); });

/** Free memory of the workstation, as the bench reads it. */
let free = 2 * MINIMUM_FREE_BYTES;

let engine;
let port;
beforeEach(async () => {
  const server = createServer();
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  ({ port } = server.address());
  await new Promise((resolve) => { server.close(resolve); });
  models = [{ name: parameters.modele, digest: DIGEST }];
});
afterEach(async () => { free = 2 * MINIMUM_FREE_BYTES; await engine?.stop(); engine = undefined; });

test('un modèle absent arrête le moteur démarré', async () => {
  models = [{ name: 'autre', digest: OTHER_DIGEST }];
  await assert.rejects(startEngine(undefined, port), new RegExp(`Modèle ${parameters.modele} absent du poste`));
  assert.equal(await portOpen(port), false);
});

test('une empreinte différente de celle du manifeste arrête le moteur démarré', async () => {
  await assert.rejects(startEngine(OTHER_DIGEST, port), /Empreinte du modèle différente/);
  assert.equal(await portOpen(port), false);
});

test('une campagne sur le modèle gelé exige son condensé entier', async () => {
  for (const other of [DIGEST.slice(0, 12), '']) {
    await assert.rejects(startEngine(other, port), /Empreinte du modèle différente/);
    assert.equal(await portOpen(port), false);
  }
});

test('le moteur du banc écoute en boucle locale, cloud désactivé, et décharge son modèle', async () => {
  engine = await startEngine(DIGEST, port);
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

const cycle = (action, options = {}) => withEngine({ id: 'moteur-essai', port, models: [{ name: parameters.modele }], ...options }, action);

test('withEngine donne à son action l’adresse, la version et les modèles du moteur, puis l’arrête', async () => {
  const seen = await cycle(async ({ url, version, models: held }) => {
    assert.equal(await portOpen(port), true);
    return { url, version, digest: held[parameters.modele].digest };
  });
  assert.deepEqual(seen, { url: `http://127.0.0.1:${port}`, version: '0.0.0', digest: DIGEST });
  assert.deepEqual([environment.OLLAMA_NOPRUNE, environment.OLLAMA_NO_CLOUD, environment.OLLAMA_MAX_LOADED_MODELS], ['1', '1', '1']);
  assert.equal(await portOpen(port), false);
  await cycle(async () => {}, { variables: { OLLAMA_MAX_LOADED_MODELS: '3' } });
  assert.equal(environment.OLLAMA_MAX_LOADED_MODELS, '3');
});

test('withEngine ne donne que la sortie du lancement en cours : un chargement abandonné plus tôt n’y compte pas', async () => {
  const count = () => cycle(async ({ output }) => abandonedLoads(output()));
  assert.deepEqual([await count(), await count()], [1, 1]);
  assert.equal(abandonedLoads('chargement\n'), 0);
  assert.equal(abandonedLoads('aborting load\nautre ligne\naborting load\n'), 2);
});

test('un manifeste désigne son modèle par un condensé entier ou par ses premiers caractères', async () => {
  await cycle(async ({ url }) => {
    for (const declared of [DIGEST, DIGEST.slice(0, 12), undefined, null]) assert.equal((await requireModel(url, parameters.modele, declared)).digest, DIGEST);
    for (const other of [`${DIGEST.slice(0, 11)}0`, DIGEST.slice(1, 13), OTHER_DIGEST, ...UNREADABLE]) {
      await assert.rejects(requireModel(url, parameters.modele, other), /Empreinte du modèle différente/, `« ${other} »`);
    }
  });
  assert.equal(holdsDigest(DIGEST.slice(0, 63), DIGEST.slice(0, 12)), false, 'condensé du moteur incomplet');
});

test('withEngine arrête le moteur après une erreur de son action, qu’il rend telle quelle', async () => {
  await assert.rejects(cycle(async () => { throw new Error('série interrompue'); }), /^Error: série interrompue$/);
  assert.equal(await portOpen(port), false);
});

test('withEngine n’appelle pas son action sans le modèle attendu, ni sans mémoire libre', async () => {
  const never = mock.fn();
  await assert.rejects(cycle(never, { models: [{ name: 'autre' }] }), /Modèle autre absent du poste/);
  await assert.rejects(cycle(never, { models: [{ name: parameters.modele, digest: OTHER_DIGEST }] }), /Empreinte du modèle différente/);
  assert.equal(await portOpen(port), false);
  environment = undefined;
  free = MINIMUM_FREE_BYTES - 1;
  await assert.rejects(cycle(never), /Moins de 2 Gio/);
  assert.equal(environment, undefined, 'un moteur a démarré');
  assert.equal(never.mock.callCount(), 0);
});

test('l’état d’un moteur ne nomme que le modèle demandé ; un moteur injoignable donne le code de sa panne', async () => {
  await cycle(async ({ url }) => {
    assert.deepEqual(await engineState(url), { version: '0.0.0', cloud_desactive: true });
    assert.deepEqual(await engineState(url, 'chargé'), { version: '0.0.0', cloud_desactive: true, modele_en_vram: 0.75, contexte: 8192 });
    assert.deepEqual(await engineState(url, 'autre'), { version: '0.0.0', cloud_desactive: true, modele_en_vram: null, contexte: null });
  });
  assert.deepEqual(await engineState(`http://127.0.0.1:${port}`), { erreur: 'ECONNREFUSED' });
});

test('un essai qui publie l’état d’un moteur injoignable est indéterminé, avec le code de la panne', async () => {
  await cycle(async ({ url }) => assert.deepEqual(await requireEngineState(url, 'chargé'), await engineState(url, 'chargé')));
  assert.deepEqual(await attempt(async () => ({ etat: await requireEngineState(`http://127.0.0.1:${port}`), series: {} })), {
    resultat: 'indéterminé', cause: 'état du moteur illisible', code: 'ECONNREFUSED',
  });
  // Only the engine of the workstation, which no trial starts, publishes its failure as a state.
  for (const script of ['h32.mjs', 'h34.mjs', 'h39.mjs']) {
    const calls = readFileSync(join(benchDir, script), 'utf8').match(/\bengineState\([^)]*\)/g) ?? [];
    assert.deepEqual(calls, script === 'h32.mjs' ? ['engineState(NATIVE_ENGINE)'] : [], script);
  }
});

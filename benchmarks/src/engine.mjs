import { freemem } from 'node:os';
import { parameters, ports } from './config.mjs';
import { failureCode } from './gateway.mjs';
import { resolveExecutable, startProcess, startSampler } from './processes.mjs';

/** Below this free memory, no campaign starts or goes on. */
export const MINIMUM_FREE_BYTES = 2 * 1024 ** 3;

export function requireFreeMemory(free = freemem()) {
  if (free < MINIMUM_FREE_BYTES) throw new Error('Moins de 2 Gio de mémoire libre : arrêt');
}

/** Variables of every engine of the bench: loopback, cloud disabled, one model and one request at a time. */
export const engineEnvironment = (port, variables = {}) => ({
  OLLAMA_HOST: `127.0.0.1:${port}`, OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1', ...variables,
});

/** Every personal model directory keeps working: only an explicit OLLAMA_MODELS is forwarded. */
export const modelsDirectory = () => (process.env.OLLAMA_MODELS ? { OLLAMA_MODELS: process.env.OLLAMA_MODELS } : {});

/** Starts an Ollama process owned by the bench. It reads the weights already present and downloads nothing. */
export async function startEngineProcess({ id, port, variables }) {
  const file = resolveExecutable('ollama');
  if (!file) throw new Error('Ollama est introuvable dans le PATH');
  return startProcess({ id, file, args: ['serve'], port, ready: '/api/version', env: engineEnvironment(port, variables) });
}

/** Forms of a digest the gateway accepts (PID-02): whole, or its first characters when a manifest declares it. */
export const WHOLE_DIGEST = /^[0-9a-f]{64}$/;
export const DECLARED_DIGEST = /^[0-9a-f]{12,64}$/;
const OTHER_DIGEST = 'Empreinte du modèle différente de celle du manifeste';

/** Whether the whole digest of an engine starts with the declared one. A digest of another form, on either side, matches none. */
export const holdsDigest = (digest, declared) => WHOLE_DIGEST.test(digest) && DECLARED_DIGEST.test(declared) && digest.startsWith(declared);

/**
 * The entry of a model the engine holds.
 *
 * @param expectedDigest whole or by its first characters; only undefined or null leaves the digest unchecked
 * @throws when the model is absent, or when its digest is not the expected one
 */
export async function requireModel(url, name, expectedDigest) {
  const { models } = await (await fetch(`${url}/api/tags`)).json();
  const model = models.find((item) => item.name === name);
  if (!model) throw new Error(`Modèle ${name} absent du poste`);
  if (expectedDigest !== undefined && expectedDigest !== null && !holdsDigest(model.digest, expectedDigest)) throw new Error(OTHER_DIGEST);
  return model;
}

/**
 * Runs `action` on an Ollama the bench starts, cloud disabled, on the weights already present, then stops it, even after an
 * error. Nothing starts without enough free memory, and `action` is not called when a model is missing.
 *
 * @param options.variables added to those of the bench, which they may replace
 * @param options.models models the engine must hold: the name of each, and its digest when one is expected
 * @param action receives the `url` and the `version` of the engine, its `models` by name, and `output`, which reads what this run wrote
 * @returns what `action` returns
 */
export async function withEngine({ id, port = ports.moteur, variables = {}, models = [] }, action) {
  requireFreeMemory();
  const engine = await startEngineProcess({ id, port, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory(), ...variables } });
  try {
    const held = {};
    for (const { name, digest } of models) held[name] = await requireModel(engine.url, name, digest);
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    return await action({ url: engine.url, output: engine.output, version, models: held });
  } finally {
    await engine.stop();
  }
}

/**
 * What an engine states about itself: its version and whether its cloud is disabled, then how it loaded `model` when one is
 * named. It never names another model. An engine that does not answer gives the code of the failure instead.
 */
export async function engineState(url, model) {
  try {
    const read = async (path) => (await fetch(url + path, { signal: AbortSignal.timeout(5000) })).json();
    const [{ version }, status] = [await read('/api/version'), await read('/api/status')];
    const state = { version, cloud_desactive: status.cloud?.disabled === true };
    if (model === undefined) return state;
    const loaded = (await read('/api/ps')).models.find(({ name }) => name === model);
    return {
      ...state, modele_en_vram: loaded ? Number((loaded.size_vram / loaded.size).toFixed(2)) : null, contexte: loaded?.context_length ?? null,
    };
  } catch (error) {
    return { erreur: failureCode(error) };
  }
}

/** The same state for a trial that publishes it as a fact: an engine that does not answer fails, with the code of the failure. */
export async function requireEngineState(url, model) {
  const state = await engineState(url, model);
  if (state.erreur) throw new Error('État du moteur illisible', { cause: { code: state.erreur } });
  return state;
}

/** Variables of the M0 and M1 campaigns. */
const CAMPAIGN_VARIABLES = { OLLAMA_NOPRUNE: '1', OLLAMA_CONTEXT_LENGTH: String(parameters.contexte_jetons), OLLAMA_KEEP_ALIVE: '30m' };

/** Starts the sampled engine of the M0 and M1 campaigns, on the frozen model: its digest is the frozen one, whole. */
export async function startEngine(expectedDigest, port = ports.moteur) {
  const engine = await startEngineProcess({ id: 'moteur-ollama', port, variables: { ...CAMPAIGN_VARIABLES, ...modelsDirectory() } });
  const sampler = startSampler(engine.pid);
  const stop = async () => { sampler.stop(); await engine.stop(); };
  try {
    const { digest } = await requireModel(engine.url, parameters.modele);
    if (expectedDigest !== undefined && digest !== expectedDigest) throw new Error(OTHER_DIGEST);
  } catch (error) {
    await stop();
    throw error;
  }
  return {
    url: engine.url, logFile: engine.logFile, sampler, stop, environnement: engineEnvironment(port, CAMPAIGN_VARIABLES),
    unload: async () => {
      await (await fetch(`${engine.url}/api/generate`, {
        method: 'POST', body: JSON.stringify({ model: parameters.modele, keep_alive: 0 }),
      })).arrayBuffer();
      for (let i = 0; i < 100; i += 1) {
        const { models: loaded } = await (await fetch(`${engine.url}/api/ps`)).json();
        if (loaded.length === 0) return;
        await new Promise((resolve) => { setTimeout(resolve, 100); });
      }
      throw new Error('Le modèle reste chargé');
    },
  };
}

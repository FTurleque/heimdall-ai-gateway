import { freemem } from 'node:os';
import { parameters, ports } from './config.mjs';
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

/** The entry of a model the engine holds; fails when it is absent, or differs from the expected digest. */
export async function requireModel(url, name, expectedDigest) {
  const { models } = await (await fetch(`${url}/api/tags`)).json();
  const model = models.find((item) => item.name === name);
  if (!model) throw new Error(`Modèle ${name} absent du poste`);
  if (expectedDigest && model.digest !== expectedDigest) throw new Error('Empreinte du modèle différente de celle du manifeste');
  return model;
}

/** Variables of the M0 and M1 campaigns. */
const CAMPAIGN_VARIABLES = { OLLAMA_NOPRUNE: '1', OLLAMA_CONTEXT_LENGTH: String(parameters.contexte_jetons), OLLAMA_KEEP_ALIVE: '30m' };

/** Starts the sampled engine of the M0 and M1 campaigns, on the frozen model. */
export async function startEngine(expectedDigest, port = ports.moteur) {
  const engine = await startEngineProcess({ id: 'moteur-ollama', port, variables: { ...CAMPAIGN_VARIABLES, ...modelsDirectory() } });
  const sampler = startSampler(engine.pid);
  const stop = async () => { sampler.stop(); await engine.stop(); };
  try {
    await requireModel(engine.url, parameters.modele, expectedDigest);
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

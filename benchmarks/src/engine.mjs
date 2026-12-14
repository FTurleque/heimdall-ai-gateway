import { spawnSync } from 'node:child_process';
import { parameters, ports, windows } from './config.mjs';
import { startProcess, startSampler } from './processes.mjs';

const ENGINE_ENVIRONMENT = {
  OLLAMA_HOST: `127.0.0.1:${ports.moteur}`, OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1',
  OLLAMA_NOPRUNE: '1', OLLAMA_CONTEXT_LENGTH: String(parameters.contexte_jetons), OLLAMA_KEEP_ALIVE: '30m',
};

const locate = (name) => spawnSync(windows ? 'where.exe' : 'which', [name], { encoding: 'utf8' }).stdout.split(/\r?\n/)[0].trim();

/** Starts an Ollama instance owned by the bench. It reads the weights already present and downloads nothing. */
export async function startEngine(expectedDigest) {
  const file = locate('ollama');
  if (!file) throw new Error('Ollama est introuvable dans le PATH');
  // Every personal model directory keeps working: only an explicit OLLAMA_MODELS is forwarded.
  const models = process.env.OLLAMA_MODELS ? { OLLAMA_MODELS: process.env.OLLAMA_MODELS } : {};
  const engine = await startProcess({ id: 'moteur-ollama', file, args: ['serve'], env: { ...ENGINE_ENVIRONMENT, ...models }, port: ports.moteur, ready: '/api/version' });
  const sampler = startSampler(engine.pid);
  const stop = async () => { sampler.stop(); await engine.stop(); };
  try {
    const { models: local } = await (await fetch(`${engine.url}/api/tags`)).json();
    const model = local.find((item) => item.name === parameters.modele);
    if (!model) throw new Error(`Modèle ${parameters.modele} absent du poste`);
    if (expectedDigest && model.digest !== expectedDigest) throw new Error('Empreinte du modèle différente de celle du manifeste');
  } catch (error) {
    await stop();
    throw error;
  }
  return {
    url: engine.url, logFile: engine.logFile, sampler, stop, environnement: ENGINE_ENVIRONMENT,
    unload: async () => {
      await (await fetch(`${engine.url}/api/generate`, { method: 'POST', body: JSON.stringify({ model: parameters.modele, keep_alive: 0 }) })).arrayBuffer();
      for (let i = 0; i < 100; i += 1) {
        const { models: loaded } = await (await fetch(`${engine.url}/api/ps`)).json();
        if (loaded.length === 0) return;
        await new Promise((resolve) => { setTimeout(resolve, 100); });
      }
      throw new Error('Le modèle reste chargé');
    },
  };
}

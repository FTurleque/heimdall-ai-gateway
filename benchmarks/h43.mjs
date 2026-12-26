// Tokens of an instruction as the engine counts them (H-43).
//
//   node benchmarks/h43.mjs comptes <manifest>   an Ollama started by the bench, cloud disabled: the count of one text on an
//                                                instruction already in cache or not, and on one longer than the context
//
// The result files hold codes, durations and counts only: no request, instruction nor output. The trial downloads nothing
// and reads the model directory that OLLAMA_MODELS names.
import { mkdirSync, readFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { declaredTokens, textOf, undetermined } from './src/bornes.mjs';
import { ports, repoDir } from './src/config.mjs';
import { benchDir } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { embeddedProfile } from './src/pieges.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { writeAtomically } from './src/store.mjs';

const OUTPUT = (name) => join(repoDir, 'docs/benchmarks/h43', `${name}.json`);
/** Fixed text of a measure. */
const PROBE = 'Ok';
const TIMEOUT_MS = 600_000;
/** The engine raises a smaller context to 2,048 tokens: only an instruction longer than that can exceed one. */
const SHORT_CONTEXTS = [2_048, 4_096];
/** Synthetic instructions, in code points, below the shortest context, between both and above the longest. */
const INSTRUCTIONS = [5_000, 15_000, 40_000];

const post = async (url, body) => {
  const response = await fetch(url, { method: 'POST', signal: AbortSignal.timeout(TIMEOUT_MS), body: JSON.stringify(body) });
  return { statut: response.status, corps: await response.json() };
};

/** Context the engine really loaded the model with, null when it holds none. */
async function loadedContext(engine, model) {
  const { models } = await (await fetch(`${engine}/api/ps`)).json();
  return models.find(({ name }) => name === model)?.context_length ?? null;
}

/** One request to the engine: its status, the tokens it counts and why it stopped. */
async function count(engine, model, text, { options, system, truncate } = {}) {
  const startedAt = performance.now();
  const { statut, corps } = await post(`${engine}/api/chat`, {
    model, stream: false, keep_alive: 300, ...(options ? { options } : {}), ...(truncate === undefined ? {} : { truncate }),
    messages: [...(system ? [{ role: 'system', content: system }] : []), { role: 'user', content: text }],
  });
  return { statut, jetons_demande: corps.prompt_eval_count ?? null, jetons: corps.eval_count ?? null, arret: corps.done_reason ?? null, ms: Math.round(performance.now() - startedAt) };
}

async function counts(manifest) {
  const published = readFileSync(manifest, 'utf8');
  const { modele: model, condense_declare: declared } = embeddedProfile(published);
  const corpus = JSON.parse(readFileSync(join(benchDir, 'corpus', 'raisonnement.json'), 'utf8'));
  requireFreeMemory();
  const engine = await startEngineProcess({ id: 'h43-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  try {
    const { digest } = await requireModel(engine.url, model);
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    const { corps: { system = '' } } = await post(`${engine.url}/api/show`, { model });
    const result = {
      moteur: { nom: 'Ollama', version },
      modele: { nom: model, empreinte: digest, runtime_declare: declared === null ? null : digest.startsWith(declared) },
      jetons: { ...declaredTokens(published), instruction_octets: Buffer.byteLength(system.trim()) },
      cache: [], contexte_court: [], refus_de_tronquer: [],
    };
    // One output token is enough to read the count; the last request is the one of the gateway, without any option.
    const short = { num_predict: 1 };
    const [first, second] = corpus.demandes;
    for (const [cas, text, options] of [
      ['sonde, modèle chargé par elle', PROBE, short], ['sonde, instruction en cache', PROBE, short],
      ['autre texte', first.texte, short], ['sonde après un autre texte', PROBE, short],
      ['second texte', second.texte, short], ['second texte répété', second.texte, short],
      ['sonde sans option', PROBE, undefined],
    ]) {
      result.cache.push({ cas, octets: Buffer.byteLength(text), ...await count(engine.url, model, text, { options }) });
      console.log(JSON.stringify(result.cache.at(-1)));
    }
    // `truncate: false` asks the engine to refuse a request longer than the context, which it otherwise shortens.
    result.refus_de_tronquer.push({ cas: 'instruction du profil', contexte_charge: await loadedContext(engine.url, model), ...await count(engine.url, model, PROBE, { truncate: false }) });
    console.log(JSON.stringify(result.refus_de_tronquer.at(-1)));
    // A `system` message stands for the instruction of the runtime, which it replaces: same place in the template of the model.
    for (const contexte of SHORT_CONTEXTS) {
      for (const longueur of INSTRUCTIONS) {
        for (const [series, truncate] of [[result.contexte_court, undefined], [result.refus_de_tronquer, false]]) {
          const measured = await count(engine.url, model, PROBE, { options: { ...short, num_ctx: contexte }, system: textOf(longueur), truncate });
          series.push({ contexte_demande: contexte, contexte_charge: await loadedContext(engine.url, model), instruction_octets: longueur, ...measured });
          console.log(JSON.stringify(series.at(-1)));
        }
      }
    }
    return result;
  } finally {
    await engine.stop();
  }
}

/** A trial that cannot run is published undetermined. The full message only reaches the console. */
async function attempt(measure) {
  try {
    return await measure();
  } catch (error) {
    console.error(error.message);
    return undetermined(error);
  }
}

async function main() {
  const [mode, manifest, ...rest] = process.argv.slice(2);
  if (mode !== 'comptes' || !manifest || rest.length) throw new Error('Usage : node benchmarks/h43.mjs comptes <manifeste>');
  const result = {
    date: new Date().toISOString(), commande: `node benchmarks/h43.mjs ${mode} <manifeste>`, node: process.version,
    ...await attempt(() => counts(resolve(manifest))),
  };
  requireAnonymous(JSON.stringify(result));
  const output = OUTPUT(mode);
  mkdirSync(dirname(output), { recursive: true });
  writeAtomically(output, result);
}

await main();

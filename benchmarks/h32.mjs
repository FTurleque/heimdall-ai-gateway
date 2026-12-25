// Generations through the gateway (H-32): served, refused and failed requests, on the simulated engine then on Ollama.
//
//   node benchmarks/h32.mjs          simulated engine
//   node benchmarks/h32.mjs reel     Ollama of the workstation, then an Ollama started by the bench, cloud disabled
//
// The result files hold outcomes, counters and durations only. Tokens are fictitious, texts come from the synthetic
// corpus, and no instruction nor output is kept. The real series downloads nothing: it reads the weights already there.
import { mkdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { parameters, ports, repoDir } from './src/config.mjs';
import { benchDir, loadCorpus, sha256 } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { describeGenerations, generation, unexpectedGenerations } from './src/generation.mjs';
import { failureCode, startGateway, untilReady } from './src/gateway.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

const PORT = 18087;
const NATIVE_ENGINE = 'http://127.0.0.1:11434';
const TOKENS = { argos: 'jeton-fictif-h32-argos', jarvis: 'jeton-fictif-h32-jarvis', minos: 'jeton-fictif-h32-minos' };
const ENGINE_MS = 200;
const SIMULATED = 30;
const FAILURES = 5;
const NATIVE_PROBES = 3;
const OUTPUT = (name) => join(repoDir, 'docs/benchmarks/h32', `generations-${name}.json`);

const prompt = (name) => readFileSync(join(benchDir, 'prompts', `${name}.txt`), 'utf8').trim();
const INSTRUCTIONS = { texte: prompt('generation-texte-v1'), objet: prompt('generation-objet-v1') };
const SCHEMA = {
  type: 'object', required: ['resume', 'nombres'],
  properties: { resume: { type: 'string' }, nombres: { type: 'array', items: { type: 'integer' } } },
};

/** Usages of the simulated campaign: two models and two output bounds for one application, a third model for another. */
const SIMULATED_ROUTES = {
  libre: { alias: 'argos', modele: 'simulateur-libre', sortie_max: 400, sortie: 'texte' },
  structure: { alias: 'argos', modele: 'simulateur-structure', sortie_max: 300, sortie: 'objet' },
  approfondir: { alias: 'jarvis', modele: 'simulateur-approfondir', sortie_max: 512, sortie: 'texte' },
};

const client = (alias, operations) => ({
  [`HEIMDALL_CLIENTS_${alias.toUpperCase()}_TOKEN`]: TOKENS[alias], [`HEIMDALL_CLIENTS_${alias.toUpperCase()}_OPERATIONS`]: operations,
});
const route = (alias, usage, { modele, sortie_max: output, contexte }) => {
  const prefix = `HEIMDALL_CLIENTS_${alias.toUpperCase()}_GENERATION_${usage.toUpperCase()}`;
  return { [`${prefix}_MODEL`]: modele, [`${prefix}_OUTPUT_TOKENS`]: String(output), ...(contexte ? { [`${prefix}_CONTEXT_TOKENS`]: String(contexte) } : {}) };
};

const body = (usage, kind, text) => ({
  usage, instruction: INSTRUCTIONS[kind], text, ...(kind === 'objet' ? { responseSchema: SCHEMA } : {}),
});

async function series(url, { alias, usage, kind, texts }) {
  const results = [];
  for (const text of texts) results.push(await generation(url, { token: TOKENS[alias], body: body(usage, kind, text) }));
  return results;
}

async function simulated(corpus) {
  const simulator = createSimulator({ delayMs: ENGINE_MS, model: parameters.modele_simule });
  const engine = await simulator.listen();
  const gateway = await startGateway({
    id: 'h32-simule', port: PORT, engine, model: parameters.modele_simule,
    env: {
      ...client('argos', 'summary,generation'), ...client('jarvis', 'generation'), ...client('minos', 'vectors'),
      ...Object.entries(SIMULATED_ROUTES).reduce((all, [usage, settings]) => ({ ...all, ...route(settings.alias, usage, settings) }), {}),
      ...route('argos', 'etroit', { modele: 'simulateur-libre', sortie_max: 100, contexte: 1000 }),
    },
  });
  try {
    await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 100 });
    const texts = Array.from({ length: SIMULATED }, (_, index) => corpus.articles[index % corpus.articles.length].texte);
    const served = {};
    for (const [usage, { alias, modele, sortie_max: output, sortie }] of Object.entries(SIMULATED_ROUTES)) {
      simulator.configure({ delayMs: ENGINE_MS });
      const results = await series(gateway.url, { alias, usage, kind: sortie, texts });
      served[usage] = {
        application: alias, attendu: { modele, sortie_max: output, sortie }, mesure: describeGenerations(results),
        recu: simulator.stats().empreintes.map(({ modele: model, sortie_max: bound, instructions, flux, schema }) => ({
          modele: model, sortie_max: bound, instructions, flux, schema,
        })),
      };
    }
    const [short] = texts;
    const refusals = {
      jeton_inconnu: ['UNAUTHENTICATED', 'inconnu', body('libre', 'texte', short)],
      application_sans_droit: ['FORBIDDEN', TOKENS.minos, body('libre', 'texte', short)],
      usage_d_une_autre_application: ['FORBIDDEN', TOKENS.jarvis, body('structure', 'objet', short)],
      usage_inexistant: ['FORBIDDEN', TOKENS.jarvis, body('inexistant', 'texte', short)],
      consigne_absente: ['INVALID_INPUT', TOKENS.argos, { usage: 'libre', text: short }],
      modele_impose: ['INVALID_INPUT', TOKENS.argos, { ...body('libre', 'texte', short), model: 'autre' }],
      au_dela_de_la_borne: ['INVALID_INPUT', TOKENS.argos, body('libre', 'texte', 'a'.repeat(12_001 - [...INSTRUCTIONS.texte].length))],
      hors_contexte: ['CONTEXT_LIMIT', TOKENS.argos, body('etroit', 'texte', corpus.articles.find(({ taille }) => taille === 2000).texte)],
    };
    const refused = {};
    for (const [name, [expected, token, request]] of Object.entries(refusals)) {
      simulator.configure({ delayMs: ENGINE_MS });
      const { issue, statut } = await generation(gateway.url, { token, body: request });
      refused[name] = { attendu: expected, issue, statut, inferences: simulator.stats().recus };
    }
    const failures = {};
    for (const [name, [expected, changes]] of Object.entries({
      sortie_coupee: ['BAD_RESPONSE', { arret: 'length' }], moteur_en_erreur: ['UNAVAILABLE', { mode: 'erreur' }],
    })) {
      simulator.configure({ delayMs: ENGINE_MS, mode: 'ok', arret: 'stop', ...changes });
      const results = await series(gateway.url, { alias: 'argos', usage: 'libre', kind: 'texte', texts: texts.slice(0, FAILURES) });
      failures[name] = { attendu: expected, mesure: describeGenerations(results), inferences: simulator.stats().recus };
    }
    const result = { moteur: 'simulé', moteur_ms: ENGINE_MS, series: served, refus: refused, pannes: failures };
    result.ecarts = unexpectedGenerations(result);
    // The calls the engine received are compared above; the file keeps their count only.
    for (const entry of Object.values(result.series)) entry.recu = entry.recu.length;
    return result;
  } finally {
    await gateway.stop();
    await simulator.close();
  }
}

/** What an engine states about itself: its version and whether its cloud is disabled. Never a model list. */
async function engineState(url) {
  try {
    const read = async (path) => (await fetch(url + path, { signal: AbortSignal.timeout(5000) })).json();
    const [{ version }, status] = [await read('/api/version'), await read('/api/status')];
    return { version, cloud_desactive: status.cloud?.disabled === true };
  } catch (error) {
    return { erreur: failureCode(error) };
  }
}

/** Gateway whose summary model and generation usages all call the frozen model: one model stays loaded. */
const realGateway = (id, engine) => startGateway({
  id, port: PORT, engine, model: parameters.modele,
  env: {
    ...client('argos', 'summary,generation'),
    ...route('argos', 'libre', { modele: parameters.modele, sortie_max: parameters.sortie_jetons }),
    ...route('argos', 'structure', { modele: parameters.modele, sortie_max: parameters.sortie_jetons }),
  },
});

/** The engine of the workstation, as it runs: a gateway refuses an engine whose cloud is not disabled. */
async function nativeEngine(corpus) {
  const state = await engineState(NATIVE_ENGINE);
  if (state.erreur) return { etat: state, resultat: 'indéterminé', cause: 'moteur du poste injoignable' };
  const gateway = await realGateway('h32-natif', NATIVE_ENGINE);
  try {
    const texts = corpus.articles.slice(0, NATIVE_PROBES).map(({ texte }) => texte);
    const results = await series(gateway.url, { alias: 'argos', usage: 'libre', kind: 'texte', texts });
    return { etat: state, mesure: describeGenerations(results) };
  } finally {
    await gateway.stop();
  }
}

/** An Ollama the bench starts on its own port, cloud disabled, on the weights already present. */
async function ownEngine(corpus) {
  requireFreeMemory();
  const engine = await startEngineProcess({ id: 'h32-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  try {
    const { digest } = await requireModel(engine.url, parameters.modele);
    const gateway = await realGateway('h32-reel', engine.url);
    try {
      const pret_ms = await untilReady(gateway.url, { timeoutMs: 300_000, pollMs: 500 });
      const texts = corpus.articles.map(({ texte }) => texte);
      const mesures = {};
      for (const [usage, kind] of [['libre', 'texte'], ['structure', 'objet']]) {
        requireFreeMemory();
        mesures[usage] = { sortie_attendue: kind, ...describeGenerations(await series(gateway.url, { alias: 'argos', usage, kind, texts })) };
      }
      return { etat: await engineState(engine.url), modele: parameters.modele, modele_empreinte: digest, pret_ms, series: mesures };
    } finally {
      await gateway.stop();
    }
  } finally {
    await engine.stop();
  }
}

/** Runs one part of the real campaign; a part that cannot run is published undetermined, with its cause. */
async function attempt(measure) {
  try {
    return await measure();
  } catch (error) {
    return { resultat: 'indéterminé', cause: error.message };
  }
}

async function main() {
  const real = process.argv[2] === 'reel';
  if (process.argv[2] !== undefined && !real) throw new Error('Usage : node benchmarks/h32.mjs [reel]');
  const corpus = loadCorpus();
  const head = {
    date: new Date().toISOString(), commande: `node benchmarks/h32.mjs${real ? ' reel' : ''}`, node: process.version,
    corpus: { id: corpus.id, empreinte: corpus.empreintes.corpus },
    consignes: Object.fromEntries(Object.entries(INSTRUCTIONS).map(([name, text]) => [name, { points_de_code: [...text].length, empreinte: sha256(text) }])),
    schema_empreinte: sha256(JSON.stringify(SCHEMA)),
  };
  const result = real
    ? {
      ...head, moteur: 'réel', contexte_jetons: 16_384, sortie_jetons: parameters.sortie_jetons,
      moteur_du_poste: await attempt(() => nativeEngine(corpus)), moteur_du_banc: await attempt(() => ownEngine(corpus)),
      qualite_des_sorties: 'indéterminé', second_modele: 'indéterminé',
    }
    : { ...head, ...await simulated(corpus), moteur_reel: 'voir generations-reel.json' };
  const output = OUTPUT(real ? 'reel' : 'simule');
  mkdirSync(dirname(output), { recursive: true });
  writeAtomically(output, result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts?.length) throw new Error(`Mesures inattendues : ${result.ecarts.join(', ')}`);
}

await main();

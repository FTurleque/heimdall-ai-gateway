// Conversations answered as events (H-34): time to the first fragment and total time, alone then under a mixed load,
// on the simulated engine then on Ollama.
//
//   node benchmarks/h34.mjs          simulated engine
//   node benchmarks/h34.mjs reel     an Ollama started by the bench, cloud disabled, on the weights already present
//
// The result files hold outcomes, counters and durations only. Tokens are fictitious, texts come from the synthetic
// corpus, and no instruction, message nor fragment is kept. The real series downloads nothing.
import { mkdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parameters, ports, repoDir } from './src/config.mjs';
import { benchDir, loadCorpus, sha256 } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { describeStreams, streamedGeneration, unexpectedStreams } from './src/flux.mjs';
import { describeGenerations, generation } from './src/generation.mjs';
import { startGateway, untilReady } from './src/gateway.mjs';
import { describe, outcome, saturate } from './src/isolation.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

const PORT = 18088;
const TOKENS = { argos: 'jeton-fictif-h34-argos', jarvis: 'jeton-fictif-h34-jarvis' };
const USAGE = 'dialogue';
const ENGINE_MS = 200;
const FRAGMENT_MS = 20;
const SIMULATED = 30;
const FAILURES = 5;
/** One active, four waiting and three refused. */
const PARALLEL = 8;
const PAUSE_MS = 50;
/** Pause of the engine between two fragments while a client leaves: the stream would last far longer than the check. */
const SLOW_FRAGMENT_MS = 1_500;
/** A request that follows a departure waits less than this for its turn when the slot was given back. */
const FREED_WITHIN_MS = 1_000;
/** Shipped deadline of a request (ARCH-008). */
const DEADLINE_MS = 30_000;
const OUTPUT = (name) => join(repoDir, 'docs/benchmarks/h34', `flux-${name}.json`);

const INSTRUCTION = readFileSync(join(benchDir, 'prompts', 'generation-texte-v1.txt'), 'utf8').trim();
const EARLIER_ANSWER = 'Le texte annonce une ouverture et ses conditions.';
const FOLLOW_UP = 'Reprends ce texte en deux phrases.';
const SCHEMA = { type: 'object', required: ['resume'], properties: { resume: { type: 'string' } } };

/** A conversation of three turns on one article of the synthetic corpus. */
const conversation = (text) => ({
  usage: USAGE, instruction: INSTRUCTION,
  messages: [{ role: 'user', content: text }, { role: 'assistant', content: EARLIER_ANSWER }, { role: 'user', content: FOLLOW_UP }],
});

const gatewayEnvironment = (model) => ({
  HEIMDALL_CLIENTS_ARGOS_TOKEN: TOKENS.argos, HEIMDALL_CLIENTS_ARGOS_OPERATIONS: 'summary',
  HEIMDALL_CLIENTS_JARVIS_TOKEN: TOKENS.jarvis, HEIMDALL_CLIENTS_JARVIS_OPERATIONS: 'generation',
  HEIMDALL_CLIENTS_JARVIS_GENERATION_DIALOGUE_MODEL: model,
  HEIMDALL_CLIENTS_JARVIS_GENERATION_DIALOGUE_OUTPUT_TOKENS: String(parameters.sortie_jetons),
});

const stream = (url, text, options = {}) => streamedGeneration(url, { token: TOKENS.jarvis, body: conversation(text), ...options });
const whole = (url, text) => generation(url, { token: TOKENS.jarvis, body: conversation(text) });
const summary = (url) => () => outcome(url, { path: '/v1/summaries', token: TOKENS.argos, body: { text: 'Le dossier contient trois faits.' } });

async function each(texts, send) {
  const results = [];
  for (const text of texts) results.push(await send(text));
  return results;
}

/** Streams asked while another application keeps its queue full. */
async function mixedLoad(url, texts, settleMs) {
  const load = saturate(summary(url), { parallel: PARALLEL, pauseMs: PAUSE_MS });
  // The queue of the saturating application is full before the first stream comes.
  await sleep(settleMs);
  const streams = await each(texts, (text) => stream(url, text));
  return { flux: describeStreams(streams), saturante: { connexions: PARALLEL, ...describe(await load.stop()) } };
}

/** A client that leaves after its first fragment, then the wait of the request that follows. */
async function departure(url, text) {
  const left = await stream(url, text, { leaveAfter: 1 });
  const next = await whole(url, text);
  return {
    issue: left.issue, fragments: left.fragments, attente_max_ms: FREED_WITHIN_MS,
    suivante: { issue: next.issue, attente_ms: next.attente_ms },
  };
}

/** Requests for events the gateway refuses before any inference: an ordinary answer each. */
const refusals = (text) => ({
  schema: { ...conversation(text), responseSchema: SCHEMA },
  texte_et_conversation: { ...conversation(text), text },
  message_systeme: { ...conversation(text), messages: [{ role: 'system', content: FOLLOW_UP }, { role: 'user', content: text }] },
  fin_par_l_assistant: { ...conversation(text), messages: [{ role: 'user', content: text }, { role: 'assistant', content: EARLIER_ANSWER }] },
});

async function simulatedRefusals(simulator, url, text) {
  const refused = {};
  for (const [name, body] of Object.entries(refusals(text))) {
    simulator.configure({ delayMs: ENGINE_MS });
    const { issue, statut, flux } = await streamedGeneration(url, { token: TOKENS.jarvis, body });
    refused[name] = { attendu: 'INVALID_INPUT', issue, statut, flux, inferences: simulator.stats().recus };
  }
  return refused;
}

async function simulatedFailures(simulator, url, texts) {
  const failures = {};
  for (const [name, [expected, changes]] of Object.entries({
    coupee_a_la_borne: ['BAD_RESPONSE', { arret: 'length' }], connexion_coupee: ['UNAVAILABLE', { coupe_apres: 2 }],
  })) {
    simulator.configure({ delayMs: ENGINE_MS, fragmentMs: FRAGMENT_MS, arret: 'stop', coupe_apres: 0, ...changes });
    const results = await each(texts, (text) => stream(url, text));
    failures[name] = { attendu: expected, mesure: describeStreams(results), inferences: simulator.stats().recus };
  }
  return failures;
}

async function simulated(corpus) {
  const simulator = createSimulator({ delayMs: ENGINE_MS, model: parameters.modele_simule });
  const engine = await simulator.listen();
  const gateway = await startGateway({
    id: 'h34-simule', port: PORT, engine, model: parameters.modele_simule, env: gatewayEnvironment('simulateur-dialogue'),
  });
  try {
    await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 100 });
    const texts = Array.from({ length: SIMULATED }, (_, index) => corpus.articles[index % corpus.articles.length].texte);
    simulator.configure({ delayMs: ENGINE_MS, fragmentMs: FRAGMENT_MS });
    const alone = await each(texts, (text) => stream(gateway.url, text));
    const received = simulator.stats().empreintes.map(({ flux, instructions, schema }) => ({ flux, instructions, schema }));
    const entire = describeGenerations(await each(texts, (text) => whole(gateway.url, text)));
    simulator.configure({ delayMs: ENGINE_MS, fragmentMs: FRAGMENT_MS });
    const mixed = await mixedLoad(gateway.url, texts, 2 * ENGINE_MS);
    const busiest = simulator.stats().en_cours_max;
    const refused = await simulatedRefusals(simulator, gateway.url, texts[0]);
    const failures = await simulatedFailures(simulator, gateway.url, texts.slice(0, FAILURES));
    simulator.configure({ delayMs: ENGINE_MS, fragmentMs: SLOW_FRAGMENT_MS, arret: 'stop', coupe_apres: 0 });
    const result = {
      moteur: 'simulé', moteur_ms: ENGINE_MS, fragment_ms: FRAGMENT_MS,
      series: { seul: { mesure: describeStreams(alone), recu: received } }, reponse_entiere: entire,
      melangee: { ...mixed, moteur_en_cours_max: busiest }, refus: refused, pannes: failures,
      depart: await departure(gateway.url, texts[0]),
    };
    result.ecarts = unexpectedStreams(result);
    // The calls the engine received are compared above; the file keeps their count only.
    result.series.seul.recu = received.length;
    return result;
  } finally {
    await gateway.stop();
    await simulator.close();
  }
}

/** Streams that met the deadline of the request, and whether it was enough for the series. */
function deadline(...series) {
  const late = series.reduce((total, { issues }) => total + (issues.TIMEOUT ?? 0), 0);
  const longest = Math.max(...series.map(({ ms }) => ms.max ?? 0));
  return { echeance_ms: DEADLINE_MS, flux_arretes_a_l_echeance: late, duree_max_servie_ms: longest, suffisante: late === 0 };
}

/** What the engine states about itself: its version and whether its cloud is disabled. Never a model list. */
async function engineState(url) {
  const read = async (path) => (await fetch(url + path, { signal: AbortSignal.timeout(5000) })).json();
  const [{ version }, status] = [await read('/api/version'), await read('/api/status')];
  return { version, cloud_desactive: status.cloud?.disabled === true };
}

/** An Ollama the bench starts on its own port, cloud disabled, on the weights already present. */
async function real(corpus) {
  requireFreeMemory();
  const engine = await startEngineProcess({ id: 'h34-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  try {
    const { digest } = await requireModel(engine.url, parameters.modele);
    const gateway = await startGateway({ id: 'h34-reel', port: PORT, engine: engine.url, model: parameters.modele, env: gatewayEnvironment(parameters.modele) });
    try {
      const pret_ms = await untilReady(gateway.url, { timeoutMs: 300_000, pollMs: 500 });
      const texts = corpus.articles.map(({ texte }) => texte);
      const alone = describeStreams(await each(texts, (text) => stream(gateway.url, text)));
      requireFreeMemory();
      const entire = describeGenerations(await each(texts, (text) => whole(gateway.url, text)));
      requireFreeMemory();
      const mixed = await mixedLoad(gateway.url, texts, 2_000);
      const left = await departure(gateway.url, texts[0]);
      return {
        moteur: 'réel', etat: await engineState(engine.url), modele: parameters.modele, modele_empreinte: digest, sortie_jetons: parameters.sortie_jetons, pret_ms,
        series: { seul: { mesure: alone } }, reponse_entiere: entire, melangee: mixed, depart: left,
        echeance: deadline(alone, mixed.flux),
      };
    } finally {
      await gateway.stop();
    }
  } finally {
    await engine.stop();
  }
}

/** Runs the real campaign; a campaign that cannot run is published undetermined, with its cause. */
async function attempt(measure) {
  try {
    return await measure();
  } catch (error) {
    return { moteur: 'réel', resultat: 'indéterminé', cause: error.message };
  }
}

async function main() {
  const onOllama = process.argv[2] === 'reel';
  if (process.argv[2] !== undefined && !onOllama) throw new Error('Usage : node benchmarks/h34.mjs [reel]');
  const corpus = loadCorpus();
  const head = {
    date: new Date().toISOString(), commande: `node benchmarks/h34.mjs${onOllama ? ' reel' : ''}`, node: process.version,
    corpus: { id: corpus.id, empreinte: corpus.empreintes.corpus },
    consigne: { points_de_code: [...INSTRUCTION].length, empreinte: sha256(INSTRUCTION) }, tours: 3,
  };
  const result = onOllama
    ? { ...head, ...await attempt(() => real(corpus)), qualite_des_sorties: 'indéterminé', second_modele: 'indéterminé' }
    : { ...head, ...await simulated(corpus), moteur_reel: 'voir flux-reel.json' };
  const output = OUTPUT(onOllama ? 'reel' : 'simule');
  mkdirSync(dirname(output), { recursive: true });
  writeAtomically(output, result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts?.length) throw new Error(`Mesures inattendues : ${result.ecarts.join(', ')}`);
}

await main();

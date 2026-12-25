// Counters published by the gateway under a mixed load (H-37), compared with what the clients received and with its log.
//
//   node benchmarks/h37.mjs          simulated engine, three operations
//   node benchmarks/h37.mjs reel     an Ollama started by the bench, cloud disabled, on the weights already present
//
// The result files hold outcomes, counters and durations only. Tokens and texts are fictitious. The real series asks for
// summaries and generations, not for vectors, and downloads nothing.
import { mkdirSync, readdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parameters, ports, repoDir } from './src/config.mjs';
import { sha256 } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { streamedGeneration } from './src/flux.mjs';
import { failureCode, GATEWAY_APP_DIR, postSummary, startGateway, untilReady } from './src/gateway.mjs';
import { saturate } from './src/isolation.mjs';
import {
  differences, loadGaps, loggedMeasures, publishedCounts, publishedLoads, receivedCounts, receivedLoads, unexpectedMeasures,
} from './src/mesures.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';
import { serverTimings } from './src/timing.mjs';

const PORT = 18092;
const ENGINE_VERSION = '0.32.0';
/** Fictitious tokens, by application. `essai` has a quota of its own, `partant` leaves its stream, `vigie` reads the counters. */
const TOKENS = {
  argos: 'jeton-fictif-argos', minos: 'jeton-fictif-minos', jarvis: 'jeton-fictif-jarvis', essai: 'jeton-fictif-essai',
  partant: 'jeton-fictif-partant', vigie: 'jeton-fictif-vigie',
};
const TEXT = 'Le dossier contient trois faits.';
const ENGINE_MS = 200;
const FRAGMENT_MS = 50;
const PAUSE_MS = 50;
/** Requests `essai` may have admitted, and requests it sends. */
const QUOTA = 3;
const QUOTA_REQUESTS = 5;
/** Time the gateway gets to notice a departure and to write its last lines before the reading. */
const SETTLE_MS = 2_000;
/** Rounding of the answers and of the log, and time between an answer and the end of its slot, per request. */
const TOLERANCE_MS = 2;
const OUTPUT = (name) => join(repoDir, 'docs/benchmarks/h37', `mesures-${name}.json`);

const environment = (model, vectorModel) => ({
  HEIMDALL_CLIENTS_ARGOS_TOKEN: TOKENS.argos, HEIMDALL_CLIENTS_ARGOS_OPERATIONS: 'summary',
  HEIMDALL_CLIENTS_MINOS_TOKEN: TOKENS.minos, HEIMDALL_CLIENTS_MINOS_OPERATIONS: 'vectors',
  HEIMDALL_CLIENTS_JARVIS_TOKEN: TOKENS.jarvis, HEIMDALL_CLIENTS_JARVIS_OPERATIONS: 'generation',
  HEIMDALL_CLIENTS_JARVIS_GENERATION_DIALOGUE_MODEL: model,
  HEIMDALL_CLIENTS_PARTANT_TOKEN: TOKENS.partant, HEIMDALL_CLIENTS_PARTANT_OPERATIONS: 'generation',
  HEIMDALL_CLIENTS_PARTANT_GENERATION_DIALOGUE_MODEL: model,
  HEIMDALL_CLIENTS_ESSAI_TOKEN: TOKENS.essai, HEIMDALL_CLIENTS_ESSAI_OPERATIONS: 'summary',
  HEIMDALL_CLIENTS_ESSAI_HOURLY_QUOTA: String(QUOTA),
  HEIMDALL_CLIENTS_VIGIE_TOKEN: TOKENS.vigie, HEIMDALL_CLIENTS_VIGIE_OPERATIONS: 'metrics',
  ...(vectorModel ? { HEIMDALL_VECTORS_MODEL: vectorModel, HEIMDALL_VECTORS_REFERENCE_VERSION: ENGINE_VERSION } : {}),
});

/** Sends one request and keeps its outcome, its delay before a retry and the durations its answer states. */
async function ask(url, { client, operation, path, body }) {
  const request = { client, operation, issue: null, delai_s: null, attente_ms: null, moteur_ms: null };
  try {
    const response = await postSummary(url, { path, token: TOKENS[client] ?? 'jeton-inconnu', body, timeoutMs: 60_000 });
    const answer = await response.json();
    const { queue, engine } = serverTimings(response.headers.get('server-timing'));
    const delay = response.headers.get('retry-after');
    return {
      ...request, issue: response.ok ? 'OK' : answer.code, delai_s: delay === null ? null : Number(delay),
      attente_ms: queue ?? null, moteur_ms: engine ?? null,
    };
  } catch (error) {
    return { ...request, issue: failureCode(error) };
  }
}

const summary = (url, client) => () => ask(url, { client, operation: 'summary', path: '/v1/summaries', body: { text: TEXT } });
const vectors = (url, client, texts = [TEXT]) => () => ask(url, { client, operation: 'vectors', path: '/v1/vectors', body: { texts } });

/** One generation read as events; its outcome comes with its last event. */
const stream = (url, client, options) => async () => {
  const body = { usage: 'dialogue', instruction: 'Résume en une phrase.', text: TEXT };
  const { issue } = await streamedGeneration(url, { token: TOKENS[client], body, ...options });
  return { client, operation: 'generation', issue };
};

async function repeat(send, count) {
  const results = [];
  for (let i = 0; i < count; i += 1) {
    results.push(await send());
    await sleep(PAUSE_MS);
  }
  return results;
}

async function read(url, token) {
  const response = await fetch(`${url}/v1/metrics`, { headers: { authorization: `Bearer ${token}` }, signal: AbortSignal.timeout(5000) });
  const body = await response.json();
  return { statut: response.status, body };
}

/** A saturating application, the others at the same time, then the refusals one after the other. */
async function load(url, { parallel, streams, batches }) {
  const saturating = saturate(summary(url, 'argos'), { parallel, pauseMs: PAUSE_MS });
  await sleep(PAUSE_MS);
  const mixed = await Promise.all([repeat(vectors(url, 'minos'), batches), repeat(stream(url, 'jarvis'), streams)]);
  const requests = [...mixed.flat(), ...await saturating.stop()];
  requests.push(await stream(url, 'partant', { leaveAfter: 1 })());
  requests.push(...await repeat(summary(url, 'essai'), QUOTA_REQUESTS));
  requests.push(...await repeat(summary(url, 'unknown'), 3));
  requests.push(...await repeat(vectors(url, 'argos'), 2));
  requests.push(...await repeat(vectors(url, 'minos', []), 2));
  const denied = await read(url, TOKENS.argos);
  requests.push({ client: 'argos', operation: 'metrics', issue: denied.body.code ?? 'OK' });
  return requests;
}

/** Fingerprint of the code of the gateway: the launcher jar does not change with it. */
const applicationDigest = () => sha256(readdirSync(GATEWAY_APP_DIR).filter((name) => name.endsWith('.jar')).sort()
  .map((name) => sha256(readFileSync(join(GATEWAY_APP_DIR, name)))).join('\n'));

async function campaign(gateway, sizes, required) {
  const requests = await load(gateway.url, sizes);
  await sleep(SETTLE_MS);
  const log = loggedMeasures(gateway.output());
  const { body } = await read(gateway.url, TOKENS.vigie);
  const { body: next } = await read(gateway.url, TOKENS.vigie);
  const [counts, loads] = [publishedCounts(body), publishedLoads(body)];
  const answered = receivedLoads(requests);
  const delays = (issue) => requests.filter((request) => request.issue === issue).map(({ delai_s: delay }) => delay);
  const result = {
    since: body.since, connexions_saturantes: sizes.parallel, demandes: requests.length, publiees: counts, charges: loads,
    charges_des_reponses: answered, charges_du_journal: log.charges, tolerance_ms_par_demande: TOLERANCE_MS,
    issues: { clients: differences(receivedCounts(requests), counts), journal: differences(log.demandes, counts) },
    durees: { reponses: loadGaps(answered, loads, TOLERANCE_MS), journal: loadGaps(log.charges, loads, TOLERANCE_MS) },
    quota: delays('QUOTA_EXHAUSTED'), occupes: delays('BUSY'),
    lecture_comptee_a_la_suivante: publishedCounts(next)['vigie metrics OK'] ?? 0,
    etat: await (await fetch(`${gateway.url}/health/ready`, { signal: AbortSignal.timeout(5000) })).json(),
  };
  result.ecarts = unexpectedMeasures(result, required);
  // The refusals without a delay are compared above; the file keeps their count only.
  result.occupes = { refus: result.occupes.length, avec_delai: result.occupes.filter((delay) => delay !== null).length };
  return result;
}

const COMMON = [
  'argos summary OK', 'argos summary BUSY', 'jarvis generation OK', 'partant generation CANCELLED', 'essai summary OK',
  'essai summary QUOTA_EXHAUSTED', 'unknown summary UNAUTHENTICATED', 'argos vectors FORBIDDEN', 'argos metrics FORBIDDEN',
];

async function simulated() {
  const simulator = createSimulator({ delayMs: ENGINE_MS, model: parameters.modele_simule, version: ENGINE_VERSION });
  simulator.configure({ fragmentMs: FRAGMENT_MS });
  const engine = await simulator.listen();
  const gateway = await startGateway({
    id: 'mesures-simule', port: PORT, engine, model: parameters.modele_simule,
    env: environment(parameters.modele_simule, parameters.modele_simule),
  });
  try {
    await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 100 });
    const required = [...COMMON, 'minos vectors OK', 'minos vectors INVALID_INPUT'];
    return { moteur: 'simulé', moteur_ms: ENGINE_MS, fragment_ms: FRAGMENT_MS, ...await campaign(gateway, { parallel: 8, streams: 10, batches: 20 }, required) };
  } finally {
    await gateway.stop();
    await simulator.close();
  }
}

/** An Ollama the bench starts on its own port, cloud disabled. No vector policy is declared: every batch is refused. */
async function real() {
  requireFreeMemory();
  const engine = await startEngineProcess({ id: 'mesures-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  try {
    const { digest } = await requireModel(engine.url, parameters.modele);
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    const gateway = await startGateway({
      id: 'mesures-reel', port: PORT, engine: engine.url, model: parameters.modele, env: environment(parameters.modele),
    });
    try {
      await untilReady(gateway.url, { timeoutMs: 300_000, pollMs: 500 });
      const measured = await campaign(gateway, { parallel: 8, streams: 5, batches: 5 }, [...COMMON, 'minos vectors UNAVAILABLE']);
      return { moteur: 'réel', version, modele: parameters.modele, modele_empreinte: digest, ...measured, vecteurs: 'indéterminé' };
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

const onOllama = process.argv[2] === 'reel';
if (process.argv[2] !== undefined && !onOllama) throw new Error('Usage : node benchmarks/h37.mjs [reel]');
const result = {
  date: new Date().toISOString(), commande: `node benchmarks/h37.mjs${onOllama ? ' reel' : ''}`, node: process.version,
  passerelle_empreinte: applicationDigest(), ...onOllama ? await attempt(real) : await simulated(),
};
const output = OUTPUT(onOllama ? 'reel' : 'simule');
mkdirSync(dirname(output), { recursive: true });
writeAtomically(output, result);
console.log(JSON.stringify(result, null, 1));
if (result.ecarts?.length) throw new Error(`Mesures inattendues : ${result.ecarts.join(', ')}`);

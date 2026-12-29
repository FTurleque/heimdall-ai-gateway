// Mixed load of a saturating and an occasional application (H-11), on the simulated engine.
//
//   node benchmarks/h11.mjs
//
// The result file holds outcomes, counters and durations only. Tokens and texts are fictitious. The behaviour on a real
// engine is not measured: the file says so.
import { mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parameters, repoDir } from './src/config.mjs';
import { startGateway, untilReady } from './src/gateway.mjs';
import { describe, occasional, outcome, saturate, unexpected } from './src/isolation.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

const PORT = 18086;
const TOKENS = { argos: 'jeton-fictif-h11-argos-jeton-fictif-h11-argos', minos: 'jeton-fictif-h11-minos-jeton-fictif-h11-minos' };
const ENGINE_VERSION = '0.32.0';
const ENGINE_MS = 200;
const OCCASIONAL = 30;
const PAUSE_MS = 50;
/** One active, four waiting and three refused. */
const PARALLEL = 8;
/** Shipped quota (ARCH-008), and the requests sent beyond it. */
const QUOTA = 600;
const BEYOND = 20;
const OUTPUT = join(repoDir, 'docs/benchmarks/h11/charge-mixte.json');

const summary = (url) => () => outcome(url, { path: '/v1/summaries', token: TOKENS.argos, body: { text: 'Le dossier contient trois faits.' } });
const vectors = (url) => () => outcome(url, { path: '/v1/vectors', token: TOKENS.minos, body: { texts: ['Trois faits.'] } });

/** Runs `measure` on a new gateway, so that each scenario starts with unused quotas and the shipped limits. */
async function withGateway(engine, measure) {
  const gateway = await startGateway({
    id: 'h11', port: PORT, engine, model: parameters.modele_simule,
    env: {
      HEIMDALL_CLIENTS_ARGOS_TOKEN: TOKENS.argos, HEIMDALL_CLIENTS_ARGOS_OPERATIONS: 'summary',
      HEIMDALL_CLIENTS_MINOS_TOKEN: TOKENS.minos, HEIMDALL_CLIENTS_MINOS_OPERATIONS: 'vectors',
      HEIMDALL_VECTORS_MODEL: parameters.modele_simule, HEIMDALL_VECTORS_REFERENCE_VERSION: ENGINE_VERSION,
    },
  });
  try {
    await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 100 });
    return await measure(gateway.url);
  } finally {
    await gateway.stop();
  }
}

const received = (simulator) => () => simulator.stats().empreintes;

async function mixedLoad(simulator, engine) {
  return withGateway(engine, async (url) => {
    simulator.configure({ delayMs: ENGINE_MS });
    const series = { count: OCCASIONAL, pauseMs: PAUSE_MS, received: received(simulator) };
    await vectors(url)();
    const alone = await occasional(vectors(url), series);
    const load = saturate(summary(url), { parallel: PARALLEL, pauseMs: PAUSE_MS });
    // The queue of the saturating application is full before the occasional one comes.
    await sleep(2 * ENGINE_MS);
    const mixed = await occasional(vectors(url), series);
    return {
      seule: describe(alone),
      melangee: {
        occasionnelle: { ...describe(mixed), resumes_avant: mixed.map(({ resumes_avant: before }) => before) },
        saturante: { connexions: PARALLEL, ...describe(await load.stop()) },
        moteur_en_cours_max: simulator.stats().en_cours_max,
      },
    };
  });
}

async function exhaustedQuota(simulator, engine) {
  return withGateway(engine, async (url) => {
    simulator.configure({ delayMs: 1 });
    const results = [];
    for (let i = 0; i < QUOTA + BEYOND; i += 1) results.push(await summary(url)());
    const summaries = simulator.stats().empreintes.length;
    const other = await occasional(vectors(url), { count: OCCASIONAL, pauseMs: 0, received: received(simulator) });
    return { saturante: describe(results), resumes_recus: summaries, occasionnelle: describe(other) };
  });
}

async function main() {
  const simulator = createSimulator({ delayMs: 1, model: parameters.modele_simule, version: ENGINE_VERSION });
  const engine = await simulator.listen();
  try {
    const result = {
      date: new Date().toISOString(), node: process.version, moteur: 'simulé', moteur_ms: ENGINE_MS,
      ...await mixedLoad(simulator, engine),
      quota: await exhaustedQuota(simulator, engine),
      moteur_reel: 'indéterminé',
    };
    result.ecarts = unexpected(result, { admitted: QUOTA });
    mkdirSync(dirname(OUTPUT), { recursive: true });
    writeAtomically(OUTPUT, result);
    console.log(JSON.stringify(result, null, 1));
    if (result.ecarts.length) throw new Error(`Mesures inattendues : ${result.ecarts.join(', ')}`);
  } finally {
    await simulator.close();
  }
}

await main();

// Reception of the largest body and connection delays of the gateway (H-25), on the simulated engine.
//
//   node benchmarks/h25.mjs
//
// The result file holds statuses, counters and durations only. The bodies are blanks and carry no token: the gateway
// reads each one to its end, then answers 401, so the measured time covers the whole reception.
import { mkdirSync } from 'node:fs';
import { connect } from 'node:net';
import { availableParallelism } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { Worker } from 'node:worker_threads';
import { parameters, repoDir } from './src/config.mjs';
import { argosClient, failureCode, postSummary, startGateway, untilReady } from './src/gateway.mjs';
import { createSimulator } from './src/simulator.mjs';
import { counts, spread } from './src/stats.mjs';
import { writeAtomically } from './src/store.mjs';

const MAX_BODY_BYTES = 262_144;
const PORT = 18085;
const TOKEN = 'jeton-fictif-h25';
const WARM_UP = 50;
const REPETITIONS = 200;
const PARALLEL = 64;
const ROUNDS = 5;
const ATTEMPTS = 3;
const LONG_INFERENCE_MS = 170_000;
/** Body announced without end in sight, and the most the client sends if nothing stops it. */
const HUGE_BODY_BYTES = 100_000_000_000;
const FLOOD_LIMIT_BYTES = 1024 ** 3;
/** Time the busy threads have to load the processor before the measure. */
const SATURATION_SETTLE_MS = 500;
const OUTPUT = join(repoDir, 'docs/benchmarks/h25/reception.json');

const round = (values) => Object.fromEntries(Object.entries(values).map(([name, value]) => [name, Number(value.toFixed(1))]));

const head = (length) => [
  'POST /v1/vectors HTTP/1.1', `Host: 127.0.0.1:${PORT}`, 'Content-Type: application/json', `Content-Length: ${length}`, '', '',
].join('\r\n');

/** Opens a connection, lets `send` write on it and resolves when `finished` accepts what was received, or at its close. */
function exchange(send, finished = () => false) {
  return new Promise((resolve) => {
    const startedAt = performance.now();
    const socket = connect({ port: PORT, host: '127.0.0.1', noDelay: true });
    let received = '';
    const end = () => {
      socket.destroy();
      resolve({ statut: /^HTTP\/1\.1 (\d+)/.exec(received)?.[1] ?? 'fermée', ms: performance.now() - startedAt });
    };
    socket.setEncoding('latin1');
    socket.on('data', (chunk) => {
      received += chunk;
      if (finished(received)) end();
    });
    // A reset also ends the connection: the close event follows it.
    socket.on('error', () => {});
    socket.once('close', end);
    socket.once('connect', () => send(socket));
  });
}

const LARGEST_REQUEST = head(MAX_BODY_BYTES) + ' '.repeat(MAX_BODY_BYTES);
const headReceived = (text) => text.includes('\r\n\r\n');
const largestBody = () => exchange((socket) => socket.write(LARGEST_REQUEST), headReceived);

const summary = (results) => ({
  demandes: results.length,
  statuts: counts(results.map(({ statut }) => statut)),
  ms: round(spread(results.map(({ ms }) => ms))),
});

async function sequential(count) {
  const results = [];
  for (let i = 0; i < count; i += 1) results.push(await largestBody());
  return results;
}

async function parallel() {
  const results = [];
  for (let i = 0; i < ROUNDS; i += 1) results.push(...await Promise.all(Array.from({ length: PARALLEL }, largestBody)));
  return results;
}

/** Runs `measure` while every hardware thread is busy. */
async function saturated(measure) {
  const workers = Array.from({ length: availableParallelism() }, () => new Worker('for (;;);', { eval: true }));
  try {
    await Promise.all(workers.map((worker) => new Promise((resolve) => { worker.once('online', resolve); })));
    await sleep(SATURATION_SETTLE_MS);
    return await measure();
  } finally {
    await Promise.all(workers.map((worker) => worker.terminate()));
  }
}

const interrupted = () => exchange((socket) => socket.write(`${head(100)}{`));

/** One byte per second: never silent for as long as the read delay. */
const byteByByte = () => exchange((socket) => {
  socket.write(head(1000));
  const timer = setInterval(() => socket.write(' '), 1000);
  socket.once('close', () => clearInterval(timer));
});

/** A refused body that the client keeps sending as fast as it can: bytes handed to the socket before the close. */
async function flood() {
  const chunk = Buffer.alloc(65_536, ' ');
  let sent = 0;
  const result = await exchange((socket) => {
    const push = () => {
      while (!socket.destroyed && sent < FLOOD_LIMIT_BYTES) {
        sent += chunk.length;
        if (!socket.write(chunk)) return;
      }
    };
    socket.on('drain', push);
    socket.write(head(HUGE_BODY_BYTES));
    push();
  });
  return { ...result, octets: sent };
}

async function floods() {
  const results = [];
  for (let i = 0; i < ATTEMPTS; i += 1) results.push(await flood());
  return { ...summary(results), octets_envoyes_max: Math.max(...results.map(({ octets }) => octets)) };
}

/** Whether the gateway refuses to start with a total time that reaches the idle delay. */
async function incoherentDelays(engine) {
  try {
    const gateway = await startGateway({
      id: 'h25-refus', port: PORT, engine, model: parameters.modele_simule,
      env: { ...argosClient(TOKEN), HEIMDALL_MAX_TOTAL: '5M' },
    });
    await gateway.stop();
    return { demarrage: 'accepté' };
  } catch (error) {
    // The message of startProcess names the exit code, neither a path nor a token.
    return { demarrage: 'refusé', erreur: error.message };
  }
}

async function attempts(run) {
  return summary(await Promise.all(Array.from({ length: ATTEMPTS }, run)));
}

/** One summary whose engine takes `delayMs`, with the delays of the gateway as shipped. */
async function longInference(simulator, engine, delayMs) {
  simulator.configure({ delayMs: 20 });
  const gateway = await startGateway({
    id: 'h25-longue', port: PORT, engine, model: parameters.modele_simule,
    env: { ...argosClient(TOKEN), HEIMDALL_MAX_TOTAL: '180S' },
  });
  try {
    await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 200 });
    simulator.configure({ delayMs });
    const startedAt = performance.now();
    const elapsed = () => Math.round(performance.now() - startedAt);
    try {
      const response = await postSummary(gateway.url, {
        token: TOKEN, body: { text: 'Le dossier contient trois faits.' }, timeoutMs: 200_000,
      });
      await response.arrayBuffer();
      return { moteur_ms: delayMs, statut: response.status, ms: elapsed() };
    } catch (error) {
      return { moteur_ms: delayMs, statut: null, erreur: failureCode(error), ms: elapsed() };
    }
  } finally {
    await gateway.stop();
  }
}

async function reception(engine) {
  const gateway = await startGateway({ id: 'h25', port: PORT, engine, model: parameters.modele_simule, env: argosClient(TOKEN) });
  try {
    await sequential(WARM_UP);
    return {
      reception: {
        octets: MAX_BODY_BYTES,
        une_a_la_fois: summary(await sequential(REPETITIONS)),
        simultanees: { connexions: PARALLEL, ...summary(await parallel()) },
        processeur_sature: summary(await saturated(() => sequential(REPETITIONS))),
        processeur_sature_simultanees: { connexions: PARALLEL, ...summary(await saturated(parallel)) },
      },
      corps_interrompu: await attempts(interrupted),
      corps_octet_par_octet: await attempts(byteByByte),
      corps_sans_fin: await floods(),
    };
  } finally {
    await gateway.stop();
  }
}

/** Names of the measures whose outcome is not the expected one: a failed measure is never published as a success. */
function unexpected(result) {
  const only = ({ statuts, demandes }, statut) => statuts[statut] === demandes;
  const series = Object.entries(result.reception).filter(([, value]) => value.statuts);
  const checks = {
    ...Object.fromEntries(series.map(([name, value]) => [name, only(value, '401')])),
    corps_interrompu: only(result.corps_interrompu, 'fermée'),
    corps_octet_par_octet: only(result.corps_octet_par_octet, 'fermée'),
    // The 413 comes first; the bytes still sent then count up to the bound of the gateway and the socket buffers.
    corps_sans_fin: only(result.corps_sans_fin, '413') && result.corps_sans_fin.octets_envoyes_max < FLOOD_LIMIT_BYTES,
    inference_longue: result.inference_longue.statut === 200,
    delais_incoherents: result.delais_incoherents.demarrage === 'refusé',
  };
  return Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);
}

async function main() {
  const simulator = createSimulator({ delayMs: 20, model: parameters.modele_simule });
  const engine = await simulator.listen();
  try {
    const result = {
      date: new Date().toISOString(), threads: availableParallelism(), node: process.version,
      ...await reception(engine),
      inference_longue: await longInference(simulator, engine, LONG_INFERENCE_MS),
      delais_incoherents: await incoherentDelays(engine),
    };
    result.ecarts = unexpected(result);
    mkdirSync(join(repoDir, 'docs/benchmarks/h25'), { recursive: true });
    writeAtomically(OUTPUT, result);
    console.log(JSON.stringify(result, null, 1));
    if (result.ecarts.length) throw new Error(`Mesures inattendues : ${result.ecarts.join(', ')}`);
  } finally {
    await simulator.close();
  }
}

await main();

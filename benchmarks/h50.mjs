// Reads of the engine around one inference (H-50): which ones the gateway makes for each operation, and what they cost.
//
//   node benchmarks/h50.mjs         simulated engine: number and order of the reads, whose durations say nothing of Ollama
//   node benchmarks/h50.mjs reel    an Ollama started by the bench, cloud disabled, on the models already present
//
// A relay on the loopback, between the gateway and the engine, times each call: a duration holds the call of the relay to
// the engine, not the one of the gateway to the relay. The series run one after the other, once the model is in memory, and
// the keeper of the summary model is spaced out so that none of its calls falls inside a request.
//
// The manifests are synthetic and written in the ignored work directory; they qualify no model. The result files hold paths,
// counters, durations and digests only: no instruction, text, output nor vector. Nothing is downloaded.
import { mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { attempt, trialManifest, usageEnvironment } from './src/bornes.mjs';
import { parameters, repoDir, workDir } from './src/config.mjs';
import { sha256 } from './src/corpus.mjs';
import { withEngine } from './src/engine.mjs';
import { applicationDigest, argosClient, startGateway, untilReady } from './src/gateway.mjs';
import { GENERATION_PATH } from './src/generation.mjs';
import { describeSeries, unexpectedReads } from './src/lectures.mjs';
import { gpu } from './src/manifest.mjs';
import { createObserver, served } from './src/observation.mjs';
import { admittedStatuses } from './src/pieges.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';
import { embeddingManifest, vectorEnvironment, VECTORS_PATH } from './src/vecteurs.mjs';

const PORT = 18097;
const OUTPUT_DIR = join(repoDir, 'docs/benchmarks/h50');
const TOKENS = { argos: 'jeton-fictif-argos-jeton-fictif-argos', jarvis: 'jeton-fictif-jarvis-jeton-fictif-jarvis', essai: 'jeton-fictif-essai-jeton-fictif-essai' };
const USAGE = 'essai';
const VECTOR_MODEL = { nom: 'nomic-embed-text:latest', dimension: 768 };
const SIMULATED_VECTOR_DIMENSION = 8;
/** Requests judged in each series; a model that loads is waited for before them. */
const REQUESTS = { simule: 5, reel: 40 };
const WARM_UP_ATTEMPTS = 5;
const TEXT = 'Le dossier de Brumeval contient trois faits : une date, un lieu et un nom.';
const ASK = { usage: USAGE, instruction: 'Réponds en une phrase courte.', text: TEXT };
/** Operations in an order that loads each model once per setting. */
const OPERATIONS = {
  resume: { path: '/v1/summaries', token: TOKENS.argos, body: { text: TEXT } },
  generation: { path: GENERATION_PATH, token: TOKENS.jarvis, body: ASK },
  flux: { path: GENERATION_PATH, token: TOKENS.jarvis, body: ASK, flux: true },
  vecteurs: { path: VECTORS_PATH, token: TOKENS.essai, body: { texts: [TEXT] } },
};

/** Same models, contexts and output bounds with and without a profile: only the reads differ. */
function settingsOf({ modele, condense, vecteurs, version }) {
  const texte = join(workDir, 'h50-texte.yaml');
  const embeddings = join(workDir, 'h50-vecteurs.yaml');
  const bounds = { contexte: parameters.contexte_jetons, sortie: parameters.sortie_jetons, strategie: 'INJECTED' };
  const common = {
    ...argosClient(TOKENS.argos), HEIMDALL_ENGINE_REFRESH_PERIOD: '30M',
    HEIMDALL_ENGINE_CONTEXT_TOKENS: String(bounds.contexte), HEIMDALL_ENGINE_OUTPUT_TOKENS: String(bounds.sortie),
  };
  const usage = (route) => usageEnvironment({ alias: 'jarvis', usage: USAGE, token: TOKENS.jarvis, route });
  return {
    manifests: {
      [texte]: trialManifest({ modele, statut: 'experimental', condense_declare: condense, moteur_minimum: version }, bounds),
      [embeddings]: embeddingManifest({ modele: vecteurs.nom, condense: vecteurs.condense, dimension: vecteurs.dimension, moteur_minimum: version }),
    },
    settings: {
      sans_profil: { model: modele, env: { ...common, ...usage({ modele }), ...vectorEnvironment({ token: TOKENS.essai, version, modele: vecteurs.nom }) } },
      avec_profil: {
        env: {
          ...common, ...admittedStatuses, HEIMDALL_ENGINE_PROFILE_MANIFEST: texte, ...usage({ manifeste: texte }),
          ...vectorEnvironment({ token: TOKENS.essai, version, manifeste: embeddings }),
        },
      },
    },
  };
}

/** Sends one request and keeps the exchanges it caused. Requests run one at a time: none belongs to another one. */
async function observed(url, observer, operation) {
  const before = observer.exchanges().length;
  const { issue, ms } = await served(url, OPERATIONS[operation]);
  return { issue, ms, exchanges: observer.exchanges().slice(before) };
}

async function measureOperation(url, observer, operation, requests) {
  // The first request can expire while the engine loads the model: the load goes on after it.
  for (let index = 1; (await observed(url, observer, operation)).issue !== 'OK'; index += 1) {
    if (index === WARM_UP_ATTEMPTS) throw new Error(`${operation} : aucune demande servie avant la série`);
  }
  const series = [];
  for (let index = 0; index < requests; index += 1) {
    const request = await observed(url, observer, operation);
    if (request.issue !== 'OK') throw new Error(`${operation} : issue ${request.issue} pendant la série`);
    series.push(request);
  }
  return describeSeries(series);
}

async function measure(observer, models, requests) {
  const engine = await observer.listen();
  const { manifests, settings } = settingsOf(models);
  const series = {};
  try {
    for (const [file, content] of Object.entries(manifests)) writeFileSync(file, content);
    for (const [name, setting] of Object.entries(settings)) {
      const gateway = await startGateway({ id: `h50-${name}`, port: PORT, engine, ...setting });
      try {
        await untilReady(gateway.url, { timeoutMs: 300_000, pollMs: 250 });
        series[name] = {};
        for (const operation of Object.keys(OPERATIONS)) {
          series[name][operation] = await measureOperation(gateway.url, observer, operation, requests);
          console.log(name, operation, JSON.stringify(series[name][operation].avant.ensemble_ms));
        }
      } finally {
        await gateway.stop();
      }
    }
  } finally {
    for (const file of Object.keys(manifests)) rmSync(file, { force: true });
  }
  return { demandes_par_serie: requests, series, ecarts: unexpectedReads(series) };
}

async function simulated() {
  const modele = parameters.modele_simule;
  const vecteurs = { nom: 'simulateur-vecteurs', dimension: SIMULATED_VECTOR_DIMENSION, condense: sha256('simulateur-vecteurs') };
  const version = '0.32.0';
  const simulator = createSimulator({ delayMs: 1, model: modele, dimension: vecteurs.dimension, version, others: [{ name: vecteurs.nom }] });
  const observer = createObserver(await simulator.listen(), { decimals: 2 });
  try {
    return await measure(observer, { modele, condense: sha256(modele), vecteurs, version }, REQUESTS.simule);
  } finally {
    await observer.close();
    await simulator.close();
  }
}

async function real() {
  const { modele } = parameters;
  const carte = gpu();
  return withEngine({ id: 'h50-ollama', models: [{ name: modele }, { name: VECTOR_MODEL.nom }] }, async ({ url, version, models }) => {
    const observer = createObserver(url, { decimals: 2 });
    try {
      const vecteurs = { ...VECTOR_MODEL, condense: models[VECTOR_MODEL.nom].digest };
      const result = await measure(observer, { modele, condense: models[modele].digest, vecteurs, version }, REQUESTS.reel);
      return {
        moteur: { nom: 'Ollama', version }, carte_avant_essai: carte,
        modeles: { texte: { nom: modele, condense: models[modele].digest }, vecteurs }, ...result,
      };
    } finally {
      await observer.close();
    }
  });
}

async function main() {
  const [mode, ...rest] = process.argv.slice(2);
  if ((mode !== undefined && mode !== 'reel') || rest.length) throw new Error('Usage : node benchmarks/h50.mjs [reel]');
  mkdirSync(workDir, { recursive: true });
  const head = {
    date: new Date().toISOString(), commande: `node benchmarks/h50.mjs${mode ? ' reel' : ''}`, node: process.version, passerelle_empreinte: applicationDigest(),
  };
  const result = { ...head, ...(mode ? await attempt(real) : { moteur: 'simulé', ...await simulated() }) };
  requireAnonymous(JSON.stringify(result));
  mkdirSync(OUTPUT_DIR, { recursive: true });
  writeAtomically(join(OUTPUT_DIR, `lectures-${mode ?? 'simule'}.json`), result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts === undefined) throw new Error(`Essai indéterminé : ${result.cause}`);
  if (result.ecarts.length) throw new Error(`Écarts : ${result.ecarts.join(', ')}`);
}

await main();

// Vector policy taken from an embedding manifest (H-36): the same batch by the key of the model, then by a manifest.
//
//   node benchmarks/h36.mjs         simulated engine, then a model replaced under the same name while the gateway runs
//   node benchmarks/h36.mjs reel    an Ollama started by the bench, cloud disabled, on the vector model already present
//
// The manifests are synthetic and written in the ignored work directory; they qualify no model. The result files hold
// statuses, counters, durations, digests and signature fields only: no text nor vector. Nothing is downloaded.
import { mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { parameters, ports, repoDir, workDir } from './src/config.mjs';
import { sha256 } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { applicationDigest, startGateway } from './src/gateway.mjs';
import { gpu } from './src/manifest.mjs';
import { createObserver, loggedRefusals } from './src/observation.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';
import { askBatch, embeddingManifest, PROFILE, trialsOf, unexpectedTrials, vectorEnvironment, vectorState } from './src/vecteurs.mjs';

const PORT = 18096;
const TOKEN = 'jeton-fictif-essai';
const OUTPUT_DIR = join(repoDir, 'docs/benchmarks/h36');
const LABEL = `${PROFILE.id}@${PROFILE.version}`;
/** Judged requests of a trial, after a first one that may have to load the model. */
const REPEATS = 3;
const TEXTS = ['Été à côté de la fenêtre.', 'Le dossier de Brumeval contient trois faits.', 'Une date, un lieu et un nom.', 'Été à côté de la fenêtre.'];
/** Vector model of MINOS and JARVIS (ARCH-009), the dimension Watchtower writes for it and the digest of the published study. */
const REAL = { modele: 'nomic-embed-text:latest', dimension: 768, condense_attendu: '0a109f422b47' };
/** The summaries are not tried: a model the engine does not hold keeps the gateway from loading one. */
const NO_SUMMARY_MODEL = 'modele-absent-essai';
const LOAD_TIMEOUT_MS = 280_000;

/** Runs one gateway on the relay and keeps what a trial shows. `live` acts on the running gateway. */
async function runTrial(name, { observer, engine, version, modele, manifest }, live) {
  const file = join(workDir, `h36-${name}.yaml`);
  if (manifest) writeFileSync(file, embeddingManifest({ modele, ...manifest }));
  const calls = () => observer.exchanges().filter(({ chemin }) => chemin === '/api/embed').length;
  try {
    const env = vectorEnvironment({ token: TOKEN, version, modele, manifeste: manifest && file });
    const gateway = await startGateway({ id: `h36-${name}`, port: PORT, engine, model: NO_SUMMARY_MODEL, env });
    try {
      const before = calls();
      const ask = () => askBatch(gateway.url, { token: TOKEN, texts: TEXTS });
      const premiere = await ask();
      const judged = [];
      for (let index = 0; index < REPEATS; index += 1) judged.push(await ask());
      const result = {
        premiere_demande: premiere.resultat, demandes: judged.map(({ resultat }) => resultat), etat: await vectorState(gateway.url),
        appels_vecteurs: calls() - before,
      };
      if (live) return { result: await live(gateway, ask, calls) };
      // The log is complete once the gateway has stopped.
      await gateway.stop();
      return { result: { ...result, journal: loggedRefusals(gateway.output(), LABEL) }, prints: judged.map(({ empreinte }) => empreinte) };
    } finally {
      await gateway.stop();
    }
  } finally {
    rmSync(file, { force: true });
  }
}

async function runTrials(context, { condense, dimension }) {
  const trials = trialsOf({ condense, dimension });
  const essais = {};
  const prints = {};
  for (const [name, { manifeste }] of Object.entries(trials)) {
    const trial = await runTrial(name, { ...context, manifest: manifeste });
    essais[name] = trial.result;
    prints[name] = trial.prints;
    console.log(name, JSON.stringify(trial.result));
  }
  return {
    lot: { textes: TEXTS.length, demandes_jugees: REPEATS }, essais,
    // Compared in memory: neither the vectors nor their digest are published.
    vecteurs_identiques: new Set([...prints.cle, ...prints.manifeste]).size === 1 && prints.cle[0] !== null,
    ecarts: unexpectedTrials(essais, trials, TEXTS.length),
  };
}

/** The model is replaced under the same name, then restored, while one gateway runs. */
async function replaced(context, simulator, manifest) {
  const { result } = await runTrial('remplacement', { ...context, manifest }, async (gateway, ask, calls) => {
    const states = {};
    for (const [name, digest] of Object.entries({ remplace: 'f'.repeat(64), retabli: null })) {
      simulator.configure({ digest });
      const before = calls();
      const { resultat } = await ask();
      states[name] = { ...resultat, etat: await vectorState(gateway.url), appels_vecteurs: calls() - before };
    }
    return states;
  });
  const { remplace, retabli } = result;
  const conforming = remplace.issue === 'UNAVAILABLE' && remplace.etat === 'unavailable' && remplace.appels_vecteurs === 0
    && retabli.issue === 'OK' && retabli.etat === 'ready';
  return { result, ecarts: conforming ? [] : ['remplacement'] };
}

async function simulated() {
  const modele = parameters.modele_simule;
  const version = '0.32.0';
  const dimension = 8;
  const simulator = createSimulator({ delayMs: 1, model: modele, dimension, version });
  const observer = createObserver(await simulator.listen());
  try {
    const context = { observer, engine: await observer.listen(), version, modele };
    const condense = sha256(modele);
    const series = await runTrials(context, { condense, dimension });
    const { result, ecarts } = await replaced(context, simulator, { condense, dimension });
    return { ...series, remplacement: result, ecarts: [...series.ecarts, ...ecarts] };
  } finally {
    await observer.close();
    await simulator.close();
  }
}

/**
 * Loads the model before the trials, outside the gateway: under its 30 s deadline, a longer load is cancelled by every
 * request and starts again at the next one.
 *
 * @returns the duration of the load, in milliseconds
 */
async function load(engine) {
  const startedAt = performance.now();
  const response = await fetch(`${engine.url}/api/embed`, {
    method: 'POST', headers: { 'content-type': 'application/json' }, signal: AbortSignal.timeout(LOAD_TIMEOUT_MS),
    body: JSON.stringify({ model: REAL.modele, input: ['Chargement.'], keep_alive: '30m' }),
  });
  if (!response.ok) throw new Error(`Chargement refusé par le moteur : ${response.status}`);
  await response.arrayBuffer();
  return Math.round(performance.now() - startedAt);
}

async function real() {
  requireFreeMemory();
  const carte = gpu();
  const engine = await startEngineProcess({ id: 'h36-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  const observer = createObserver(engine.url);
  try {
    const { digest } = await requireModel(engine.url, REAL.modele);
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    const chargementMs = await load(engine);
    const series = await runTrials({ observer, engine: await observer.listen(), version, modele: REAL.modele }, { condense: digest, dimension: REAL.dimension });
    return {
      moteur: { nom: 'Ollama', version }, carte_avant_essai: carte,
      modele: { nom: REAL.modele, condense: digest, condense_attendu: digest.startsWith(REAL.condense_attendu), dimension_declaree: REAL.dimension },
      chargement_hors_passerelle_ms: chargementMs,
      ...series,
    };
  } finally {
    await observer.close();
    await engine.stop();
  }
}

async function main() {
  const [mode, ...rest] = process.argv.slice(2);
  if ((mode !== undefined && mode !== 'reel') || rest.length) throw new Error('Usage : node benchmarks/h36.mjs [reel]');
  mkdirSync(workDir, { recursive: true });
  const result = {
    date: new Date().toISOString(), commande: `node benchmarks/h36.mjs${mode ? ' reel' : ''}`, node: process.version,
    passerelle_empreinte: applicationDigest(), ...(mode ? await real() : { moteur: 'simulé', ...await simulated() }),
  };
  requireAnonymous(JSON.stringify(result));
  mkdirSync(OUTPUT_DIR, { recursive: true });
  writeAtomically(join(OUTPUT_DIR, `vecteurs-${mode ?? 'simule'}.json`), result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts.length) throw new Error(`Écarts : ${result.ecarts.join(', ')}`);
}

await main();

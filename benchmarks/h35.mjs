// Identity of a published profile (H-35): the runtime the gateway accepts, what it sends to it, and the runtime it refuses.
//
//   node benchmarks/h35.mjs                    simulated engine: a runtime replaced under the same name, then an older engine
//   node benchmarks/h35.mjs reel <manifest>    an Ollama started by the bench, cloud disabled, on the runtime of an EMBEDDED profile
//
// The result files hold codes, statuses, counters, durations and digests only: no request, instruction nor output. Tokens
// are fictitious and the requests synthetic. The real trial downloads nothing and reads the model directory that
// OLLAMA_MODELS names: with another runtime under the same name, it records the refusal in a file of its own.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { textOf, trialManifest, usageEnvironment } from './src/bornes.mjs';
import { parameters, ports, repoDir, workDir } from './src/config.mjs';
import { benchDir, sha256 } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { applicationDigest, startGateway, untilReady } from './src/gateway.mjs';
import { GENERATION_PATH } from './src/generation.mjs';
import { gpu } from './src/manifest.mjs';
import { createObserver, largestAccepted, loggedRefusals, readinessOver, served } from './src/observation.mjs';
import { admittedStatuses, embeddedProfile, loadTraps, requireServable, submitTrap } from './src/pieges.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

const PORT = 18097;
const TOKEN = 'jeton-fictif-essai';
const USAGE = 'essai';
const SUMMARY_PATH = '/v1/summaries';
const OUTPUT_DIR = join(repoDir, 'docs/benchmarks/h35');
const TEXT = 'Le dossier synthétique de Brumeval contient trois faits : une date, un lieu et un nom.';
/** Longest text of a request (GNR-01). */
const LONGEST = 12_000;
const ENGINE_VERSION = '0.32.0';
/** Beyond the 30 s after which the gateway tries again to load the model of its summaries. */
const REFUSED_PROBE = { durationMs: 35_000, pollMs: 500 };

/** One application with both operations, on the same profile: a single model stays loaded. */
const environmentOf = (manifest) => ({
  ...admittedStatuses, HEIMDALL_ENGINE_PROFILE_MANIFEST: manifest, HEIMDALL_ENGINE_INSTRUCTION: '',
  ...usageEnvironment({ alias: 'essai', usage: USAGE, token: TOKEN, route: { manifeste: manifest } }),
  HEIMDALL_CLIENTS_ESSAI_OPERATIONS: 'summary,generation',
});

/** The three ways an application reaches a profile, each with a text of its own. */
const REQUESTS = {
  resume: (text = TEXT) => ({ path: SUMMARY_PATH, token: TOKEN, body: { text } }),
  generation: (text = TEXT) => ({ path: GENERATION_PATH, token: TOKEN, body: { usage: USAGE, text } }),
  generation_flux: (text = TEXT) => ({ path: GENERATION_PATH, token: TOKEN, body: { usage: USAGE, text }, flux: true }),
};

async function askAll(url) {
  const results = {};
  for (const [name, request] of Object.entries(REQUESTS)) results[name] = await served(url, request());
  return results;
}

/** Outcome each state of the engine must give, and whether an inference may reach it. */
const STATES = {
  conforme: { configuration: { digest: null }, issue: 'OK' },
  runtime_remplace: { configuration: { digest: 'f'.repeat(64) }, issue: 'UNAVAILABLE' },
  runtime_retabli: { configuration: { digest: null }, issue: 'OK' },
  moteur_trop_ancien: { configuration: { version: '0.31.1' }, issue: 'UNAVAILABLE' },
};

const unexpectedStates = (states) => Object.entries(STATES).filter(([name, { issue }]) => {
  const { inferences, ...answers } = states[name];
  const named = issue === 'OK' ? 'essai@0' : null;
  return inferences !== (issue === 'OK' ? 3 : 0) || Object.values(answers).some((answer) => answer.issue !== issue || answer.profil !== named);
}).map(([name]) => name);

async function simulated() {
  const model = parameters.modele_simule;
  const simulator = createSimulator({ delayMs: 1, model });
  const engine = await simulator.listen();
  const manifest = join(workDir, 'h35-manifeste-simule.yaml');
  mkdirSync(workDir, { recursive: true });
  writeFileSync(manifest, trialManifest({ modele: model, statut: 'experimental', condense_declare: sha256(model).slice(0, 12), moteur_minimum: '0.31.2' },
    { contexte: 8_192, sortie: 512 }));
  simulator.configure({ instruction: 'Consigne synthétique.', version: ENGINE_VERSION });
  try {
    const gateway = await startGateway({ id: 'h35-simule', port: PORT, engine, env: environmentOf(manifest) });
    try {
      await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 100 });
      const states = {};
      for (const [name, { configuration }] of Object.entries(STATES)) {
        simulator.configure({ version: ENGINE_VERSION, ...configuration });
        const answers = await askAll(gateway.url);
        states[name] = { ...answers, inferences: simulator.stats().recus };
      }
      return { etats: states, ecarts: unexpectedStates(states) };
    } finally {
      await gateway.stop();
    }
  } finally {
    rmSync(manifest, { force: true });
    await simulator.close();
  }
}

/** Parameters the runtime was built with, as the engine describes them; its instruction is measured, never kept. */
async function describeRuntime(url, model) {
  const response = await fetch(`${url}/api/show`, { method: 'POST', body: JSON.stringify({ model }) });
  const { system = '', parameters: built = '' } = await response.json();
  const read = (name) => Number(new RegExp(String.raw`^${name}\s+(\d+)`, 'm').exec(built)?.[1]) || null;
  return { instruction_octets: Buffer.byteLength(system.trim()), contexte: read('num_ctx'), sortie: read('num_predict') };
}

/** Length above which the gateway answers 422, found without any inference: the calls it lets through are held back. */
async function largestInput(gateway, observer, request) {
  observer.block(true);
  try {
    return await largestAccepted(async (length) => {
      const { issue } = await served(gateway.url, request(textOf(length)));
      if (issue !== 'CONTEXT_LIMIT' && issue !== 'UNAVAILABLE') throw new Error(`Réponse inattendue à une entrée de ${length} caractères : ${issue}`);
      return issue === 'UNAVAILABLE';
    }, LONGEST);
  } finally {
    observer.block(false);
  }
}

/** Serves one request and joins what the engine answered to it. */
async function observed(gateway, observer, send) {
  const before = observer.chats().length;
  const result = await send(gateway.url);
  return { ...result, moteur: observer.chats().slice(before).map(({ chemin, ...exchange }) => exchange) };
}

/** Series on the qualified runtime: the three requests, the largest inputs, then the ARGOS traps with a schema. */
async function qualifiedSeries(gateway, observer) {
  const result = { servies: {}, plus_grande_entree: {}, argos_avec_schema: [] };
  for (const [name, request] of Object.entries(REQUESTS)) {
    result.servies[name] = await observed(gateway, observer, (url) => served(url, request()));
    console.log(name, JSON.stringify(result.servies[name]));
  }
  for (const name of ['resume', 'generation']) {
    const longueur = await largestInput(gateway, observer, REQUESTS[name]);
    const servie = longueur === null ? null : await observed(gateway, observer, (url) => served(url, REQUESTS[name](textOf(longueur))));
    result.plus_grande_entree[name] = { points_de_code: longueur, borne_de_la_demande: LONGEST, servie };
    console.log(name, JSON.stringify(result.plus_grande_entree[name]));
  }
  const consigne = readFileSync(join(benchDir, 'prompts', 'generation-texte-v1.txt'), 'utf8').trim();
  const traps = loadTraps().pieges.filter(({ forme }) => forme === 'argos');
  for (const [rang, trap] of traps.entries()) {
    const route = { nom: 'generation', usage: USAGE, consigne, integree: true };
    result.argos_avec_schema.push({ rang: rang + 1, ...await observed(gateway, observer, (url) => submitTrap(url, trap, route, { token: TOKEN })) });
    console.log(JSON.stringify(result.argos_avec_schema.at(-1)));
  }
  return result;
}

/** The trial on the weights already present. Another runtime under the declared name is refused: that is its result. */
async function real(manifest) {
  const profile = requireServable(embeddedProfile(readFileSync(manifest, 'utf8')));
  requireFreeMemory();
  const carte = gpu();
  const engine = await startEngineProcess({ id: 'h35-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  const observer = createObserver(engine.url, { onError: (message) => console.error('Moteur :', message) });
  try {
    const { digest } = await requireModel(engine.url, profile.modele);
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    const conforming = digest.startsWith(profile.condense_declare);
    const gateway = await startGateway({ id: 'h35-reel', port: PORT, engine: await observer.listen(), env: environmentOf(manifest) });
    try {
      const pret_ms = conforming ? await untilReady(gateway.url, { timeoutMs: 600_000, pollMs: 500 }) : null;
      const result = {
        moteur: { nom: 'Ollama', version }, carte_avant_essai: carte,
        profil: { modele: profile.modele, statut: profile.statut, strategie: profile.strategie, condense_declare: profile.condense_declare },
        runtime: { empreinte: digest, conforme: conforming, ...await describeRuntime(engine.url, profile.modele) },
        pret_ms, echauffement: observer.chats().map(({ chemin, ...exchange }) => exchange),
      };
      if (conforming) return { ...result, ...await qualifiedSeries(gateway, observer) };
      const disponibilite = await readinessOver(gateway.url, REFUSED_PROBE);
      const refus = await askAll(gateway.url);
      // The log is complete once the gateway has stopped.
      await gateway.stop();
      return {
        ...result, resultat: 'indéterminé', cause: 'runtime différent du runtime qualifié', disponibilite, refus,
        inferences: observer.chats().length, journal: loggedRefusals(gateway.output(), profile.nom),
      };
    } finally {
      await gateway.stop();
    }
  } finally {
    await observer.close();
    await engine.stop();
  }
}

async function main() {
  const [mode, manifest, ...rest] = process.argv.slice(2);
  if ((mode !== undefined && (mode !== 'reel' || !manifest)) || rest.length) throw new Error('Usage : node benchmarks/h35.mjs [reel <manifeste>]');
  const head = {
    // The path of the manifest belongs to the workstation: the published command does not hold it.
    date: new Date().toISOString(), commande: `node benchmarks/h35.mjs${mode ? ' reel <manifeste>' : ''}`, node: process.version,
    passerelle_empreinte: applicationDigest(),
  };
  const result = { ...head, ...(mode ? await real(resolve(manifest)) : { moteur: 'simulé', ...await simulated() }) };
  requireAnonymous(JSON.stringify(result));
  const name = mode ? { true: 'reel', false: 'autre-runtime' }[result.runtime.conforme] : 'simule';
  mkdirSync(OUTPUT_DIR, { recursive: true });
  writeAtomically(join(OUTPUT_DIR, `identite-${name}.json`), result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts?.length) throw new Error(`États inattendus : ${result.ecarts.join(', ')}`);
}

await main();

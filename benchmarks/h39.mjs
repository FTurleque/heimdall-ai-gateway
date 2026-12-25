// Bounds of a generation usage (H-39): the same requests with the common bounds, then with bounds of their own.
//
//   node benchmarks/h39.mjs                    simulated engine: a wait and a stream beyond 30 s, an output beyond 4,000 code points
//   node benchmarks/h39.mjs reel <manifest>    an Ollama started by the bench, cloud disabled, on the runtime of an EMBEDDED profile
//                                              whose status the gateway admits: experimental, candidate or stable
//
// The result files hold codes, durations and lengths only: no request, instruction nor output. Tokens are fictitious and
// the requests synthetic. The real trial downloads nothing and reads the model directory that OLLAMA_MODELS names.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { causeOf, COMMON_BOUNDS, declaredTokens, describeTrial, engineReference, textOf, trialManifest, undetermined, unexpectedBounds, usageEnvironment } from './src/bornes.mjs';
import { parameters, ports, repoDir, workDir } from './src/config.mjs';
import { benchDir, sha256 } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { streamedGeneration } from './src/flux.mjs';
import { applicationDigest, argosClient, startGateway, untilReady } from './src/gateway.mjs';
import { generation } from './src/generation.mjs';
import { outcome } from './src/isolation.mjs';
import { admittedStatuses, embeddedProfile, requireServable } from './src/pieges.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

const PORT = 18093;
const TOKENS = { argos: 'jeton-fictif-argos', jarvis: 'jeton-fictif-jarvis' };
const USAGE = 'raisonnement';
/**
 * Bounds of the trials, not a recommendation: the owner chooses those of a real usage. The real total time stands above
 * the durations of the engine alone, and below the 5 minutes after which the server closes an idle connection.
 */
const SIMULATED_BOUNDS = { echeance_ms: 90_000, longueur: 8_000 };
const REAL_BOUNDS = { echeance_ms: 240_000, longueur: 8_000 };
const seriesOf = (bounds) => ({ communes: undefined, reglees: bounds });
/** Above every total time: the gateway ends a request first. */
const CLIENT_TIMEOUT_MS = 270_000;
const REFERENCE_TIMEOUT_MS = 300_000;
/** Context the manifest of the trial declares: above the upper bound the gateway computes for the instruction of the profile. */
const TRIAL_CONTEXT = 16_384;
/** Silence of the simulated engine, and duration of a simulated stream: beyond the common total time. */
const SILENCE_MS = 35_000;
const STREAM_WORDS = 80;
const STREAM_PAUSE_MS = 500;
const OUTPUT = (name) => join(repoDir, 'docs/benchmarks/h39', `bornes-${name}.json`);

const usageOf = (route, bounds) => usageEnvironment({ alias: 'jarvis', usage: USAGE, token: TOKENS.jarvis, route, bounds });

/** Asks one generation, whole or as events, and keeps its outcome, its duration and the length received. */
async function ask(url, body, streamed) {
  const options = { token: TOKENS.jarvis, body: { usage: USAGE, ...body }, timeoutMs: CLIENT_TIMEOUT_MS };
  const result = streamed ? await streamedGeneration(url, options) : await generation(url, options);
  return {
    forme: streamed ? 'flux' : 'entiere', issue: result.issue, statut: result.statut, ms: Math.round(result.ms),
    ...(streamed ? { premier_fragment_ms: result.premier_fragment_ms === null ? null : Math.round(result.premier_fragment_ms), fragments: result.fragments } : {}),
    points_de_code: result.points_de_code,
  };
}

/** Behaviour of the simulated engine, form of the request and outcome with the common bounds, then with those of the trial. */
const CASES = {
  silence: { delayMs: SILENCE_MS, longueur: 100, communes: 'TIMEOUT', reglees: 'OK' },
  silence_flux: { delayMs: SILENCE_MS, longueur: 100, flux: true, communes: 'TIMEOUT', reglees: 'OK' },
  flux_lent: { fragmentMs: STREAM_PAUSE_MS, longueur: STREAM_WORDS * 5, flux: true, communes: 'TIMEOUT', reglees: 'OK' },
  a_la_longueur_commune: { longueur: 4_000, communes: 'OK', reglees: 'OK' },
  au_dela_de_la_longueur_commune: { longueur: 4_001, communes: 'BAD_RESPONSE', reglees: 'OK' },
  a_la_longueur_de_l_usage: { longueur: 8_000, communes: 'BAD_RESPONSE', reglees: 'OK' },
  a_la_longueur_de_l_usage_flux: { longueur: 8_000, flux: true, communes: 'BAD_RESPONSE', reglees: 'OK' },
  au_dela_de_la_longueur_de_l_usage: { longueur: 8_001, communes: 'BAD_RESPONSE', reglees: 'BAD_RESPONSE' },
  au_dela_de_la_longueur_de_l_usage_flux: { longueur: 8_001, flux: true, communes: 'BAD_RESPONSE', reglees: 'BAD_RESPONSE' },
};

async function simulatedSeries(simulator, url, name) {
  const requests = [];
  for (const [cas, { delayMs = 1, fragmentMs = 0, longueur, flux = false, ...expected }] of Object.entries(CASES)) {
    // The obedient engine copies the text: the length of its output is the one of the request.
    simulator.configure({ delayMs, fragmentMs, conduite: 'obeissant' });
    const result = await ask(url, { instruction: 'Consigne synthétique.', text: textOf(longueur) }, flux);
    requests.push({ cas, longueur_du_moteur: longueur, attendu: expected[name], ...result, inferences: simulator.stats().recus });
  }
  return requests;
}

/** A summary of another application while the long usage holds the engine: what ARCH-010 accepts. */
async function neighbour(simulator, url) {
  simulator.configure({ delayMs: SILENCE_MS, fragmentMs: 0, conduite: 'sain' });
  const long = ask(url, { instruction: 'Consigne synthétique.', text: textOf(100) }, false);
  const patience = performance.now() + 5_000;
  while (simulator.stats().recus === 0) {
    if (performance.now() > patience) throw new Error('Le moteur simulé ne reçoit pas la demande longue');
    await sleep(10);
  }
  const { issue, ms } = await outcome(url, { path: '/v1/summaries', token: TOKENS.argos, body: { text: 'Le dossier contient trois faits.' } });
  return { issue, ms: Math.round(ms), demande_longue: (await long).issue };
}

async function simulated() {
  const model = parameters.modele_simule;
  const simulator = createSimulator({ delayMs: 1, model });
  const engine = await simulator.listen();
  try {
    const result = { series: {} };
    for (const [name, bounds] of Object.entries(seriesOf(SIMULATED_BOUNDS))) {
      const gateway = await startGateway({
        id: `h39-simule-${name}`, port: PORT, engine, model, env: { ...argosClient(TOKENS.argos), ...usageOf({ modele: model }, bounds) },
      });
      try {
        await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 100 });
        result.series[name] = await simulatedSeries(simulator, gateway.url, name);
        if (bounds) result.voisine = await neighbour(simulator, gateway.url);
      } finally {
        await gateway.stop();
      }
      simulator.configure({ delayMs: 1, conduite: 'sain' });
    }
    return { ...result, ecarts: unexpectedBounds(result) };
  } finally {
    await simulator.close();
  }
}

/** What the engine states about itself and the model it holds: no name of another model. */
async function engineState(url, model) {
  const read = async (path) => (await fetch(url + path, { signal: AbortSignal.timeout(5000) })).json();
  const [{ version }, status, { models }] = [await read('/api/version'), await read('/api/status'), await read('/api/ps')];
  const loaded = models.find(({ name }) => name === model);
  return {
    version, cloud_desactive: status.cloud?.disabled === true,
    modele_en_vram: loaded ? Number((loaded.size_vram / loaded.size).toFixed(2)) : null, contexte: loaded?.context_length ?? null,
  };
}

async function realSeries(url, corpus, references, bounds = COMMON_BOUNDS) {
  const requests = [];
  for (const { id, ampleur, texte } of corpus.demandes) {
    for (const streamed of [false, true]) {
      const result = await ask(url, { text: texte }, streamed);
      requests.push({ demande: id, ampleur, ...result, cause: causeOf(result, references[id], bounds) });
      console.log(JSON.stringify(requests.at(-1)));
    }
  }
  return { bornes: bounds, ...describeTrial(requests), detail: requests };
}

const post = async (url, body, timeoutMs) => {
  const response = await fetch(url, { method: 'POST', signal: AbortSignal.timeout(timeoutMs), body: JSON.stringify(body) });
  if (!response.ok) throw new Error(`Moteur : statut ${response.status}`);
  return response.json();
};

/**
 * One gateway on a profile, then its series. The summary runs on the same profile: a single model stays loaded.
 *
 * @param options.warmed false for a profile the gateway cannot warm up, whose readiness never comes
 */
async function gatewaySeries({ name, engine, manifest, corpus, references, bounds, warmed = true }) {
  requireFreeMemory();
  const gateway = await startGateway({
    id: `h39-reel-${name}`, port: PORT, engine,
    env: { ...admittedStatuses, HEIMDALL_ENGINE_PROFILE_MANIFEST: manifest, HEIMDALL_ENGINE_INSTRUCTION: '', ...usageOf({ manifeste: manifest }, bounds) },
  });
  try {
    if (warmed) await untilReady(gateway.url, { timeoutMs: 600_000, pollMs: 500 });
    return await realSeries(gateway.url, corpus, references, bounds);
  } finally {
    await gateway.stop();
  }
}

/**
 * The same requests to the engine alone, then through each gateway, on the weights already present: the published manifest
 * first, then a manifest of the trial, whose context lets the requests reach the engine.
 */
async function real(corpus, manifest) {
  const published = readFileSync(manifest, 'utf8');
  const profile = embeddedProfile(published);
  const declared = declaredTokens(published);
  requireFreeMemory();
  const trial = join(workDir, 'h39-manifeste-essai.yaml');
  const engine = await startEngineProcess({ id: 'h39-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  try {
    const model = profile.modele;
    const { digest } = await requireModel(engine.url, model);
    const { system = '' } = await post(`${engine.url}/api/show`, { model }, 10_000);
    const startedAt = performance.now();
    await post(`${engine.url}/api/generate`, { model, stream: false, keep_alive: 300 }, 600_000);
    const result = {
      modele: { nom: model, empreinte: digest, strategie: profile.strategie, condense_declare: profile.condense_declare,
        runtime_declare: profile.condense_declare === null ? null : digest.startsWith(profile.condense_declare) },
      chargement_ms: Math.round(performance.now() - startedAt),
      moteur: { nom: 'Ollama', ...await engineState(engine.url, model) },
      jetons: { ...declared, instruction_octets: Buffer.byteLength(system.trim()), contexte_du_manifeste_d_essai: TRIAL_CONTEXT },
      references: {}, series: {},
    };
    for (const { id, texte } of corpus.demandes) {
      result.references[id] = await engineReference(engine.url, { model, text: texte, timeoutMs: REFERENCE_TIMEOUT_MS });
      console.log(id, JSON.stringify(result.references[id]));
    }
    writeFileSync(trial, trialManifest(profile, { contexte: TRIAL_CONTEXT, sortie: declared.sortie }));
    const common = { engine: engine.url, corpus, references: result.references };
    result.series.manifeste_publie = await gatewaySeries({ ...common, name: 'publie', manifest, warmed: false });
    for (const [name, bounds] of Object.entries(seriesOf(REAL_BOUNDS))) {
      result.series[name] = await gatewaySeries({ ...common, name, manifest: trial, bounds });
    }
    return result;
  } finally {
    rmSync(trial, { force: true });
    await engine.stop();
  }
}

/** Runs the real trial; a trial that cannot run is published undetermined. The full message only reaches the console. */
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
  if ((mode !== undefined && (mode !== 'reel' || !manifest)) || rest.length) throw new Error('Usage : node benchmarks/h39.mjs [reel <manifeste>]');
  // A profile the gateway refuses stops here: the published measures of an earlier trial stay as they are.
  if (mode) requireServable(embeddedProfile(readFileSync(resolve(manifest), 'utf8')));
  const corpus = JSON.parse(readFileSync(join(benchDir, 'corpus', 'raisonnement.json'), 'utf8'));
  // The path of the manifest belongs to the workstation: the published command does not hold it.
  const head = {
    date: new Date().toISOString(), commande: `node benchmarks/h39.mjs${mode ? ' reel <manifeste>' : ''}`, node: process.version,
    passerelle_empreinte: applicationDigest(), bornes_communes: COMMON_BOUNDS, bornes_de_l_essai: mode ? REAL_BOUNDS : SIMULATED_BOUNDS,
  };
  const result = mode
    ? { ...head, corpus: { id: corpus.id, demandes: corpus.demandes.length, empreinte: sha256(JSON.stringify(corpus.demandes)) }, ...await attempt(() => real(corpus, resolve(manifest))) }
    : { ...head, moteur: 'simulé', ...await simulated() };
  requireAnonymous(JSON.stringify(result));
  const output = OUTPUT(mode ? 'reel' : 'simule');
  mkdirSync(dirname(output), { recursive: true });
  writeAtomically(output, result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts?.length) throw new Error(`Mesures inattendues : ${result.ecarts.join(', ')}`);
}

await main();

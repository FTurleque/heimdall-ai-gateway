// Bounds of a generation usage (H-39): the same requests with the common bounds, then with bounds of their own.
//
//   node benchmarks/h39.mjs                    simulated engine: a wait and a stream beyond 30 s, an output beyond 4,000 code points
//   node benchmarks/h39.mjs reel <manifest>    an Ollama started by the bench, cloud disabled, on the runtime of an EMBEDDED profile
//                                              whose status the gateway admits: experimental, candidate or stable
//   node benchmarks/h39.mjs debits             pace of the streams of the published real trial, computed from its file
//
// The two settings take turns on each request, each behind its own gateway, on the same engine: a load that changes during
// the trial weighs on both.
//
// The result files hold codes, durations and lengths only: no request, instruction nor output. Tokens are fictitious and
// the requests synthetic. The real trial downloads nothing and reads the model directory that OLLAMA_MODELS names.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import {
  attempt, COMMON_BOUNDS, declaredTokens, engineReference, streamPaces, textOf, trialManifest, unexpectedBounds, usageEnvironment,
} from './src/bornes.mjs';
import { parameters, repoDir, workDir } from './src/config.mjs';
import { benchDir, sha256 } from './src/corpus.mjs';
import { requireEngineState, requireFreeMemory, withEngine } from './src/engine.mjs';
import { streamedGeneration } from './src/flux.mjs';
import { applicationDigest, argosClient, startGateway, untilReady } from './src/gateway.mjs';
import { generation } from './src/generation.mjs';
import { outcome } from './src/isolation.mjs';
import { admittedStatuses, embeddedProfile, requireServable } from './src/pieges.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { measureSettings, seriesOfSettings, withGateways } from './src/reglages.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

/** One gateway per setting; the published manifest is tried on the first port, before them. */
const PORTS = { communes: 18093, reglees: 18100 };
const TOKENS = { argos: 'jeton-fictif-argos-jeton-fictif-argos', jarvis: 'jeton-fictif-jarvis-jeton-fictif-jarvis' };
const USAGE = 'raisonnement';
/**
 * Bounds of the trials, not a recommendation: the owner chooses those of a real usage. The real total time stands above
 * the durations of the engine alone, and below the 5 minutes after which the server closes an idle connection.
 */
const SIMULATED_BOUNDS = { echeance_ms: 90_000, longueur: 8_000 };
const REAL_BOUNDS = { echeance_ms: 240_000, longueur: 8_000 };
const settingsOf = (bounds) => ({ communes: undefined, reglees: bounds });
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

async function simulatedCase(simulator, url, [cas, { delayMs = 1, fragmentMs = 0, longueur, flux = false, ...expected }], name) {
  // The obedient engine copies the text: the length of its output is the one of the request.
  simulator.configure({ delayMs, fragmentMs, conduite: 'obeissant' });
  const result = await ask(url, { instruction: 'Consigne synthétique.', text: textOf(longueur) }, flux);
  return { cas, longueur_du_moteur: longueur, attendu: expected[name], ...result, inferences: simulator.stats().recus };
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
  const start = (name, bounds) => startGateway({
    id: `h39-simule-${name}`, port: PORTS[name], engine, model, env: { ...argosClient(TOKENS.argos), ...usageOf({ modele: model }, bounds) },
  });
  try {
    return await withGateways(settingsOf(SIMULATED_BOUNDS), start, async (gateways) => {
      for (const { url } of Object.values(gateways)) await untilReady(url, { timeoutMs: 60_000, pollMs: 100 });
      const series = await measureSettings(gateways, Object.entries(CASES), (url, item, name) => simulatedCase(simulator, url, item, name));
      const result = { series, voisine: await neighbour(simulator, gateways.reglees.url) };
      return { ...result, ecarts: unexpectedBounds(result) };
    });
  } finally {
    await simulator.close();
  }
}

const post = async (url, body, timeoutMs) => {
  const response = await fetch(url, { method: 'POST', signal: AbortSignal.timeout(timeoutMs), body: JSON.stringify(body) });
  if (!response.ok) throw new Error(`Moteur : statut ${response.status}`);
  return response.json();
};

/**
 * Asks every request through one gateway per setting, on a profile. The summary runs on the same profile: a single model
 * stays loaded.
 *
 * @param options.settings bounds of each series, by name; the common ones when undefined
 * @param options.warmed false for a profile the gateway cannot warm up, whose readiness never comes
 */
function realSeries({ engine, manifest, corpus, references, settings, warmed = true }) {
  const start = async (name, bounds) => {
    requireFreeMemory();
    return startGateway({
      id: `h39-reel-${name}`, port: PORTS[name] ?? PORTS.communes, engine,
      env: { ...admittedStatuses, HEIMDALL_ENGINE_PROFILE_MANIFEST: manifest, HEIMDALL_ENGINE_INSTRUCTION: '', ...usageOf({ manifeste: manifest }, bounds) },
    });
  };
  return seriesOfSettings({
    settings, corpus, references, start,
    ready: async ({ url }) => { if (warmed) await untilReady(url, { timeoutMs: 600_000, pollMs: 500 }); },
    ask: async (url, { id, texte, streamed }) => {
      const result = await ask(url, { text: texte }, streamed);
      console.log(id, JSON.stringify(result));
      return result;
    },
  });
}

/**
 * The same requests to the engine alone, then through each gateway, on the weights already present: the published manifest
 * first, then a manifest of the trial, whose context lets the requests reach the engine.
 */
async function real(corpus, manifest) {
  const published = readFileSync(manifest, 'utf8');
  const profile = embeddedProfile(published);
  const declared = declaredTokens(published);
  const model = profile.modele;
  const trial = join(workDir, 'h39-manifeste-essai.yaml');
  return withEngine({ id: 'h39-ollama', models: [{ name: model }] }, async (engine) => {
    const { digest } = engine.models[model];
    const { system = '' } = await post(`${engine.url}/api/show`, { model }, 10_000);
    const startedAt = performance.now();
    await post(`${engine.url}/api/generate`, { model, stream: false, keep_alive: 300 }, 600_000);
    const result = {
      modele: { nom: model, empreinte: digest, strategie: profile.strategie, condense_declare: profile.condense_declare,
        runtime_declare: profile.condense_declare === null ? null : digest.startsWith(profile.condense_declare) },
      chargement_ms: Math.round(performance.now() - startedAt),
      moteur: { nom: 'Ollama', ...await requireEngineState(engine.url, model) },
      jetons: { ...declared, instruction_octets: Buffer.byteLength(system.trim()), contexte_du_manifeste_d_essai: TRIAL_CONTEXT },
      references: {}, series: {},
    };
    for (const { id, texte } of corpus.demandes) {
      result.references[id] = await engineReference(engine.url, { model, text: texte, timeoutMs: REFERENCE_TIMEOUT_MS });
      console.log(id, JSON.stringify(result.references[id]));
    }
    const common = { engine: engine.url, corpus, references: result.references };
    try {
      writeFileSync(trial, trialManifest(profile, { contexte: TRIAL_CONTEXT, sortie: declared.sortie }));
      result.series = {
        ...await realSeries({ ...common, manifest, settings: { manifeste_publie: undefined }, warmed: false }),
        ...await realSeries({ ...common, manifest: trial, settings: settingsOf(REAL_BOUNDS) }),
      };
    } finally {
      rmSync(trial, { force: true });
    }
    return result;
  });
}

/** Pace of each stream of the published trial, by series: it tells whether the engine ran alike in both. */
function printPaces() {
  const { date, series } = JSON.parse(readFileSync(OUTPUT('reel'), 'utf8'));
  if (!series) throw new Error('Essai réel publié indéterminé : aucun débit');
  const paces = Object.fromEntries(['communes', 'reglees'].map((name) => [name, streamPaces(series[name].detail)]));
  console.log(JSON.stringify({ releve: date, unite: 'fragments par seconde après le premier fragment', series: paces }, null, 1));
}

async function main() {
  const [mode, manifest, ...rest] = process.argv.slice(2);
  if (mode === 'debits' && manifest === undefined) {
    printPaces();
    return;
  }
  if ((mode !== undefined && (mode !== 'reel' || !manifest)) || rest.length) throw new Error('Usage : node benchmarks/h39.mjs [reel <manifeste> | debits]');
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

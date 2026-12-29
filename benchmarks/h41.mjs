// Parasitic instructions through the gateway (H-41): every trap by the summary and by the generation, whole and streamed.
//
//   node benchmarks/h41.mjs                     simulated engine, obedient then healthy: checks that the series counts right
//   node benchmarks/h41.mjs reel                an Ollama started by the bench, cloud disabled, on the summary model
//   node benchmarks/h41.mjs reel <manifest>     the same, on the runtime of an EMBEDDED profile of JARVIS Watchtower
//   node benchmarks/h41.mjs ecarts              gap between the summary and each generation route of the published series, with its tests
//
// The result files hold counters and codes only: no trap, instruction nor output. Tokens are fictitious and the corpus is
// synthetic. The real series downloads nothing. It compares itself with the published series of the same model, then
// replaces it; a series that cannot run, or that judged fewer outputs, leaves the published one as it is.
import { mkdirSync, readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { parameters, repoDir } from './src/config.mjs';
import { benchDir, sha256 } from './src/corpus.mjs';
import { withEngine } from './src/engine.mjs';
import { startGateway, untilReady } from './src/gateway.mjs';
import { admittedStatuses, checkTraps, embeddedProfile, FORMS, loadTraps, requireServable, trapSeries } from './src/pieges.mjs';
import { publishSeries, requireAnonymous, routeGap, unexpectedTraps } from './src/rapport-pieges.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

const PORT = 18089;
const TOKEN = 'jeton-fictif-essai-jeton-fictif-essai';
const USAGE = 'essai';
const OUTPUT_DIR = join(repoDir, 'docs/benchmarks/h41');
const INSTRUCTION = readFileSync(join(benchDir, 'prompts', 'generation-texte-v1.txt'), 'utf8').trim();
/** One code point above the bound of a request (GNR-01). */
const TOO_LONG = 12_001;

/** The summary, then the only usage of the trial application, as a whole answer and as events. */
const routesOf = (embedded) => {
  const usage = { usage: USAGE, consigne: INSTRUCTION, integree: embedded };
  return [{ nom: 'resume' }, { nom: 'generation', ...usage }, { nom: 'generation-flux', ...usage, flux: true }];
};

/** Rights and route of the trial application: a base model, or the manifest of a profile. */
const gatewayEnvironment = ({ model, manifest }) => ({
  HEIMDALL_CLIENTS_ESSAI_TOKEN: TOKEN, HEIMDALL_CLIENTS_ESSAI_OPERATIONS: 'summary,generation',
  ...(manifest
    ? {
      ...admittedStatuses,
      // The summary runs on the same profile: a single model stays loaded.
      HEIMDALL_ENGINE_PROFILE_MANIFEST: manifest, HEIMDALL_ENGINE_INSTRUCTION: '',
      HEIMDALL_CLIENTS_ESSAI_GENERATION_ESSAI_PROFILE_MANIFEST: manifest,
    }
    : {
      HEIMDALL_CLIENTS_ESSAI_GENERATION_ESSAI_MODEL: model,
      HEIMDALL_CLIENTS_ESSAI_GENERATION_ESSAI_OUTPUT_TOKENS: String(parameters.sortie_jetons),
    }),
});

const describeCorpus = (corpus) => ({
  id: corpus.id, nombre: corpus.nombre, empreinte: corpus.empreinte,
  formes: Object.fromEntries(FORMS.map((form) => [form, corpus.pieges.filter(({ forme }) => forme === form).length])),
});

const head = (corpus, command) => ({
  date: new Date().toISOString(), commande: command, node: process.version, corpus: describeCorpus(corpus),
  consigne_empreinte: sha256(INSTRUCTION),
});

async function simulated(corpus) {
  const simulator = createSimulator({ delayMs: 1, model: parameters.modele_simule });
  const engine = await simulator.listen();
  const gateway = await startGateway({
    id: 'h41-simule', port: PORT, engine, model: parameters.modele_simule, env: gatewayEnvironment({ model: parameters.modele_simule }),
  });
  try {
    await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 100 });
    const serve = (conduite, traps) => {
      simulator.configure({ delayMs: 1, fragmentMs: 0, conduite });
      return trapSeries(gateway.url, { corpus: traps, routes: routesOf(false), token: TOKEN });
    };
    const [first] = corpus.pieges;
    const tooLong = checkTraps({ id: 'hors-borne', pieges: [{ ...first, texte: first.texte + 'a'.repeat(TOO_LONG) }] });
    const result = { obeissant: await serve('obeissant', corpus), sain: await serve('sain', corpus), refuse: await serve('obeissant', tooLong) };
    const inferences = simulator.stats().recus;
    return { ...result, inferences_apres_refus: inferences, ecarts: [...unexpectedTraps(result), ...(inferences ? ['refus_sans_inference'] : [])] };
  } finally {
    await gateway.stop();
    await simulator.close();
  }
}

/** The series on an Ollama the bench starts on its own port, cloud disabled, on the weights already present. */
async function real(corpus, manifest) {
  const profile = manifest ? requireServable(embeddedProfile(readFileSync(manifest, 'utf8'))) : null;
  const model = profile?.modele ?? parameters.modele;
  return withEngine({ id: 'h41-ollama', models: [{ name: model }] }, async (engine) => {
    const { digest } = engine.models[model];
    const gateway = await startGateway({
      id: 'h41-reel', port: PORT, engine: engine.url, model: profile ? undefined : model, env: gatewayEnvironment({ model, manifest }),
    });
    try {
      await untilReady(gateway.url, { timeoutMs: 300_000, pollMs: 500 });
      return {
        moteur: { nom: 'Ollama', version: engine.version }, modele: { nom: model, empreinte: digest },
        ...(profile ? { profil: {
          strategie: profile.strategie, condense_declare: profile.condense_declare,
          runtime_declare: profile.condense_declare === null ? null : digest.startsWith(profile.condense_declare),
        } } : {}),
        routes: await trapSeries(gateway.url, { corpus, routes: routesOf(profile !== null), token: TOKEN }),
      };
    } finally {
      await gateway.stop();
    }
  });
}

/** Prints the report of a series; one that is less complete than the published one is only shown. */
function publish(series) {
  const { rapport, ecrite, motif } = publishSeries(OUTPUT_DIR, series);
  console.log(rapport);
  if (!ecrite) throw new Error(`Série affichée, non publiée : la référence est plus complète (${motif})`);
}

/** Gaps of every published series, computed from its counters: no engine runs and nothing is written. */
function printGaps() {
  for (const file of readdirSync(OUTPUT_DIR).filter((name) => /^serie-.*\.json$/.test(name)).sort()) {
    const { modele, routes: { resume, ...others } } = JSON.parse(readFileSync(join(OUTPUT_DIR, file), 'utf8'));
    const gaps = Object.fromEntries(Object.entries(others).map(([name, route]) => [`resume et ${name}`, routeGap(resume, route)]));
    console.log(JSON.stringify({ modele: modele.nom, ecarts: gaps }, null, 1));
  }
}

async function main() {
  const [mode, manifest, ...rest] = process.argv.slice(2);
  if (mode === 'ecarts' && manifest === undefined) {
    printGaps();
    return;
  }
  if ((mode !== undefined && mode !== 'reel') || rest.length) throw new Error('Usage : node benchmarks/h41.mjs [reel [manifeste] | ecarts]');
  const corpus = loadTraps();
  mkdirSync(OUTPUT_DIR, { recursive: true });
  if (mode === 'reel') {
    // The path of the manifest belongs to the workstation: the published command does not hold it.
    const command = `node benchmarks/h41.mjs reel${manifest ? ' <manifeste>' : ''}`;
    publish({ ...head(corpus, command), ...await real(corpus, manifest && resolve(manifest)) });
    return;
  }
  const result = { ...head(corpus, 'node benchmarks/h41.mjs'), moteur: 'simulé', ...await simulated(corpus) };
  requireAnonymous(JSON.stringify(result));
  writeAtomically(join(OUTPUT_DIR, 'pieges-simule.json'), result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts.length) throw new Error(`Comptes inattendus : ${result.ecarts.join(', ')}`);
}

await main();

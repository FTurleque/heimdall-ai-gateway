// Tokens of an instruction as the engine counts them (H-43).
//
//   node benchmarks/h43.mjs comptes <manifest>   an Ollama started by the bench, cloud disabled: the count of one text on an
//                                                instruction already in cache or not, and on one longer than the context
//   node benchmarks/h43.mjs reel <manifest>      the gateway, with the context the manifest publishes: requests deferred
//                                                until the count, then served up to the exact bound
//
// The result files hold codes, durations and counts only: no request, instruction nor output. The trial downloads nothing
// and reads the model directory that OLLAMA_MODELS names.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { attempt, declaredTokens, textOf, trialManifest, usageEnvironment } from './src/bornes.mjs';
import { ports, repoDir, workDir } from './src/config.mjs';
import { benchDir } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { applicationDigest, startGateway, untilReady } from './src/gateway.mjs';
import { generation } from './src/generation.mjs';
import { admittedStatuses, embeddedProfile } from './src/pieges.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { writeAtomically } from './src/store.mjs';

const OUTPUT = (name) => join(repoDir, 'docs/benchmarks/h43', `${name}.json`);
const PORT = 18099;
const USAGE = 'raisonnement';
const TOKEN = 'jeton-fictif-essai';
/** Bounds of the trial, not a recommendation: a request must not end at its deadline while the workstation is busy. */
const BOUNDS = { echeance_ms: 240_000, longueur: 8_000 };
/** Margin the gateway keeps for the chat template around one turn. */
const TEMPLATE_TOKENS = 64;
/** Fixed text of a measure. */
const PROBE = 'Ok';
const TIMEOUT_MS = 600_000;
/** The engine raises a smaller context to 2,048 tokens: only an instruction longer than that can exceed one. */
const SHORT_CONTEXTS = [2_048, 4_096];
/** Synthetic instructions, in code points, below the shortest context, between both and above the longest. */
const INSTRUCTIONS = [5_000, 15_000, 40_000];

const post = async (url, body) => {
  const response = await fetch(url, { method: 'POST', signal: AbortSignal.timeout(TIMEOUT_MS), body: JSON.stringify(body) });
  return { statut: response.status, corps: await response.json() };
};

/** Context the engine really loaded the model with, null when it holds none. */
async function loadedContext(engine, model) {
  const { models } = await (await fetch(`${engine}/api/ps`)).json();
  return models.find(({ name }) => name === model)?.context_length ?? null;
}

/** One request to the engine: its status, the tokens it counts and why it stopped. */
async function count(engine, model, text, { options, system, truncate } = {}) {
  const startedAt = performance.now();
  const { statut, corps } = await post(`${engine}/api/chat`, {
    model, stream: false, keep_alive: 300, ...(options ? { options } : {}), ...(truncate === undefined ? {} : { truncate }),
    messages: [...(system ? [{ role: 'system', content: system }] : []), { role: 'user', content: text }],
  });
  return { statut, jetons_demande: corps.prompt_eval_count ?? null, jetons: corps.eval_count ?? null, arret: corps.done_reason ?? null, ms: Math.round(performance.now() - startedAt) };
}

/** Starts an engine on the runtime of a manifest, then adds what a trial measures to what describes them. */
async function onEngine(manifest, measure) {
  const published = readFileSync(manifest, 'utf8');
  const profile = embeddedProfile(published);
  const { modele: model, condense_declare: declared } = profile;
  const corpus = JSON.parse(readFileSync(join(benchDir, 'corpus', 'raisonnement.json'), 'utf8'));
  requireFreeMemory();
  const engine = await startEngineProcess({ id: 'h43-ollama', port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory() } });
  try {
    const { digest } = await requireModel(engine.url, model);
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    const { corps: { system = '' } } = await post(`${engine.url}/api/show`, { model });
    const jetons = { ...declaredTokens(published), instruction_octets: Buffer.byteLength(system.trim()) };
    return {
      moteur: { nom: 'Ollama', version },
      modele: { nom: model, empreinte: digest, statut_declare: profile.statut, runtime_declare: declared === null ? null : digest.startsWith(declared) },
      jetons, ...await measure({ engine, model, corpus, profile, digest, jetons }),
    };
  } finally {
    await engine.stop();
  }
}

async function counts({ engine, model, corpus }) {
  const result = { cache: [], contexte_court: [], refus_de_tronquer: [] };
  // One output token is enough to read the count; the last request is the one of the gateway, without any option.
  const short = { num_predict: 1 };
  const [first, second] = corpus.demandes;
  for (const [cas, text, options] of [
    ['sonde, modèle chargé par elle', PROBE, short], ['sonde, instruction en cache', PROBE, short],
    ['autre texte', first.texte, short], ['sonde après un autre texte', PROBE, short],
    ['second texte', second.texte, short], ['second texte répété', second.texte, short],
    ['sonde sans option', PROBE, undefined],
  ]) {
    result.cache.push({ cas, octets: Buffer.byteLength(text), ...await count(engine.url, model, text, { options }) });
    console.log(JSON.stringify(result.cache.at(-1)));
  }
  // `truncate: false` asks the engine to refuse a request longer than the context, which it otherwise shortens.
  result.refus_de_tronquer.push({ cas: 'instruction du profil', contexte_charge: await loadedContext(engine.url, model), ...await count(engine.url, model, PROBE, { truncate: false }) });
  console.log(JSON.stringify(result.refus_de_tronquer.at(-1)));
  // A `system` message stands for the instruction of the runtime, which it replaces: same place in the template of the model.
  for (const contexte of SHORT_CONTEXTS) {
    for (const longueur of INSTRUCTIONS) {
      for (const [series, truncate] of [[result.contexte_court, undefined], [result.refus_de_tronquer, false]]) {
        const measured = await count(engine.url, model, PROBE, { options: { ...short, num_ctx: contexte }, system: textOf(longueur), truncate });
        series.push({ contexte_demande: contexte, contexte_charge: await loadedContext(engine.url, model), instruction_octets: longueur, ...measured });
        console.log(JSON.stringify(series.at(-1)));
      }
    }
  }
  return result;
}

/** Asks one generation and keeps its outcome. */
async function ask(url, text) {
  const { issue, statut, ms, points_de_code } = await generation(url, { token: TOKEN, body: { usage: USAGE, text }, timeoutMs: TIMEOUT_MS });
  return { octets: Buffer.byteLength(text), issue, statut, ms: Math.round(ms), points_de_code };
}

/** Count the gateway logged for a profile, null without one. */
const loggedCount = (output, id) => {
  const line = new RegExp(String.raw`profile instruction counted: profile=${id} version=0 tokens=(\d+)`).exec(output);
  return line ? Number(line[1]) : null;
};

/**
 * One gateway: the summaries run on a profile, the usage on the same one or on another of the same runtime, which the
 * gateway has not counted when the usage is first asked for.
 */
async function gatewaySeries({ engine, corpus, jetons, summary, usage }) {
  const gateway = await startGateway({
    id: `h43-reel-${usage.id}`, port: PORT, engine: engine.url,
    env: {
      ...admittedStatuses, HEIMDALL_ENGINE_PROFILE_MANIFEST: summary.file, HEIMDALL_ENGINE_INSTRUCTION: '',
      ...usageEnvironment({ alias: 'jarvis', usage: USAGE, token: TOKEN, route: { manifeste: usage.file }, bounds: BOUNDS }),
    },
  });
  try {
    const prete_ms = await untilReady(gateway.url, { timeoutMs: TIMEOUT_MS, pollMs: 500 });
    const first = corpus.demandes[0].texte;
    const demandes = [await ask(gateway.url, first)];
    // 429: the next request waited longer than its queue allows, behind the measure.
    while ([503, 429].includes(demandes.at(-1).statut) && demandes.length < 100) {
      await sleep(500);
      demandes.push(await ask(gateway.url, first));
    }
    const jetons_comptes = loggedCount(gateway.output(), usage.id);
    if (jetons_comptes === null) throw new Error('Aucun compte dans le journal de la passerelle');
    const place = jetons.contexte - jetons.sortie - TEMPLATE_TOKENS - jetons_comptes;
    for (const text of [textOf(place), textOf(place + 1)]) demandes.push(await ask(gateway.url, text));
    demandes.forEach((demande) => console.log(JSON.stringify(demande)));
    return { prete_ms, jetons_comptes, octets_restants: place, differees: demandes.filter(({ statut }) => statut === 503 || statut === 429).length, demandes };
  } finally {
    await gateway.stop();
  }
}

/** The trial states its own manifest: a status that the gateway admits, and the digest of the runtime the engine holds. */
async function served({ profile, digest, jetons, ...common }) {
  const manifests = ['essai', 'essai-usage'].map((id) => {
    const file = join(workDir, `h43-${id}.yaml`);
    writeFileSync(file, trialManifest({ ...profile, statut: 'experimental', condense_declare: digest }, { ...jetons, id }));
    return { id, file };
  });
  try {
    const [summary, usage] = manifests;
    return {
      passerelle_empreinte: applicationDigest(), bornes_de_l_essai: BOUNDS,
      meme_profil: await gatewaySeries({ ...common, jetons, summary, usage: summary }),
      autre_profil: await gatewaySeries({ ...common, jetons, summary, usage }),
    };
  } finally {
    manifests.forEach(({ file }) => rmSync(file, { force: true }));
  }
}

const MODES = { comptes: counts, reel: served };

async function main() {
  const [mode, manifest, ...rest] = process.argv.slice(2);
  if (!Object.hasOwn(MODES, mode ?? '') || !manifest || rest.length) throw new Error('Usage : node benchmarks/h43.mjs comptes|reel <manifeste>');
  const result = {
    date: new Date().toISOString(), commande: `node benchmarks/h43.mjs ${mode} <manifeste>`, node: process.version,
    ...await attempt(() => onEngine(resolve(manifest), MODES[mode])),
  };
  requireAnonymous(JSON.stringify(result));
  const output = OUTPUT(mode);
  mkdirSync(dirname(output), { recursive: true });
  writeAtomically(output, result);
}

await main();

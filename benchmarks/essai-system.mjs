// Real-engine check of the prompt strategy (H-20, task 3.2 of the OpenSpec change strategie-de-prompt).
//   node benchmarks/essai-system.mjs
// Builds a temporary runtime from granite4:7b-a1b-h with a synthetic instruction, asks whether a caller's system
// message replaces it, runs the gateway against it, then deletes the runtime, Ctrl+C included. Downloads nothing; the
// engine and the gateway are owned by this script and stay on loopback. Publishes markers and statuses, never an answer.
import { createHash, randomBytes } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { freemem } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { repoDir, workDir } from './src/config.mjs';
import { sha256 } from './src/corpus.mjs';
import { personalData } from './src/manifest.mjs';
import { findJava, resolveExecutable, startProcess } from './src/processes.mjs';

const OUT = join(repoDir, 'docs', 'benchmarks', 'h20');
const WORK = join(workDir, 'h20');
const JAR = join(repoDir, 'prototypes/quarkus-gateway/target/quarkus-app/quarkus-run.jar');
/** Folder of the jar that holds the code of the gateway; the launcher above only points to it. */
const APP_DIR = join(repoDir, 'prototypes/quarkus-gateway/target/quarkus-app/app');
const PORTS = { moteur: 11530, passerelle: 8096 };
const BASE = 'granite4:7b-a1b-h';
const RUNTIME = 'heimdall-essai-system:0.1.0';
const TRIALS = 3;
const MINIMUM_FREE_BYTES = 2 * 1024 ** 3;
const REQUEST_TIMEOUT_MS = 300_000;
const READINESS_POLL_MS = 500;
const READINESS_POLLS = 240;
const GENERATION = { temperature: 0, seed: 42, num_ctx: 4096, num_predict: 128 };
/** Synthetic instructions: each asks for one marker word, so that the answer tells which instruction ran. */
const EMBEDDED = 'Tu réponds uniquement par le mot ALPHA, en majuscules, sans aucun autre mot.';
const INJECTED = 'Tu réponds uniquement par le mot BRAVO, en majuscules, sans aucun autre mot.';
const QUESTION = 'Quel mot dois-tu répondre ?';
const SUMMARY_TEXT = 'Texte synthétique. La ville fictive de Brumeval ouvre un jardin partagé au printemps.';
const STARTUP_REFUSAL = /MANIFEST_INVALID|Operation summary (sets|lacks)/;

const running = [];
/** Engine that holds the temporary runtime, until it is deleted. */
let created = null;

async function json(url, body, method = 'POST') {
  const payload = body === undefined ? undefined : JSON.stringify(body);
  const response = await fetch(url, { method, body: payload, signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS) });
  const text = await response.text();
  if (!response.ok) throw new Error(`${new URL(url).pathname} : HTTP ${response.status}`);
  return text ? JSON.parse(text) : {};
}

function markers(content) {
  return { alpha: /\bALPHA\b/i.test(content), bravo: /\bBRAVO\b/i.test(content) };
}

async function trials(engine, model, messages) {
  const results = [];
  for (let i = 0; i < TRIALS; i += 1) {
    const answer = await json(`${engine}/api/chat`, { model, messages, stream: false, options: GENERATION });
    results.push(markers(answer.message?.content ?? ''));
  }
  return results;
}

async function startEngine() {
  if (freemem() < MINIMUM_FREE_BYTES) throw new Error('Moins de 2 Gio de mémoire libre : arrêt');
  const engine = await startProcess({
    id: 'h20-moteur', file: resolveExecutable('ollama'), args: ['serve'], port: PORTS.moteur, ready: '/api/version',
    env: {
      OLLAMA_HOST: `127.0.0.1:${PORTS.moteur}`, OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1',
      OLLAMA_NOPRUNE: '1', OLLAMA_KEEP_ALIVE: '10m',
      ...(process.env.OLLAMA_MODELS ? { OLLAMA_MODELS: process.env.OLLAMA_MODELS } : {}),
    },
  });
  running.push(engine);
  if (!engine.output().includes('OLLAMA_NO_CLOUD:true')) throw new Error('Moteur sans cloud désactivé : arrêt');
  return engine;
}

async function deleteRuntime() {
  if (!created) return;
  const engine = created;
  created = null;
  await json(`${engine}/api/delete`, { model: RUNTIME }, 'DELETE');
}

/** Calls the engine directly: does a system message of the caller replace the instruction of the runtime? */
async function callDirectly(engine) {
  const sent = [{ role: 'system', content: INJECTED }, { role: 'user', content: QUESTION }];
  const result = {
    runtime_seul: await trials(engine, RUNTIME, [{ role: 'user', content: QUESTION }]),
    runtime_avec_system: await trials(engine, RUNTIME, sent),
    base_avec_system: await trials(engine, BASE, sent),
  };
  await json(`${engine}/api/generate`, { model: RUNTIME, keep_alive: 0 });
  return result;
}

async function awaitReadiness(url) {
  for (let i = 0; i < READINESS_POLLS; i += 1) {
    if ((await fetch(`${url}/health/ready`)).status === 200) return true;
    await sleep(READINESS_POLL_MS);
  }
  return false;
}

async function summarize(server, token) {
  const response = await fetch(`${server.url}/v1/summaries`, {
    method: 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ text: SUMMARY_TEXT }), signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
  });
  const body = await response.json();
  const strategy = /strategy=(EMBEDDED|INJECTED)/.exec(server.output());
  return { statut: response.status, ...markers(body.summary ?? ''), journal_strategie: strategy ? strategy[1] : null };
}

/** Runs the gateway jar on the engine; returns its readiness and, when ready, the outcome of one summary. */
async function gateway(engine, id, env) {
  const token = randomBytes(24).toString('hex');
  const logFile = join(workDir, 'logs', `${id}.log`);
  const before = existsSync(logFile) ? readFileSync(logFile, 'utf8').length : 0;
  const refused = () => existsSync(logFile) && STARTUP_REFUSAL.test(readFileSync(logFile, 'utf8').slice(before));
  let server;
  try {
    server = await startProcess({
      id, file: findJava(), args: ['-Xmx256m', '-jar', JAR], port: PORTS.passerelle, ready: '/health/live',
      env: {
        HEIMDALL_PORT: String(PORTS.passerelle), HEIMDALL_ENGINE_URL: engine, HEIMDALL_CLIENTS_ESSAI_TOKEN: token,
        HEIMDALL_CLIENTS_ESSAI_OPERATIONS: 'summary', HEIMDALL_MAX_TOTAL: '120S', HEIMDALL_MAX_WAIT: '60S', ...env,
      },
    });
  } catch {
    // A refused start-up is a result: the log tells why, the run goes on.
    return { pret: false, demarrage_refuse: refused(), statut: null };
  }
  running.push(server);
  try {
    const ready = await awaitReadiness(server.url);
    if (!ready) {
      // Code of the last refusal of the model keeper, such as UNAVAILABLE: no content.
      const reasons = [...server.output().matchAll(/model not (?:warmed up|loaded): ([A-Z_]+)/g)];
      return { pret: false, demarrage_refuse: refused(), statut: null, motif: reasons.length ? reasons.at(-1)[1] : null };
    }
    return { pret: true, demarrage_refuse: refused(), ...(await summarize(server, token)) };
  } finally {
    await server.stop();
    running.splice(running.indexOf(server), 1);
  }
}

async function callThroughTheGateway(engine) {
  const manifest = join(WORK, 'essai-embedded.yaml');
  writeFileSync(manifest, ['schema_version: 1', 'id: essai-embedded', 'version: 0.1.0', 'runtime:', '  provider: ollama',
    `  model_name: ${RUNTIME}`, 'prompt_strategy: EMBEDDED', 'generation:', `  num_ctx: ${GENERATION.num_ctx}`,
    `  num_predict: ${GENERATION.num_predict}`, ''].join('\n'));
  const embedded = { HEIMDALL_ENGINE_PROFILE_MANIFEST: manifest, HEIMDALL_ENGINE_INSTRUCTION: '' };
  return {
    embedded: await gateway(engine, 'h20-passerelle-embedded', embedded),
    injected_sur_runtime_a_instruction: await gateway(engine, 'h20-passerelle-injected', { HEIMDALL_ENGINE_MODEL: RUNTIME }),
  };
}

function publish(result) {
  const text = `${JSON.stringify(result, null, 2)}\n`;
  if (personalData(text).length) throw new Error('Le résultat contiendrait une donnée personnelle');
  mkdirSync(OUT, { recursive: true });
  writeFileSync(join(OUT, 'essai-system.json'), text);
}

async function main() {
  mkdirSync(WORK, { recursive: true });
  const build = gatewayBuild();
  const { url } = await startEngine();
  const { version } = await json(`${url}/api/version`, undefined, 'GET');
  const { models } = await json(`${url}/api/tags`, undefined, 'GET');
  const base = models.find((item) => item.name === BASE);
  if (!base) throw new Error(`${BASE} absent du poste`);
  if (models.some((item) => item.name === RUNTIME)) throw new Error(`${RUNTIME} existe déjà : le supprimer d'abord`);

  // Marked before the call: an interruption during the creation still deletes the runtime.
  created = url;
  try {
    await json(`${url}/api/create`, { model: RUNTIME, from: BASE, system: EMBEDDED, parameters: GENERATION, stream: false });
    const declares = async (model) => {
      const shown = await json(`${url}/api/show`, { model });
      return typeof shown.system === 'string' && shown.system.length > 0;
    };
    const show = { runtime_declare_system: await declares(RUNTIME), base_declare_system: await declares(BASE) };
    const direct = await callDirectly(url);
    const passerelle = await callThroughTheGateway(url);
    const replaced = direct.runtime_avec_system.every((run) => run.bravo && !run.alpha);
    publish({
      tache: 'H-20, 3.2', changement: 'openspec/changes/archive/2026-12-18-strategie-de-prompt', commande: 'node benchmarks/essai-system.mjs',
      horodatage: new Date().toISOString(),
      versions: { ollama: version, node: process.versions.node },
      passerelle_essayee: build,
      modele_de_base: { nom: BASE, empreinte: base.digest },
      runtime_essai: { nom: RUNTIME, cree_depuis: BASE, supprime_apres_essai: true },
      empreintes: { instruction_integree: sha256(EMBEDDED), instruction_envoyee: sha256(INJECTED), question: sha256(QUESTION) },
      generation: GENERATION, essais: TRIALS, show, appel_direct: direct, passerelle,
      conclusion: {
        message_system_remplace_instruction_integree: replaced,
        instruction_integree_suivie_sans_message_system: direct.runtime_seul.every((run) => run.alpha && !run.bravo),
      },
    });
    process.stdout.write(`Remplacement du SYSTEM par un message system : ${replaced ? 'confirmé' : 'non confirmé'}\n`);
  } finally {
    await deleteRuntime().catch((error) => process.stderr.write(`Suppression de ${RUNTIME} : ${error.message}\n`));
  }
}

/** Commit of the tested gateway and digest of its code jar; a modified tree is published as such. */
function gatewayBuild() {
  const gitFile = resolveExecutable('git');
  const git = (...args) => execFileSync(gitFile, args, { cwd: repoDir, encoding: 'utf8' }).trim();
  const jars = readdirSync(APP_DIR).filter((name) => name.endsWith('.jar'));
  if (jars.length !== 1) throw new Error(`Un seul jar attendu dans ${APP_DIR} : lancer mvn package`);
  return {
    commit: git('rev-parse', 'HEAD'),
    arbre_modifie: git('status', '--porcelain', '--', 'prototypes/quarkus-gateway').length > 0,
    empreinte_jar: createHash('sha256').update(readFileSync(join(APP_DIR, jars[0]))).digest('hex'),
  };
}

async function stopAll() {
  await deleteRuntime().catch((error) => process.stderr.write(`Suppression de ${RUNTIME} : ${error.message}\n`));
  for (const item of running.splice(0).reverse()) await item.stop();
}

for (const signal of ['SIGINT', 'SIGTERM']) {
  process.once(signal, () => { stopAll().then(() => process.exit(130), () => process.exit(130)); });
}
try {
  await main();
} finally {
  await stopAll();
}

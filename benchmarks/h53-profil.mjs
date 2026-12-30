// Condition of ARCH-016: the delivered Compose profile, behind its relay, serves the models and profiles of the reference
// profile to synthetic clients, on the real port 8085, under its own project `heimdall-h53`.
//
//   node benchmarks/h53-profil.mjs preparer <manifest>   image of the gateway and the three models copied into its volume
//   node benchmarks/h53-profil.mjs essayer <manifest>    three operations (EGR-01-S3), MOT-08-S1 to S4, common load (MOT-07);
//                                                        the stack stays up
//   node benchmarks/h53-profil.mjs retour                MOT-08-S4 once that Ollama runs again, then removes the project
//   node benchmarks/h53-profil.mjs retirer               removes the project, its volumes and its image
//   node benchmarks/h53-profil.mjs sortie <manifest>     egress trial of H-54 (EGR-01-S1 to S3) after `preparer`, then with the
//                                                        network of the gateway made non-internal; report in docs/benchmarks/h54,
//                                                        stack removed; exit code 0 passed, 1 failed, 2 undetermined
//
// `sortie` accepts the Ollama of the workstation running with no model loaded: its trial does not ask that engine anything.
//
// The condition is met only with the Ollama of the workstation stopped. The script never stops it: when it runs with no model
// loaded, `essayer` goes on, records it in the report, and the access control then names the address of that engine.
//
// `preparer` expects `mvnw package` and reads the model directory that H53_MODELS_DIR names, that of the native engine by
// default. Nothing is downloaded. The manifest of the generation profile is only read. The report holds outcomes,
// counters, durations, memory and digests: no token, text, output nor vector.
import { copyFileSync, existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { exitCodeOf } from './acces.mjs';
import { setTimeout as sleep } from 'node:timers/promises';
import { checkAccess, COMPOSE_FILE } from './src/acces.mjs';
import { trialManifest } from './src/bornes.mjs';
import { parameters, repoDir, workDir } from './src/config.mjs';
import { loadCorpus } from './src/corpus.mjs';
import { runCompose, runDocker } from './src/docker.mjs';
import { egressRecipe, operationStatuses } from './src/essai-sortie.mjs';
import { applicationDigest, untilReady } from './src/gateway.mjs';
import { gpu } from './src/manifest.mjs';
import { differences, publishedCounts, receivedCounts } from './src/mesures.mjs';
import { readinessOver } from './src/observation.mjs';
import { embeddedProfile, requireServable } from './src/pieges.mjs';
import { portOpen, startSampler } from './src/processes.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import {
  askPermitted, commonLoad, countsBetween, CYCLE, describeClients, firstAccess, late, loadSources, OPERATOR, referenceProperties,
  requestOf, throughGateway, tokenOf,
} from './src/reference.mjs';
import { writeAtomically } from './src/store.mjs';

const PROJECT = 'heimdall-h53';
const IMAGE = `heimdall-gateway:${PROJECT}`;
const URL_GATEWAY = 'http://127.0.0.1:8085';
const PORTS = { passerelle: 8085, ollama_du_poste: 11434 };
/** Version of the engine image, which names the vector space of the trial. */
const ENGINE_VERSION = '0.40.21';
const VECTORS = 'nomic-embed-text:latest';
const BATCH_SIZE = 16;
const ARTICLE_SIZE = 2_000;
const LOAD = { durationMs: 180_000, pauseMs: 1_000 };
const CARD_BUSY_MIB = 2_500;
const WORK = join(workDir, 'h53-profil');
const PROFILES = join(WORK, 'profils');
const CLIENTS = join(WORK, 'clients.properties');
const REPORT = join(repoDir, 'docs/benchmarks/h53/profil-reference.json');
const EGRESS_REPORT = join(repoDir, 'docs/benchmarks/h54/essai-compose.json');

const forward = (path) => path.replaceAll('\\', '/');
const modelsDir = () => process.env.H53_MODELS_DIR ?? join(homedir(), '.ollama', 'models');
const env = () => ({
  ...process.env, COMPOSE_DISABLE_ENV_FILE: '1', HEIMDALL_VERSION: PROJECT, HEIMDALL_CLIENTS_FILE: forward(CLIENTS),
  HEIMDALL_MODELS_DIR: forward(modelsDir()), HEIMDALL_PROFILES_DIR: forward(PROFILES),
});
function compose(args, { allowFailure = false } = {}) {
  const run = runCompose({ file: COMPOSE_FILE, project: PROJECT }, args, { env: env() });
  if (run.status !== 0 && !allowFailure) throw new Error(`docker compose ${args.slice(0, 3).join(' ')} : ${run.stderr.slice(-600)}`);
  return run.stdout;
}
const inEngine = (args) => compose(['exec', '-T', 'ollama', ...args]);

/** Writes the clients file and the manifests of the trial: the shared profile, as published, and one the engine lacks. */
function writeSettings(manifest) {
  mkdirSync(PROFILES, { recursive: true });
  copyFileSync(manifest, join(PROFILES, 'profil.yaml'));
  writeFileSync(join(PROFILES, 'absent.yaml'), trialManifest(
    { modele: 'modele-absent-essai:0', statut: 'experimental', condense_declare: '0'.repeat(12) }, { contexte: 8_192, sortie: 512, id: 'absent' },
  ));
  writeFileSync(CLIENTS, referenceProperties({
    manifest: '/run/heimdall/profiles/profil.yaml', absent: '/run/heimdall/profiles/absent.yaml', vectorModel: VECTORS, version: ENGINE_VERSION,
  }));
}

function remove() {
  if (existsSync(CLIENTS)) compose(['--profile', 'outils', 'down', '--volumes', '--remove-orphans', '--timeout', '5']);
  if (runDocker(['image', 'inspect', IMAGE]).status === 0) runDocker(['image', 'rm', IMAGE]);
  rmSync(WORK, { recursive: true, force: true });
}

async function cardUse() {
  const card = gpu()?.[0]?.memoire_utilisee_mio;
  if (card === undefined) throw new Error('Indéterminé : carte graphique illisible');
  return card;
}

async function prepare(manifest) {
  if (existsSync(WORK) || runDocker(['ps', '-a', '--quiet', '--filter', `name=^${PROJECT}([-_]|$)`]).stdout.trim()) {
    throw new Error(`Le projet ${PROJECT} existe déjà : rien n'est lancé`);
  }
  const profile = requireServable(embeddedProfile(readFileSync(manifest, 'utf8')));
  writeSettings(manifest);
  compose(['build', 'heimdall']);
  const loads = {};
  for (const model of [parameters.modele, VECTORS, profile.modele]) {
    const startedAt = performance.now();
    const output = compose(['--profile', 'outils', 'run', '--rm', '--no-deps', '--pull', 'never', '-T', 'chargement-poids', 'node', '/outil/charger-poids.mjs', '/source', '/cible', model]);
    loads[model] = { duree_ms: Math.round(performance.now() - startedAt), issue: output.trim().split('\n').at(-1) };
    console.log(model, JSON.stringify(loads[model]));
  }
  writeFileSync(join(WORK, 'preparation.json'), JSON.stringify(loads));
}

/** Digest the engine of the profile lists for each model, by its first twelve characters. */
function engineModels() {
  return Object.fromEntries(inEngine(['ollama', 'list']).split(/\r?\n/).slice(1).filter(Boolean)
    .map((line) => line.split(/\s+/)).map(([name, digest]) => [name, digest]));
}

/** Memory of a container as its cgroup counts it, against its limit. */
function containerMemory(service) {
  const [limit, peak, events] = ['memory.max', 'memory.peak', 'memory.events']
    .map((file) => compose(['exec', '-T', service, 'cat', `/sys/fs/cgroup/${file}`]).trim());
  return {
    limite_mio: Math.round(Number(limit) / 2 ** 20), pic_mio: Math.round(Number(peak) / 2 ** 20),
    arrets_pour_memoire: Number(/^oom_kill (\d+)$/m.exec(events)?.[1] ?? Number.NaN),
  };
}

async function counters() {
  const response = await fetch(`${URL_GATEWAY}/v1/metrics`, { headers: { authorization: `Bearer ${tokenOf(OPERATOR)}` }, signal: AbortSignal.timeout(5000) });
  return publishedCounts(await response.json());
}

/** One generation as a stream: when the first bytes and the last ones arrived, and in how many reads. */
async function stream({ abortAfterFirst = false } = {}) {
  const startedAt = performance.now();
  const control = new AbortController();
  const { path, body } = requestOf('generation');
  const response = await fetch(URL_GATEWAY + path, {
    method: 'POST', signal: AbortSignal.any([control.signal, AbortSignal.timeout(120_000)]), body: JSON.stringify(body),
    headers: { authorization: `Bearer ${tokenOf('argos')}`, 'content-type': 'application/json', accept: 'text/event-stream' },
  });
  let [first, reads, done] = [null, 0, false];
  try {
    for await (const chunk of response.body) {
      first ??= Math.round(performance.now() - startedAt);
      reads += 1;
      done ||= /^event: ?done$/m.test(Buffer.from(chunk).toString('utf8'));
      if (abortAfterFirst) control.abort();
    }
  } catch (error) {
    if (!abortAfterFirst) throw error;
  }
  return { statut: response.status, premiers_octets_ms: first, fin_ms: Math.round(performance.now() - startedAt), lectures: reads, terminee: done };
}

/** A stream left after its first bytes: the gateway must see the departure through the relay, then serve the next one. */
async function cancellation() {
  const before = await counters();
  const left = await stream({ abortAfterFirst: true });
  await sleep(3000);
  const counted = countsBetween(before, await counters());
  const next = await throughGateway(URL_GATEWAY)('generation');
  return { abandon: left, compteurs: counted, demande_suivante: next };
}

/** Each change of model, twice: the load then the loaded model, with what the engine holds (MOT-07-S2). */
async function modelChanges() {
  const send = throughGateway(URL_GATEWAY);
  const steps = [];
  for (const [index, operation] of CYCLE.entries()) {
    const froid = await send(operation);
    const chaud = await send(operation);
    steps.push({
      de: CYCLE[index - 1] ?? null, vers: operation, froid, chaud, echeance_depassee: late(froid) || late(chaud),
      en_memoire: inEngine(['ollama', 'ps']).split(/\r?\n/).slice(1).filter(Boolean)
        .map((line) => { const [modele, , memoire, processeur, contexte] = line.split(/\s{2,}/); return { modele, memoire, processeur, contexte }; }),
      carte_utilisee_mio: await cardUse(),
    });
  }
  return steps;
}

async function commonCharge() {
  const { articles } = loadCorpus();
  const pieces = articles.filter(({ taille }) => taille <= ARTICLE_SIZE).map(({ texte }) => texte);
  const sources = loadSources({
    article: articles.find(({ taille }) => taille === ARTICLE_SIZE).texte,
    batch: Array.from({ length: BATCH_SIZE }, (_, index) => pieces[index % pieces.length]),
  });
  for (const operation of ['generation', 'vectors', 'summary']) await firstAccess(() => throughGateway(URL_GATEWAY)(operation));
  const before = await counters();
  const sampler = startSampler();
  const memory = [];
  const timer = setInterval(() => { if (sampler.latest.vram_mio !== null) memory.push(sampler.latest.vram_mio); }, 1_000);
  try {
    const [results, readiness] = await Promise.all([
      commonLoad(URL_GATEWAY, sources, LOAD), readinessOver(URL_GATEWAY, { durationMs: LOAD.durationMs, pollMs: 1_000 }),
    ]);
    await sleep(2000);
    return {
      duree_ms: LOAD.durationMs, pause_ms: LOAD.pauseMs, ...describeClients(results), disponibilite: readiness,
      ecarts_avec_les_compteurs: differences(receivedCounts(results), countsBetween(before, await counters())),
      carte_mio: memory.length ? { min: Math.min(...memory), max: Math.max(...memory) } : null,
    };
  } finally {
    clearInterval(timer);
    sampler.stop();
  }
}

function publish(report, file = REPORT) {
  requireAnonymous(JSON.stringify(report));
  mkdirSync(dirname(file), { recursive: true });
  writeAtomically(file, report);
}

async function loadedOnWorkstation() {
  const response = await fetch(`http://127.0.0.1:${PORTS.ollama_du_poste}/api/ps`, { signal: AbortSignal.timeout(5000) });
  return (await response.json()).models.length;
}

/** The volume is prepared, the port and the card are free; gives whether the Ollama of the workstation runs. */
async function requireFreeHost() {
  if (!existsSync(join(WORK, 'preparation.json'))) throw new Error('Lancer d’abord « preparer »');
  if (await portOpen(PORTS.passerelle)) throw new Error(`Indéterminé : le port ${PORTS.passerelle} (passerelle) est occupé`);
  const native = await portOpen(PORTS.ollama_du_poste);
  if (native && await loadedOnWorkstation() > 0) throw new Error('Indéterminé : l’Ollama du poste a un modèle chargé');
  const used = await cardUse();
  if (used > CARD_BUSY_MIB) throw new Error(`Indéterminé : ${used} Mio déjà occupés sur la carte, au-delà de ${CARD_BUSY_MIB}`);
  return native;
}

async function essay(manifest) {
  const native = await requireFreeHost();
  const profile = requireServable(embeddedProfile(readFileSync(manifest, 'utf8')));
  writeSettings(manifest);
  const report = {
    date: new Date().toISOString(), commande: 'node benchmarks/h53-profil.mjs essayer <manifeste>', node: process.version,
    passerelle_empreinte: applicationDigest(), docker: runDocker(['version', '--format', '{{.Server.Version}}']).stdout.trim(),
    ollama_du_poste: native ? 'en marche, aucun modèle chargé' : 'arrêté',
    profil: { nom: profile.nom, modele: profile.modele, statut: profile.statut, strategie: profile.strategie },
    chargement_des_poids: JSON.parse(readFileSync(join(WORK, 'preparation.json'), 'utf8')), carte_avant: gpu(),
  };
  const step = async (name, measure) => {
    report[name] = await measure();
    publish(report);
    console.log(name, JSON.stringify(report[name]).slice(0, 600));
  };
  compose(['up', '-d', '--wait', '--no-build', '--pull', 'never', 'heimdall']);
  report.passerelle_prete_ms = await untilReady(URL_GATEWAY, { timeoutMs: 900_000, pollMs: 500 });
  await step('moteur', () => ({
    version: /\b\d{1,3}\.\d{1,3}\.\d{1,3}\b/.exec(inEngine(['ollama', '--version']))?.[0] ?? null, modeles: engineModels(),
  }));
  await step('premier_acces', async () => {
    const access = {};
    for (const operation of ['generation', 'vectors', 'summary']) access[operation] = await firstAccess(() => throughGateway(URL_GATEWAY)(operation));
    return access;
  });
  // EGR-01-S3: a summary, a batch of vectors and a generation, each answered 200.
  await step('operations', () => askPermitted(URL_GATEWAY));
  await step('flux', stream);
  await step('annulation', cancellation);
  await step('mot_08', async () => ({
    application: await checkAccess({ project: PROJECT, token: tokenOf('argos'), env: env() }),
    moyen_retire_reseau_du_moteur: await checkAccess({ project: PROJECT, network: `${PROJECT}_inference`, env: env() }),
  }));
  await step('changements_de_modele', modelChanges);
  await step('charge_commune', commonCharge);
  await step('ressources', () => Object.fromEntries(['ollama', 'heimdall', 'relais'].map((service) => [service, containerMemory(service)])));
}

/** Recreates engine, gateway and relay with an override of the profile: the networks only change once removed. */
function recreateWith(override) {
  compose(['down', '--remove-orphans', '--timeout', '5']);
  const run = runCompose(
    { file: [COMPOSE_FILE, override], project: PROJECT }, ['up', '-d', '--wait', '--no-build', '--pull', 'never', 'heimdall'], { env: env() },
  );
  if (run.status !== 0) throw new Error(`Profil avec le défaut volontaire : ${run.stderr.slice(-600)}`);
}

async function egress(manifest) {
  await requireFreeHost();
  writeSettings(manifest);
  // The fault leaves the network of the gateway non-internal: the stack is removed whatever happens, and the next start
  // takes the delivered file.
  const restore = () => compose(['down', '--remove-orphans', '--timeout', '5']);
  const interruptions = Object.entries({ SIGINT: 130, SIGTERM: 143 }).map(([signal, code]) => [signal, () => { restore(); process.exit(code); }]);
  for (const [signal, stop] of interruptions) process.once(signal, stop);
  let report;
  try {
    compose(['up', '-d', '--wait', '--no-build', '--pull', 'never', 'heimdall']);
    await untilReady(URL_GATEWAY, { timeoutMs: 900_000, pollMs: 500 });
    // A first access loads the weights and may be refused (H-53): each operation is served once before it is judged.
    for (const operation of ['generation', 'vectors', 'summary']) await firstAccess(() => throughGateway(URL_GATEWAY)(operation));
    const operations = operationStatuses(await askPermitted(URL_GATEWAY));
    report = {
      date: new Date().toISOString(), commande: 'node benchmarks/h53-profil.mjs sortie <manifeste>', node: process.version,
      passerelle_empreinte: applicationDigest(), docker: runDocker(['version', '--format', '{{.Server.Version}}']).stdout.trim(),
      modele_des_resumes: parameters.modele, modele_des_vecteurs: VECTORS,
      ...await egressRecipe({ project: PROJECT, operations, recreate: recreateWith }),
    };
  } finally {
    restore();
    for (const [signal, stop] of interruptions) process.removeListener(signal, stop);
  }
  publish(report, EGRESS_REPORT);
  console.log(JSON.stringify({ verdict: report.verdict, livre: report.livre.verdict, defaut: report.defaut.verdict }));
  process.exitCode = exitCodeOf(report);
}

async function back() {
  if (!await portOpen(PORTS.ollama_du_poste)) throw new Error('Indéterminé : l’Ollama du poste ne tourne pas');
  const report = JSON.parse(readFileSync(REPORT, 'utf8'));
  report.mot_08.moyen_retire_ollama_du_poste_relance = await checkAccess({ project: PROJECT, env: env() });
  publish(report);
  console.log(JSON.stringify(report.mot_08.moyen_retire_ollama_du_poste_relance));
  remove();
}

const [mode, manifest] = process.argv.slice(2);
const MODES = { preparer: prepare, essayer: essay, sortie: egress, retour: back, retirer: remove };
if (!Object.hasOwn(MODES, mode ?? '') || ['preparer', 'essayer', 'sortie'].includes(mode) !== (manifest !== undefined)) {
  throw new Error('Usage : node benchmarks/h53-profil.mjs preparer|essayer|sortie <manifeste> | retour | retirer');
}
mkdirSync(workDir, { recursive: true });
await MODES[mode](manifest && resolve(manifest));
console.log(`${mode} : terminé`);

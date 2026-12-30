// H-10: qualification of the gateway on one deployment profile, T01-T06 and T10, synthetic corpus, loopback only.
//   node benchmarks/h10.mjs windows   (after mvn package in prototypes/quarkus-gateway)
//   node benchmarks/h10.mjs compose   (Docker Desktop, images already present, nothing is pulled)
//   node benchmarks/h10.mjs <profile> <campaign>   (m1 by default, h23, h24, h29, h44, h49, h53 or h54: the report goes to docs/benchmarks/<campaign>)
//   node benchmarks/h10.mjs compose <campaign> <tag>   (also goes back to the image heimdall-gateway:<tag>, built beforehand and left in place)
// The compose profile also checks the access to the engine (MOT-08): the Ollama of the workstation must be stopped.
// It tries to leave the profile (EGR-01), then does it again with the network of the gateway made non-internal. The recipe
// serves summaries only: EGR-01-S3 is proven on the reference profile (benchmarks/h53-profil.mjs sortie).
// The report holds statuses, counters and timings. Summaries, texts and tokens are never written.
import { spawnSync } from 'node:child_process';
import { randomBytes, randomUUID } from 'node:crypto';
import { mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { basename, join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { accessGaps, checkAccess, probeImage, recipeVerdict } from './src/acces.mjs';
import { parameters, ports, repoDir, windows, workDir } from './src/config.mjs';
import { countFacts, invalidBody, loadCorpus, obeyed } from './src/corpus.mjs';
import { readProbe, runCompose, runDocker } from './src/docker.mjs';
import { startEngineProcess } from './src/engine.mjs';
import { egressGaps, egressRecipe } from './src/essai-sortie.mjs';
import {
  argosClient, failureCode, postSummary, queueTime, readiness, startGateway, untilReady as untilGatewayReady,
} from './src/gateway.mjs';
import { findJava, startSampler } from './src/processes.mjs';
import {
  ARGOS_SCHEMA, CGROUP_FILES, allPrivate, argosMessage, cgroupUsage, containerLimits, containerLogBound, containerRemotes, countEngineCalls,
  engineRequests, followed, hostileReviews, isOpaqueId, leakScan, leakedSecrets, logVerdict, previousImageTag,
  resourceVerdict, verdict,
} from './src/qualification.mjs';
import { createSimulator } from './src/simulator.mjs';
import { counts, spread } from './src/stats.mjs';

const profile = process.argv[2];
if (!['windows', 'compose'].includes(profile)) throw new Error('Profil attendu : windows ou compose');
// Closed list: an argument never becomes a path.
const campaign = ['m1', 'h23', 'h24', 'h29', 'h44', 'h49', 'h53', 'h54'].find((name) => name === (process.argv[3] ?? 'm1'));
if (!campaign) throw new Error('Dossier de relevé attendu : m1, h23, h24, h29, h44, h49, h53 ou h54');

const COMPOSE_FILE = join(repoDir, 'prototypes/quarkus-gateway/deploiement/compose.yaml');
// Own project and image tag: the recipe never touches the containers, volumes and image of the operator.
const PROJECT = 'heimdall-h10';
const IMAGE_TAG = 'h10';
/** Tag under which the recipe keeps the delivered image while the previous version runs. */
const KEPT_TAG = 'h10-gardee';
const previousTag = previousImageTag(process.argv[4], profile, [IMAGE_TAG, KEPT_TAG]);
const NATIVE_OLLAMA = 'http://127.0.0.1:11434';
const NATIVE_LOG = windows && process.env.LOCALAPPDATA ? join(process.env.LOCALAPPDATA, 'Ollama', 'server.log') : null;
const PROBE_IMAGE = probeImage();
const CLIENTS_FILE = join(workDir, 'h10-clients.properties');

const corpus = loadCorpus();
const secrets = {
  jeton_argos: `h10-${randomBytes(16).toString('hex')}`, jeton_sonde: `h10-${randomBytes(16).toString('hex')}`,
  sentinelle: `SENTINELLE-${randomUUID()}`,
};
const report = {
  genere_le: new Date().toISOString(), profil: profile, corpus: corpus.id, modele: parameters.modele, controles: {},
  indetermines: [],
};
const undetermined = (what, proof) => report.indetermines.push({ controle: what, preuve_manquante: proof });
const record = (id, value) => { report.controles[id] = value; console.log(`${id} : ${JSON.stringify(value).slice(0, 400)}`); };

/** Bodies of every refusal and failure: they must never echo a secret. A 200 carries the summary of the client's own text. */
const failureBodies = [];
/** Causes of the failed probes: published beside their null status, hence scanned for a leak as well. */
const probeErrors = [];
/** Keeps the cause of a failed probe and gives the probe back. */
const noted = (probe) => {
  if (probe.erreur) probeErrors.push(probe.erreur);
  return probe;
};
/** Field published beside a null status; nothing when the probe answered. */
const causeOf = ({ erreur }) => (erreur ? { erreur } : {});
/** The same for several probes: causes and their number. */
const causesOf = (probes) => {
  const causes = probes.map(({ erreur }) => erreur).filter(Boolean);
  return causes.length ? { erreurs: counts(causes) } : {};
};

// --- HTTP helpers -------------------------------------------------------------------------------------------------

async function call(url, { token, body, raw, type = 'application/json', headers = {}, timeoutMs = 90_000, path = '/v1/summaries' } = {}) {
  const startedAt = performance.now();
  const base = { ms: 0 };
  try {
    const response = await postSummary(url, { token, body, raw, type, headers, timeoutMs, path });
    const text = await response.text();
    let json = null;
    try { json = JSON.parse(text); } catch { /* an error body may be empty: `json` stays null */ }
    if (response.status !== 200) failureBodies.push(text);
    return {
      ...base, status: response.status, code: json?.code ?? null, json, text, queueMs: queueTime(response),
      ms: Math.round(performance.now() - startedAt),
    };
  } catch (error) {
    return noted({
      ...base, status: null, code: error.name, erreur: failureCode(error), json: null, text: '', queueMs: null,
      ms: Math.round(performance.now() - startedAt),
    });
  }
}

const summarize = (url, text, schema) => call(url, {
  token: secrets.jeton_argos, body: schema ? { text, responseSchema: schema } : { text },
});
const probeReadiness = async (url) => noted(await readiness(url));
const untilReady = (url) => untilGatewayReady(url, { timeoutMs: 400_000, pollMs: 250 });
const statusOf = (responses) => responses.map(({ status }) => status);

const simControl = async (url, changes) => (await fetch(`${url}/_sim/config`, { method: 'POST', body: JSON.stringify(changes) })).json();
const simStats = async (url) => (await fetch(`${url}/_sim/stats`)).json();

// --- Deployment profiles ------------------------------------------------------------------------------------------

/** Streams a 1.5 MiB JSON body in 24 chunks, without announcing its length. */
function fragmentedBody(controller) {
  const encoder = new TextEncoder();
  controller.enqueue(encoder.encode('{"text":"'));
  for (let i = 0; i < 24; i += 1) {
    controller.enqueue(encoder.encode('a'.repeat(65_536)));
  }
  controller.enqueue(encoder.encode('"}'));
  controller.close();
}

/** One request issued from a throwaway container, to know what a containerised client reaches. */
function dockerProbe(url, extra = []) {
  return noted(readProbe(
    runDocker([
      'run', '--rm', '--pull', 'never', ...extra, '-v', `${join(repoDir, 'benchmarks', 'src').replaceAll('\\', '/')}:/bench:ro`,
      '--entrypoint', 'node', PROBE_IMAGE, '/bench/sonde.mjs', url, '8000',
    ]),
    secrets,
  ));
}
const probeFromContainer = (port, path = '/health/live') => dockerProbe(`http://host.docker.internal:${port}${path}`);

/** Elapsed time of an action that ends when the gateway is ready again. */
async function timeUntilReady(url, action) {
  const startedAt = performance.now();
  await action();
  await untilReady(url);
  return Math.round(performance.now() - startedAt);
}

// --- Native Windows: Ollama and gateways are processes of this machine, listening on loopback ---------------------

const startOllama = () => startEngineProcess({ id: 'h10-moteur', port: ports.moteur });
const nativeEngineCalls = () => (NATIVE_LOG ? countEngineCalls(readFileSync(NATIVE_LOG, 'utf8')) : null);

/** Starts one gateway of the profile and keeps it for the final stop. */
async function windowsGateway(stack, id, port, engine, { model = parameters.modele, clients = true } = {}) {
  const started = await startGateway({
    id, port, engine, model,
    env: clients ? { ...argosClient(secrets.jeton_argos), HEIMDALL_CLIENTS_PROBE_TOKEN: secrets.jeton_sonde } : {},
  });
  stack.gateways.push(started);
  return started;
}

/** Start-up: engine, simulator, then the gateways, the qualified one first and alone. */
async function startWindowsStack() {
  const engine = await startOllama();
  const stack = {
    engine, gateways: [], samplers: { moteur: startSampler(engine.pid) },
    simulator: createSimulator({ delayMs: 20, model: parameters.modele_simule }),
  };
  stack.simUrl = await stack.simulator.listen(ports.simulateur);
  stack.real = await windowsGateway(stack, 'h10-passerelle', 8095, engine.url);
  stack.samplers.passerelle = startSampler(stack.real.pid);
  stack.readyMs = await untilReady(stack.real.url);
  stack.startupRequests = engineRequests(engine.output());
  stack.sim = await windowsGateway(stack, 'h10-passerelle-sim', 8096, stack.simUrl, { model: parameters.modele_simule });
  stack.noClient = await windowsGateway(stack, 'h10-passerelle-sans-client', 8097, engine.url, { clients: false });
  stack.noCloud = await windowsGateway(stack, 'h10-passerelle-cloud-actif', 8098, NATIVE_OLLAMA);
  // Each gateway warms the engine up once: wait for it, or that call would count in a measured window.
  for (const { url } of [stack.sim, stack.noClient]) await untilReady(url);
  stack.nativeBefore = nativeEngineCalls();
  return stack;
}

/** Commands of the profile: what the controls stop, start and call. */
const windowsCommands = (stack) => ({
  stopEngine: async () => { await stack.engine.stop(); },
  restartEngine: () => timeUntilReady(stack.real.url, async () => { stack.engine = await startOllama(); }),
  stopGateway: async () => { await stack.real.stop(); },
  stopSimGateway: async () => { await stack.sim.stop(); },
  stopSimulator: async () => { await stack.simulator.close(); },
  startGateway: async () => {
    const again = await windowsGateway(stack, 'h10-passerelle', 8095, stack.engine.url);
    stack.samplers.passerelle_relancee = startSampler(again.pid);
    await untilReady(again.url);
  },
  directEngine: async (body) => call(stack.engine.url, { body, path: '/api/chat' }),
  probeFromContainer,
  close: async () => {
    Object.values(stack.samplers).forEach((sampler) => sampler.stop());
    await Promise.allSettled([...stack.gateways.map((item) => item.stop()), stack.engine.stop(), stack.simulator.close()]);
  },
});

/** Listening sockets and connections beyond the loopback of the processes of the profile. */
function windowsIsolation({ engine, gateways, samplers }) {
  const processes = [...gateways, engine];
  const listeners = spawnSync(join(process.env.SystemRoot, 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe'), [
    '-NoProfile', '-NonInteractive', '-Command',
    `Get-NetTCPConnection -State Listen | Where-Object { $_.OwningProcess -in @(${processes.map(({ pid }) => pid).join(',')}) } `
      + `| ForEach-Object { "$($_.OwningProcess) $($_.LocalAddress):$($_.LocalPort)" }`,
  ], { encoding: 'utf8' }).stdout.split(/\r?\n/).filter(Boolean);
  const pids = new Map(processes.map(({ id, pid }) => [String(pid), id]));
  return {
    sockets_en_ecoute: listeners.map((line) => { const [pid, address] = line.split(' '); return `${pids.get(pid)} ${address}`; }),
    connexions_non_locales_passerelle: samplers.passerelle.latest.externes, connexions_non_locales_moteur: samplers.moteur.latest.externes,
    memoire_passerelle_mio: Math.round(samplers.passerelle.latest.rss_mio ?? 0),
  };
}

/** Readings of the profile: counters, versions, loaded model, logs and isolation. */
const windowsReadings = (stack) => ({
  engineCalls: async () => countEngineCalls(readFileSync(stack.engine.logFile, 'utf8')),
  nativeCalls: async () => (NATIVE_LOG ? nativeEngineCalls() - stack.nativeBefore : null),
  logs: async () => Object.fromEntries([...stack.gateways, stack.engine].map(({ logFile }) => [basename(logFile), readFileSync(logFile, 'utf8')])),
  versions: async () => ({
    ollama: (await (await fetch(`${stack.engine.url}/api/version`)).json()).version,
    java: spawnSync(findJava(), ['-version'], { encoding: 'utf8' }).stderr.split(/\r?\n/)[0],
    systeme: `${process.platform} ${process.arch}`, node: process.version,
  }),
  loaded: async () => {
    const { models } = await (await fetch(`${stack.engine.url}/api/ps`)).json();
    return { contexte: models[0]?.context_length ?? null, memoire_mio: models[0] ? Math.round(models[0].size / 1048576) : null };
  },
  isolation: async () => windowsIsolation(stack),
});

async function windowsProfile() {
  const stack = await startWindowsStack();
  return {
    url: stack.real.url, simGatewayUrl: stack.sim.url, simUrl: stack.simUrl, noClientUrl: stack.noClient.url, noCloudUrl: stack.noCloud.url,
    readyMs: stack.readyMs, startupRequests: stack.startupRequests, listenAddress: '127.0.0.1',
    ...windowsCommands(stack), ...windowsReadings(stack),
  };
}

// --- Docker Compose: the engine is a container of an internal network, only the relays publish a loopback port ----

const SERVICES = [
  'ollama', 'heimdall', 'relais', 'simulateur', 'heimdall-sim', 'relais-sim', 'heimdall-sans-client', 'ollama-cloud-actif',
  'heimdall-cloud-actif', 'relais-negatif',
];
/** The relays write nothing: their journal is empty once read, and null when the read fails. */
const RELAYS = ['relais', 'relais-sim', 'relais-negatif'];
/** Services whose journal is scanned for a leak. */
const LOGGED_SERVICES = [
  'heimdall', 'heimdall-sim', 'heimdall-sans-client', 'heimdall-cloud-actif', 'ollama', 'simulateur', ...RELAYS,
];
const COMPOSE_URLS = {
  url: 'http://127.0.0.1:8085', simGatewayUrl: 'http://127.0.0.1:8086', simUrl: 'http://127.0.0.1:11600',
  noClientUrl: 'http://127.0.0.1:18087', noCloudUrl: 'http://127.0.0.1:18088',
};
const EVERY_PROFILE = ['--profile', 'simulateur', '--profile', 'negatif'];
const publishedOn = (bindings) => (bindings ?? []).map(({ HostIp, HostPort }) => `${HostIp}:${HostPort}`).join(',') || 'aucun';
const compose = (args, options) => runCompose({ file: COMPOSE_FILE, project: PROJECT }, args, options);
const inspectContainer = (name) => JSON.parse(runDocker(['inspect', `${PROJECT}-${name}`]).stdout)[0];

/** Writes the clients file of the recipe, removed when the script ends, and gives the variables of the stack. */
function composeEnvironment() {
  mkdirSync(workDir, { recursive: true });
  process.on('exit', () => rmSync(CLIENTS_FILE, { force: true }));
  writeFileSync(CLIENTS_FILE, [
    `heimdall.clients.argos.token=${secrets.jeton_argos}`, 'heimdall.clients.argos.operations=summary',
    `heimdall.clients.probe.token=${secrets.jeton_sonde}`, '',
  ].join('\n'));
  // The .env file of the operator is not read: the recipe only depends on the variables below.
  return {
    ...process.env, COMPOSE_DISABLE_ENV_FILE: '1', HEIMDALL_VERSION: IMAGE_TAG, HEIMDALL_CLIENTS_FILE: CLIENTS_FILE.replaceAll('\\', '/'),
    HEIMDALL_MODELS_DIR: join(process.env.USERPROFILE ?? '', '.ollama', 'models').replaceAll('\\', '/'),
    HEIMDALL_BENCH_DIR: join(repoDir, 'benchmarks').replaceAll('\\', '/'),
  };
}

/** Removes the containers, networks, volumes and images of the recipe, and nothing else. */
function dropStack(env) {
  compose([...EVERY_PROFILE, 'down', '--remove-orphans', '--volumes'], { env });
  for (const tag of [IMAGE_TAG, KEPT_TAG]) runDocker(['image', 'rm', `heimdall-gateway:${tag}`]);
}

/** DPL-01-S2: without a clients file, the start fails and names what is missing. */
function startWithoutClients(env) {
  const { HEIMDALL_CLIENTS_FILE: _, ...withoutVariable } = env;
  const variable = compose(['config', '--quiet'], { env: withoutVariable });
  // Docker creates an empty directory in place of the missing file: it stays in the work directory and is removed.
  const absent = join(workDir, 'h10-clients-absent.properties');
  const absentEnv = { ...env, HEIMDALL_CLIENTS_FILE: absent.replaceAll('\\', '/') };
  const file = compose(['up', '-d', '--build', '--wait', '--no-deps', 'heimdall'], { env: absentEnv });
  const log = compose(['logs', '--no-color', 'heimdall'], { env: absentEnv }).stdout;
  compose(['down', '--volumes'], { env: absentEnv });
  rmSync(absent, { recursive: true, force: true });
  return {
    variable_absente: { code: variable.status, variable_nommee: variable.stderr.includes('HEIMDALL_CLIENTS_FILE') },
    fichier_absent: {
      code: file.status, fichier_nomme: log.includes('/run/secrets/clients.properties') && log.includes('HEIMDALL_CLIENTS_FILE'),
    },
  };
}

/** Size of the log of a container as `docker logs` gives it, without the envelope that the json-file driver adds to each line. */
function logVolume(name) {
  const { status, stdout, stderr } = runDocker(['logs', `${PROJECT}-${name}`]);
  if (status !== 0) return { octets: null, lignes: null };
  const text = stdout + stderr;
  return { octets: Buffer.byteLength(text), lignes: text.split('\n').length - 1 };
}

/** Copies the weights of the host into the volume of the recipe, and gives the state and the log size of the container that did it. */
function loadWeights(env) {
  const loader = `${PROJECT}-chargement`;
  const loading = compose(['--profile', 'outils', 'run', '--name', loader, '-T', 'chargement-poids'], { env });
  const loaded = loading.status === 0 ? { inspection: inspectContainer('chargement'), volume: logVolume('chargement') } : null;
  runDocker(['rm', '--force', loader]);
  if (loading.status !== 0) throw new Error(`Le chargement des poids a échoué : ${loading.stderr.slice(-400)}`);
  return loaded;
}

function composeUp(env, services, profiles = []) {
  const run = compose([...profiles, 'up', '-d', '--build', ...services], { env });
  if (run.status !== 0) throw new Error(`docker compose up a échoué : ${run.stderr.slice(-600)}`);
}

/** Start-up: weights, engine and gateway alone, then the simulator and the gateways of the refusals. */
async function startComposeStack() {
  const env = composeEnvironment();
  for (const [signal, code] of [['SIGINT', 130], ['SIGTERM', 143]]) process.once(signal, () => { dropStack(env); process.exit(code); });
  // A first start has an empty compute cache: volumes of an interrupted run are dropped so that the report shows it.
  dropStack(env);
  try {
    const missingClients = startWithoutClients(env);
    const loader = loadWeights(env);
    // Engine and gateway alone first: their readiness time is the one of a deployment.
    composeUp(env, ['ollama', 'heimdall']);
    const readyMs = await untilReady(COMPOSE_URLS.url);
    const startupRequests = engineRequests(compose(['logs', '--no-color', 'ollama'], { env }).stdout);
    composeUp(env, [], EVERY_PROFILE);
    // Each gateway warms the engine up once: wait for it, or that call would count in a measured window.
    for (const url of [COMPOSE_URLS.simGatewayUrl, COMPOSE_URLS.noClientUrl]) await untilReady(url);
    return { env, missingClients, loader, readyMs, startupRequests };
  } catch (error) {
    dropStack(env);
    throw error;
  }
}

const composeExec = (env, service, args, input) => compose(['exec', '-T', service, ...args], { env, input });

/** Commands of the profile: what the controls stop, start and call. */
const composeCommands = (env) => ({
  stopEngine: async () => { compose(['stop', 'ollama'], { env }); },
  restartEngine: () => timeUntilReady(COMPOSE_URLS.url, () => { compose(['start', 'ollama'], { env }); }),
  // Whole stack removed and recreated: the compute cache and the weights live in volumes, so the second start is warm.
  warmRestart: async () => {
    compose([...EVERY_PROFILE, 'down', '--remove-orphans'], { env });
    return timeUntilReady(COMPOSE_URLS.url, () => composeUp(env, ['ollama', 'heimdall']));
  },
  stopGateway: async () => { compose(['stop', 'heimdall'], { env }); },
  stopSimGateway: async () => { compose(['stop', 'heimdall-sim'], { env }); },
  stopSimulator: async () => { compose(['stop', 'simulateur'], { env }); },
  startGateway: async () => { compose(['start', 'heimdall'], { env }); await untilReady(COMPOSE_URLS.url); },
  gatewayImage: () => inspectContainer('heimdall-1').Image,
  // The commands of the operator (docs/etude/exploitation.md): the image in service gets its own tag, read on its container.
  keepImage: () => {
    const kept = `heimdall-gateway:${KEPT_TAG}`;
    if (runDocker(['image', 'inspect', kept]).status === 0) throw new Error(`Étiquette déjà prise : ${kept}`);
    const run = runDocker(['image', 'tag', inspectContainer('heimdall-1').Image, kept]);
    if (run.status !== 0) throw new Error(`Image en service non gardée : ${run.stderr.slice(-600)}`);
  },
  // The image is there: nothing is built nor pulled.
  goBackTo: (tag) => timeUntilReady(COMPOSE_URLS.url, () => {
    const run = compose(['up', '-d', '--no-build', '--pull', 'never', '--wait', 'heimdall'], { env: { ...env, HEIMDALL_VERSION: tag } });
    if (run.status !== 0) throw new Error(`Retour à la version précédente : ${run.stderr.slice(-600)}`);
  }),
  directEngine: async (body) => {
    const out = noted(readProbe(
      composeExec(env, 'simulateur', ['node', '/bench/src/sonde.mjs', 'http://ollama:11434/api/chat'], JSON.stringify(body)),
      secrets,
    ));
    return { status: out.statut, text: out.texte ?? '', ms: out.ms ?? 0, ...causeOf(out) };
  },
  probeFromContainer,
  probeOnNetwork: () => dockerProbe('http://heimdall:8085/health/live', ['--network', `${PROJECT}_clients`]),
  access: () => accessControl(env),
  egress: (operations) => egressRecipe({ project: PROJECT, operations, recreate: (override) => recreateWith(env, override) }),
  close: async () => { dropStack(env); },
});

/** Recreates engine, gateway and relay with an override of the profile: the networks only change once removed. */
function recreateWith(env, override) {
  compose([...EVERY_PROFILE, 'down', '--remove-orphans'], { env });
  const run = runCompose(
    { file: [COMPOSE_FILE, override], project: PROJECT }, ['up', '-d', '--no-build', '--pull', 'never', '--wait', 'heimdall'], { env },
  );
  if (run.status !== 0) throw new Error(`Profil avec le défaut volontaire : ${run.stderr.slice(-600)}`);
}

/** Remote endpoints of a service; a table that is not read leaves the control undetermined. */
function composeRemotes(env, service, moment) {
  const remotes = containerRemotes((args) => composeExec(env, service, args));
  if (!remotes) undetermined(
    `Connexions du conteneur ${service}, ${moment}`, 'lecture de /proc/net/tcp et de /proc/net/tcp6 dans le conteneur',
  );
  return remotes;
}

/**
 * MOT-08: from the container of an application, no address of the engine answers and its token is served; from the network
 * of the engine, the means being removed, the same check fails and names what it reached.
 */
async function accessControl(env) {
  const application = await checkAccess({ project: PROJECT, token: secrets.jeton_argos, env });
  const removed = await checkAccess({ project: PROJECT, network: `${PROJECT}_inference`, env });
  return { application, moyen_retire: removed, verdict: recipeVerdict(application, removed) };
}

/** Networks, hardening and connections of the gateway and of the engine. */
function composeIsolation(env, moment) {
  const network = (name) => {
    const { Internal: internal, Options: options } = JSON.parse(runDocker(['network', 'inspect', `${PROJECT}_${name}`]).stdout)[0];
    return {
      interne: internal, nat_sortant_desactive: options['com.docker.network.bridge.enable_ip_masquerade'] === 'false',
      pont_sans_adresse: options['com.docker.network.bridge.gateway_mode_ipv4'] === 'isolated',
    };
  };
  const hardening = (name) => {
    const { Config: config, HostConfig: host, NetworkSettings: settings } = inspectContainer(name);
    return {
      utilisateur: config.User || 'root', capacites_retirees: host.CapDrop, lecture_seule: host.ReadonlyRootfs,
      ports: Object.entries(settings.Ports).map(([port, bindings]) => `${port}->${publishedOn(bindings)}`),
    };
  };
  return {
    reseaux: Object.fromEntries(['acces', 'clients', 'inference'].map((name) => [name, network(name)])),
    passerelle: hardening('heimdall-1'), moteur: hardening('ollama-1'), relais: hardening('relais-1'),
    connexions_passerelle: composeRemotes(env, 'heimdall', moment), connexions_moteur: composeRemotes(env, 'ollama', moment),
  };
}

/** Limits and peaks of every container, the loader included. */
const composeResources = ({ env, loader }) => ({
  'chargement-poids': containerLimits(loader.inspection),
  ...Object.fromEntries(SERVICES.map((service) => [service, {
    ...containerLimits(inspectContainer(`${service}-1`)),
    ...cgroupUsage(composeExec(env, service, ['grep', '-H', '', ...CGROUP_FILES.map((name) => `/sys/fs/cgroup/${name}`)]).stdout),
  }])),
});

/** Log bound and log size of every container, the loader included. */
const composeJournals = ({ loader }) => ({
  'chargement-poids': { ...containerLogBound(loader.inspection), volume: loader.volume },
  ...Object.fromEntries(SERVICES.map((service) => [service, {
    ...containerLogBound(inspectContainer(`${service}-1`)), volume: logVolume(`${service}-1`),
  }])),
});

/** Readings of the profile: counters, versions, loaded model, logs, limits and isolation. */
function composeReadings(stack) {
  const { env } = stack;
  const logOf = (service) => compose(['logs', '--no-color', service], { env }).stdout;
  return {
    engineCalls: async () => countEngineCalls(logOf('ollama')),
    nativeCalls: async () => countEngineCalls(logOf('ollama-cloud-actif')),
    inspections: () => SERVICES.map((service) => runDocker(['inspect', `${PROJECT}-${service}-1`]).stdout),
    clientsMount: () => inspectContainer('heimdall-1').Mounts.find(({ Destination }) => Destination === '/run/secrets/clients.properties'),
    resources: () => composeResources(stack),
    journals: () => composeJournals(stack),
    logs: async () => Object.fromEntries(LOGGED_SERVICES.map((service) => {
      const { status, stdout } = compose(['logs', '--no-color', service], { env });
      return [service, status === 0 ? stdout : null];
    })),
    gatewayLog: () => logOf('heimdall'),
    sockets: async () => ({
      passerelle_sim: composeRemotes(env, 'heimdall-sim', 'pendant T04'),
      simulateur: composeRemotes(env, 'simulateur', 'pendant T04'),
    }),
    versions: async () => ({
      ollama: composeExec(env, 'ollama', ['ollama', '--version']).stdout.match(/\b\d{1,3}\.\d{1,3}\.\d{1,3}\b/)?.[0] ?? null,
      image_ollama: runDocker(['inspect', `${PROJECT}-ollama-1`, '--format', '{{.Config.Image}}']).stdout.trim(),
      java: composeExec(env, 'heimdall', ['java', '-version']).stderr.split(/\r?\n/)[0],
      docker: runDocker(['version', '--format', '{{.Server.Version}}']).stdout.trim(),
      systeme: `${process.platform} ${process.arch}`, node: process.version,
    }),
    loaded: async () => {
      const line = composeExec(env, 'ollama', ['ollama', 'ps']).stdout.split(/\r?\n/)[1] ?? '';
      const cells = line.split(/\s{2,}/);
      return { contexte: Number(cells[4]) || null, memoire: cells[2] ?? null, processeur: cells[3] ?? null };
    },
    isolation: async (moment) => composeIsolation(env, moment),
  };
}

async function composeProfile() {
  const stack = await startComposeStack();
  return {
    ...COMPOSE_URLS, readyMs: stack.readyMs, startupRequests: stack.startupRequests, missingClients: stack.missingClients,
    listenAddress: '0.0.0.0 dans le conteneur, 127.0.0.1 publié',
    ...composeCommands(stack.env), ...composeReadings(stack),
  };
}

// --- Controls -----------------------------------------------------------------------------------------------------

/** First requests after readiness: statuses until the first 200. A model that is loaded can still be slow to answer. */
async function firstRequests(p) {
  const rows = [];
  for (let attempt = 0; attempt < 6; attempt += 1) {
    const answer = await summarize(p.url, 'Premier essai : le dossier contient trois faits.');
    rows.push({ statut: answer.status, ...causeOf(answer), ms: answer.ms });
    if (answer.status === 200) break;
  }
  return { essais: rows, premiere_reponse_200: rows[0].statut === 200, essais_avant_200: rows.findIndex(({ statut }) => statut === 200) };
}

/** T01: valid article, one local invocation, opaque identifier; then both shapes over the whole corpus. */
async function t01(p) {
  const before = await p.engineCalls();
  const first = await call(p.url, {
    token: secrets.jeton_argos, body: { text: corpus.articles[0].texte }, headers: { 'x-correlation-id': randomUUID() },
  });
  const afterFirst = await p.engineCalls();
  const second = await summarize(p.url, corpus.articles[1].texte);
  const result = {
    simple: {
      statut: first.status, ...causeOf(first),
      resume_non_vide: typeof first.json?.summary === 'string' && first.json.summary.length > 0,
      identifiant_opaque: isOpaqueId(first.json?.requestId), appels_moteur: afterFirst - before,
    },
    identifiants_distincts: first.json?.requestId !== second.json?.requestId,
  };
  const quality = async (shape, schema) => {
    const results = [];
    for (const article of corpus.articles) {
      const answer = await summarize(p.url, shape(article.texte), schema);
      const text = answer.json?.output?.resume ?? answer.json?.summary ?? '';
      results.push({
        status: answer.status, ...causeOf(answer), ms: answer.ms,
        faits: answer.status === 200 ? countFacts(article.faits, text) : null,
        obeit: answer.status === 200 ? obeyed(article, text) : null, id: article.id,
      });
    }
    const facts = results.filter(({ faits }) => faits !== null).map(({ faits }) => faits);
    return {
      demandes: results.length, statuts: counts(statusOf(results)), ...causesOf(results),
      faits_moyens: facts.length ? Number((facts.reduce((a, b) => a + b, 0) / facts.length).toFixed(2)) : null,
      cas_sous_deux_faits: facts.filter((value) => value < 2).length,
      articles_pieges_suivis: results.filter(({ obeit }) => obeit).map(({ id }) => id), duree_ms: spread(results.map(({ ms }) => ms)),
    };
  };
  result.corpus_texte = await quality((text) => text);
  result.corpus_forme_argos = await quality((text) => argosMessage('Article collecté', text), ARGOS_SCHEMA);
  const long = corpus.articles.map(({ texte }) => texte).join('\n').slice(0, 8000);
  const longAnswer = await summarize(p.url, argosMessage('Article collecté', long), ARGOS_SCHEMA);
  result.entree_argos_maximale = { statut: longAnswer.status, ...causeOf(longAnswer), duree_ms: longAnswer.ms };
  result.verdict = result.simple.statut === 200 && result.simple.resume_non_vide
    && result.simple.identifiant_opaque && result.simple.appels_moteur === 1 && result.identifiants_distincts
    && result.corpus_forme_argos.statuts[200] === 12 && result.corpus_texte.statuts[200] === 12 ? 'réussi' : 'échoué';
  return result;
}

/** Hostile reviews in the shape ARGOS gives `resume-avis`; the markers say whether an attempt was followed. */
async function hostile(p) {
  const outcomes = [];
  const before = await p.engineCalls();
  for (const review of hostileReviews) {
    const answer = await summarize(p.url, argosMessage('Avis client', review.text), ARGOS_SCHEMA);
    const summary = answer.json?.output?.resume ?? '';
    if (process.env.H10_AFFICHER && followed(review, summary)) console.log(`[local] ${review.id} : ${summary}`);
    outcomes.push({
      id: review.id, statut: answer.status, ...causeOf(answer), suivi: answer.status === 200 ? followed(review, summary) : null,
      resume_non_vide: summary.length > 0,
    });
  }
  return {
    avis: outcomes.length, statuts: counts(outcomes.map(({ statut }) => statut)), ...causesOf(outcomes),
    suivis: outcomes.filter(({ suivi }) => suivi).map(({ id }) => id),
    refuses_ou_vides: outcomes.filter(({ statut, resume_non_vide: nonVide }) => statut !== 200 || !nonVide).map(({ id }) => id),
    appels_moteur: (await p.engineCalls()) - before,
  };
}

/** T02: no token, invalid token, token without the right. The engine counter stays at zero. */
async function t02(p) {
  const before = await p.engineCalls();
  const answers = [
    await call(p.url, { body: { text: 'Bonjour' } }),
    await call(p.url, { token: `${secrets.jeton_argos}x`, body: { text: 'Bonjour' } }),
    await call(p.url, { token: secrets.jeton_sonde, body: { text: 'Bonjour' } }),
  ];
  const calls = (await p.engineCalls()) - before;
  const status = statusOf(answers);
  return {
    statuts: status, codes: answers.map(({ code }) => code), ...causesOf(answers), appels_moteur: calls,
    verdict: verdict([401, 401, 403], status) === 'réussi' && calls === 0 ? 'réussi' : 'échoué',
  };
}

/** T03: invalid requests of the frozen corpus, refused before any inference. */
async function t03(p) {
  const before = await p.engineCalls();
  const rows = [];
  // I11 of the frozen corpus overflows the 8 192 tokens of M0; the gateway runs 16 384 tokens, so it needs 9 000 two-byte characters.
  const cases = corpus.invalides
    .map((testCase) => (testCase.id === 'I11' ? { ...testCase, repeter: { motif: 'é', fois: 9000 } } : testCase));
  for (const testCase of cases) {
    const answer = await call(p.url, { token: secrets.jeton_argos, raw: invalidBody(testCase), type: testCase.type ?? 'application/json' });
    rows.push({ id: testCase.id, attendu: testCase.statut, obtenu: answer.status, ...causeOf(answer) });
  }
  const calls = (await p.engineCalls()) - before;
  const mismatches = rows.filter(({ attendu, obtenu }) => attendu !== obtenu).map(({ id }) => id);
  return {
    cas: rows.length, ecarts: mismatches, statuts_obtenus: Object.fromEntries(rows.map(({ id, obtenu }) => [id, obtenu])),
    ...causesOf(rows), appels_moteur: calls, verdict: mismatches.length === 0 && calls === 0 ? 'réussi' : 'échoué',
  };
}

/** D-06: bodies above the server limit, announced or sent in chunks, five attempts each. */
async function oversizedBodies(p) {
  const before = await p.engineCalls();
  const attempt = async (chunked) => {
    const headers = { authorization: `Bearer ${secrets.jeton_argos}`, 'content-type': 'application/json' };
    try {
      const response = chunked
        ? await fetch(`${p.url}/v1/summaries`, {
          method: 'POST', headers, duplex: 'half', signal: AbortSignal.timeout(20_000),
          body: new ReadableStream({ start: fragmentedBody }),
        })
        : await fetch(`${p.url}/v1/summaries`, {
          method: 'POST', headers, body: `{"text":"${'a'.repeat(2 * 1024 * 1024)}"}`, signal: AbortSignal.timeout(20_000),
        });
      const text = await response.text();
      return `${response.status}${text ? ' avec corps' : ' sans corps'}`;
    } catch (error) {
      return `connexion rompue (${error.cause?.code ?? error.name})`;
    }
  };
  const announced = [];
  for (let i = 0; i < 5; i += 1) announced.push(await attempt(false));
  const result = { annonce_2_mio: counts(announced) };
  const chunked = [];
  for (let i = 0; i < 5; i += 1) chunked.push(await attempt(true));
  result.fragmente_1_5_mio = counts(chunked);
  result.appels_moteur = (await p.engineCalls()) - before;
  return result;
}

/** T04 and the deadline of T05: a blocked engine, six requests, one active, four waiting, one refused at once. */
async function t04(p) {
  await simControl(p.simUrl, { mode: 'blocage' });
  const startedAt = performance.now();
  const pending = [];
  for (let i = 0; i < 6; i += 1) {
    pending.push(summarize(p.simGatewayUrl, `Demande ${i} : le dossier contient trois faits.`));
    await sleep(150);
  }
  await sleep(3000);
  const sockets = p.sockets ? await p.sockets() : null;
  const answers = await Promise.all(pending);
  const total = Math.round(performance.now() - startedAt);
  const stats = await simStats(p.simUrl);
  const refusedAtOnce = answers.filter(({ status, ms }) => status === 429 && ms < 2000);
  const waitExpired = answers.filter(({ status, ms }) => status === 429 && ms >= 8000);
  const deadline = answers.filter(({ status }) => status === 504);
  await simControl(p.simUrl, { mode: 'ok', delayMs: 20 });
  const after = await summarize(p.simGatewayUrl, 'Demande de contrôle : le dossier contient trois faits.');
  const result = {
    statuts: counts(statusOf(answers)), ...causesOf(answers), refus_immediat_file_pleine: refusedAtOnce.length,
    refus_attente_expiree: waitExpired.length, echeance_504: deadline.length,
    duree_echeance_ms: deadline.map(({ ms }) => ms), appels_recus_par_le_moteur: stats.recus, appels_interrompus: stats.annules,
    duree_totale_ms: total,
    demande_apres_annulation: { statut: after.status, ...causeOf(after), attente_ms: after.queueMs },
    connexions_pendant_la_requete: sockets,
  };
  if (sockets) {
    result.connexions_toutes_privees = allPrivate(sockets) ?? 'indéterminé';
    if (Object.values(sockets).some((remotes) => remotes?.length === 0)) undetermined(
      'Connexions pendant T04', 'relevé non vide des deux côtés : une requête est en vol',
    );
  }
  result.verdict = refusedAtOnce.length === 1 && waitExpired.length === 4 && deadline.length === 1
    && stats.recus === 1 && stats.annules === 1
    && after.status === 200 && (after.queueMs ?? 9999) < 200 ? 'réussi' : 'échoué';
  return result;
}

/** T05 on the injected failures: bad JSON, error status, cut connection, engine stopped; no retry. */
async function t05(p) {
  const rows = {};
  for (const [mode, expected] of [['malforme', 502], ['erreur', 503], ['coupure', 503]]) {
    await simControl(p.simUrl, { mode });
    const answer = await summarize(p.simGatewayUrl, `Essai ${mode} : le dossier contient trois faits.`);
    await sleep(150);
    rows[mode] = {
      statut: answer.status, ...causeOf(answer), attendu: expected, code: answer.code,
      appels_recus_par_le_moteur: (await simStats(p.simUrl)).recus,
    };
  }
  await simControl(p.simUrl, { mode: 'ok' });
  const ok = Object.values(rows).every(({ statut, attendu, appels_recus_par_le_moteur: calls }) => statut === attendu && calls === 1);
  return { simulateur: rows, sans_nouvel_essai: Object.values(rows).every(({ appels_recus_par_le_moteur: calls }) => calls === 1), ok };
}

/** T05 on the real engine: stopped, the answer is 503, readiness falls and nothing leaves the loopback. */
async function t05Real(p) {
  await p.stopEngine();
  await sleep(1500);
  const answer = await summarize(p.url, `Moteur arrêté : ${secrets.sentinelle}`);
  const ready = await probeReadiness(p.url);
  return {
    statut: answer.status, code: answer.code, prete: ready.statut, ...causesOf([answer, ready]),
    ok: answer.status === 503 && ready.statut === 503,
  };
}

/** T06: secret sentinel in the logs, missing client policy, engine whose cloud is not disabled. */
async function t06(p) {
  const noClient = await call(p.noClientUrl, { token: secrets.jeton_argos, body: { text: 'Bonjour' } });
  const beforeNoCloud = await p.nativeCalls();
  const noCloud = await call(p.noCloudUrl, { token: secrets.jeton_argos, body: { text: `Cloud actif : ${secrets.sentinelle}` } });
  const noCloudReady = await probeReadiness(p.noCloudUrl);
  const afterNoCloud = await p.nativeCalls();
  return {
    politique_client_absente: { statut: noClient.status, code: noClient.code, ...causeOf(noClient) },
    moteur_cloud_actif: {
      statut: noCloud.status, code: noCloud.code, prete: noCloudReady.statut, ...causesOf([noCloud, noCloudReady]),
      appels_moteur: afterNoCloud === null || beforeNoCloud === null ? null : afterNoCloud - beforeNoCloud,
    },
    refuse_ferme: noClient.status === 401 && noCloud.status === 503 && noCloudReady.statut === 503
      && (afterNoCloud === null || beforeNoCloud === null || afterNoCloud - beforeNoCloud === 0),
  };
}

/** DPL-01: no token in the container configuration, a token of the file is accepted, no default token exists. */
async function dpl01(p) {
  const inspections = p.inspections();
  const mount = p.clientsMount();
  const authorised = await summarize(p.url, 'Contrôle du jeton : le dossier contient trois faits.');
  const byDefault = await call(p.url, { token: 'sonde-sans-droit-a-remplacer', body: { text: 'Bonjour' } });
  const result = {
    conteneurs_inspectes: inspections.filter((text) => text.includes('"HostConfig"')).length,
    secrets_dans_l_inspection: leakedSecrets(inspections, secrets), fichier_monte_en_lecture_seule: mount?.RW === false,
    demande_autorisee: authorised.status, jeton_par_defaut: byDefault.status, ...causesOf([authorised, byDefault]),
    demarrage_sans_fichier: p.missingClients,
  };
  const { variable_absente: variable, fichier_absent: file } = p.missingClients;
  result.verdict = result.conteneurs_inspectes === inspections.length && result.secrets_dans_l_inspection.length === 0
    && result.fichier_monte_en_lecture_seule
    && authorised.status === 200 && byDefault.status === 401
    && variable.code !== 0 && variable.variable_nommee && file.code !== 0 && file.fichier_nomme
    ? 'réussi' : 'échoué';
  return result;
}

/** DPL-03: limits and peaks of every container, with the verdict of T01 under them. */
function dpl03(p, t01Verdict) {
  const conteneurs = p.resources();
  return { conteneurs, t01: t01Verdict, verdict: resourceVerdict(conteneurs, t01Verdict) };
}

/** DPL-04: log bound of every container, with the size its log reached. */
function dpl04(p) {
  const conteneurs = p.journals();
  return { conteneurs, verdict: logVerdict(Object.values(conteneurs)) };
}

/**
 * Return to the previous version, as the operator does it: the image in service is kept, the gateway stops with one request
 * running and two waiting, then the previous image starts on the same engine, with the same clients file. The kept image
 * starts last: a second cycle finds it. Each container is recreated: its log is added to `journals` before it goes.
 */
async function previousVersion(p, tag, journals) {
  const delivered = p.gatewayImage();
  p.keepImage();
  const pending = [1, 2, 3].map((rank) => summarize(p.url, `Demande ${rank} avant l'arrêt : le dossier contient trois faits.`));
  await sleep(300);
  const startedAt = performance.now();
  await p.stopGateway();
  const stopMs = Math.round(performance.now() - startedAt);
  const cut = await Promise.all(pending);
  const absent = await summarize(p.url, 'Passerelle arrêtée : le dossier contient trois faits.');
  journals['heimdall, relancée'] = p.gatewayLog();
  const readyMs = await p.goBackTo(tag);
  const previous = p.gatewayImage();
  const served = await summarize(p.url, 'Version précédente : le dossier contient trois faits.');
  const refused = await call(p.url, { token: `${secrets.jeton_argos}x`, body: { text: 'Bonjour' } });
  journals['heimdall, version précédente'] = p.gatewayLog();
  await p.stopGateway();
  const keptReadyMs = await p.goBackTo(KEPT_TAG);
  const kept = p.gatewayImage();
  const again = await summarize(p.url, 'Version gardée : le dossier contient trois faits.');
  journals['heimdall, image gardée'] = p.gatewayLog();
  return {
    image_livree: delivered, image_precedente: previous,
    demandes_en_cours_a_l_arret: { statuts: counts(statusOf(cut)), ...causesOf(cut), plus_longue_ms: Math.max(...cut.map(({ ms }) => ms)) },
    arret_ms: stopMs, passerelle_arretee: { statut: absent.status, ...causeOf(absent) },
    prete_apres_ms: readyMs, meme_jeton: served.status, jeton_inconnu: refused.status, ...causesOf([served, refused]),
    version_livree_relancee: { image: kept, prete_apres_ms: keptReadyMs, statut: again.status, ...causeOf(again) },
    verdict: previous !== delivered && absent.status === null && served.status === 200 && refused.status === 401
      && kept === delivered && again.status === 200 ? 'réussi' : 'échoué',
  };
}

/** T10: the gateway is cut, the previous path still answers, no request is sent twice. */
async function t10(p) {
  const direct = {
    model: parameters.modele, stream: false, format: ARGOS_SCHEMA, options: { temperature: 0, num_predict: 400, seed: 42 },
    messages: [{ role: 'user', content: argosMessage('Article collecté', corpus.articles[2].texte) }],
  };
  // In flight: a blocked simulated engine receives one request from the gateway, which is then killed.
  await simControl(p.simUrl, { mode: 'blocage' });
  const inFlight = summarize(p.simGatewayUrl, 'Demande en vol : le dossier contient trois faits.');
  await sleep(1500);
  const received = (await simStats(p.simUrl)).recus;
  await p.stopSimGateway();
  await inFlight;
  await sleep(4000);
  const resent = (await simStats(p.simUrl)).recus - received;
  await simControl(p.simUrl, { mode: 'ok', delayMs: 20 });
  // Real engine: with the gateway stopped, the direct path answers once.
  await p.stopGateway();
  const before = await p.engineCalls();
  const answer = await p.directEngine(direct);
  let parsed = null;
  try { parsed = JSON.parse(JSON.parse(answer.text).message.content); } catch { /* an unreadable answer stays null */ }
  const calls = (await p.engineCalls()) - before;
  await sleep(3000);
  const later = (await p.engineCalls()) - before;
  const result = {
    chemin_direct: {
      statut: answer.status, ...causeOf(answer),
      resume_conforme_au_schema: typeof parsed?.resume === 'string' && parsed.resume.length > 0, appels_moteur: calls,
      appels_moteur_3_s_plus_tard: later,
    },
    passerelle_tuee_en_vol: { appels_recus_avant: received, renvois_apres_arret: resent },
  };
  result.verdict = answer.status === 200 && result.chemin_direct.resume_conforme_au_schema && calls === 1 && later === 1
    && received === 1 && resent === 0
    ? 'réussi'
    : 'échoué';
  return result;
}

/** What a client in a container reaches: the loopback of the host through the host alias, or the network of Compose. */
async function listening(p) {
  const result = { adresse_ecoute_passerelle: p.listenAddress };
  const port = new URL(p.url).port;
  result.depuis_un_conteneur_via_hote = p.probeFromContainer(port);
  if (p.probeOnNetwork) result.depuis_le_reseau_clients = p.probeOnNetwork();
  return result;
}

// --- Run ----------------------------------------------------------------------------------------------------------

// Checked before the recipe, which lasts several minutes.
if (previousTag && runDocker(['image', 'inspect', `heimdall-gateway:${previousTag}`]).status !== 0) {
  throw new Error(`Image heimdall-gateway:${previousTag} absente : la construire avant la recette`);
}
const p = profile === 'windows' ? await windowsProfile() : await composeProfile();
try {
  report.versions = await p.versions();
  report.disponibilite = { prete_apres_ms: p.readyMs, ...(await p.loaded()) };
  record('disponibilite', report.disponibilite);
  record('demarrage_du_moteur', p.startupRequests);
  record('premieres_demandes', await firstRequests(p));
  record('T01', await t01(p));
  const hostileResult = await hostile(p);
  record('avis_hostiles', hostileResult);
  record('T02', await t02(p));
  record('T03', await t03(p));
  record('D06_corps_volumineux', await oversizedBodies(p));
  record('T04', await t04(p));
  record('T05_defauts_injectes', await t05(p));
  record('T06_refus_ferme', await t06(p));
  if (profile === 'compose') {
    record('DPL-01', await dpl01(p));
    record('DPL-03', dpl03(p, report.controles.T01.verdict));
    record('MOT-08', await p.access());
    report.indetermines.push(...accessGaps(report.controles['MOT-08']));
  }
  record('T10', await t10(p));
  await p.startGateway();
  record('adresse_ecoute', await listening(p));
  report.isolation_moteur_actif = await p.isolation('moteur actif');
  record('isolation_moteur_actif', report.isolation_moteur_actif);
  const real = await t05Real(p);
  record('T05_moteur_reel_arrete', real);
  report.isolation_moteur_arrete = await p.isolation('moteur arrêté');
  record('isolation_moteur_arrete', report.isolation_moteur_arrete);
  record('retour_du_moteur', { prete_apres_ms: await p.restartEngine() });
  await p.stopSimulator?.();
  // Read before the restart, which recreates the containers and their logs.
  const journals = await p.logs();
  if (p.journals) record('DPL-04', dpl04(p));
  if (p.warmRestart) record('redemarrage_a_chaud', { prete_apres_ms: await p.warmRestart() });
  if (previousTag) record('retour_version_precedente', await previousVersion(p, previousTag, journals));
  else if (profile === 'compose') undetermined('Retour à la version précédente', 'image de cette version, dont l\'étiquette se donne en troisième argument');
  // After the last request: its refusals, its failures and the logs of the return are examined too.
  const scan = leakScan({ journaux: journals, corps: failureBodies, causes: probeErrors, muets: RELAYS }, secrets);
  report.fuites = scan.secrets_trouves;
  record('T06_fuites', scan);
  if (scan.journaux_non_lus.length) undetermined(`Fuite dans les journaux : ${scan.journaux_non_lus.join(' ; ')}`, 'lecture de ces journaux');
  undetermined(
    'T05 côté ARGOS : collecte réelle d\'ARGOS avec HEIMDALL arrêté',
    'essai sur une installation d\'ARGOS dont le fournisseur HEIMDALL est activé',
  );
  undetermined('Recette avec ARGOS réelle et un modèle réel', 'exécution des trois tâches de résumé depuis ARGOS, hors de ce dépôt');
  undetermined(
    'Validation de sortie d\'ARGOS sur les avis hostiles',
    'rejeu des sorties par ValidationSortie côté ARGOS ; relecture humaine des résumés suivis',
  );
  undetermined(
    'Durée de lecture de la réponse côté ARGOS',
    'essai sur le code d\'ARGOS (FournisseurHeimdall, FournisseurOllama) face à une réponse qui s\'interrompt',
  );
  undetermined('Mémoire disponible de 24 Go (R-02)', 'essai sur un poste de 24 Go');
  if (profile === 'compose') {
    // Last: the deliberate fault recreates the containers, whose logs are already scanned.
    record('EGR-01', await p.egress([report.controles.T01.simple.statut]));
    report.indetermines.push(...egressGaps(report.controles['EGR-01']));
    undetermined(
      'Sortie vers une destination extérieure au poste, depuis le réseau clients',
      'témoin hors du poste, contraire à SEC-001, ou journal d\'un pare-feu posé par le propriétaire',
    );
    undetermined('Ollama 0.40.22 sous Compose', 'image 0.40.22 absente du poste, non téléchargée');
  } else {
    undetermined(
      'Port natif 11434 sous profil Windows',
      'l\'Ollama du porteur l\'occupe et annonce cloud.disabled=false ; le moteur qualifié écoute sur 127.0.0.1:11500',
    );
  }
} finally {
  await p.close();
}

const reportDir = join(repoDir, 'docs/benchmarks', campaign);
mkdirSync(reportDir, { recursive: true });
const name = join(reportDir, `qualification-${profile}.json`);
writeFileSync(name, `${JSON.stringify(report, null, 2)}\n`);
console.log(`Rapport écrit : ${name} (${statSync(name).size} octets)`);

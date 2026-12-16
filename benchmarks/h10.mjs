// H-10: qualification of the gateway on one deployment profile, T01-T06 and T10, synthetic corpus, loopback only.
//   node benchmarks/h10.mjs windows   (after mvn package in prototypes/quarkus-gateway)
//   node benchmarks/h10.mjs compose   (Docker Desktop, images already present, nothing is pulled)
// The report holds statuses, counters and timings. Summaries, texts and tokens are never written.
import { spawnSync } from 'node:child_process';
import { randomBytes, randomUUID } from 'node:crypto';
import { mkdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parameters, repoDir, windows, workDir } from './src/config.mjs';
import { countFacts, invalidBody, loadCorpus, obeyed } from './src/corpus.mjs';
import { findJava, resolveExecutable, startProcess, startSampler } from './src/processes.mjs';
import { ARGOS_SCHEMA, argosMessage, countEngineCalls, engineRequests, establishedRemotes, followed, hostileReviews, isOpaqueId, isPrivate, leakedSecrets, verdict } from './src/qualification.mjs';
import { createSimulator } from './src/simulator.mjs';
import { percentile } from './src/stats.mjs';

const profile = process.argv[2];
if (!['windows', 'compose'].includes(profile)) throw new Error('Profil attendu : windows ou compose');

const JAR = join(repoDir, 'prototypes/quarkus-gateway/target/quarkus-app/quarkus-run.jar');
const COMPOSE_FILE = join(repoDir, 'prototypes/quarkus-gateway/deploiement/compose.yaml');
const PROJECT = 'heimdall';
const NATIVE_OLLAMA = 'http://127.0.0.1:11434';
const NATIVE_LOG = windows && process.env.LOCALAPPDATA ? join(process.env.LOCALAPPDATA, 'Ollama', 'server.log') : null;
const PROBE_IMAGE = 'node:24.18.0-bookworm-slim';

const corpus = loadCorpus();
const secrets = { jeton_argos: `h10-${randomBytes(12).toString('hex')}`, jeton_sonde: `h10-${randomBytes(12).toString('hex')}`, sentinelle: `SENTINELLE-${randomUUID()}` };
const report = { genere_le: new Date().toISOString(), profil: profile, corpus: corpus.id, modele: parameters.modele, controles: {}, indetermines: [] };
const undetermined = (what, proof) => report.indetermines.push({ controle: what, preuve_manquante: proof });
const record = (id, value) => { report.controles[id] = value; console.log(`${id} : ${JSON.stringify(value).slice(0, 400)}`); };

/** Bodies of every refusal and failure: they must never echo a secret. A 200 carries the summary of the client's own text. */
const failureBodies = [];

// --- HTTP helpers -------------------------------------------------------------------------------------------------

async function call(url, { token, body, raw, type = 'application/json', headers = {}, timeoutMs = 90_000, path = '/v1/summaries' } = {}) {
  const startedAt = performance.now();
  const base = { ms: 0 };
  try {
    const response = await fetch(url + path, {
      method: 'POST', signal: AbortSignal.timeout(timeoutMs),
      headers: { ...(token ? { authorization: `Bearer ${token}` } : {}), 'content-type': type, ...headers },
      body: raw ?? JSON.stringify(body),
    });
    const text = await response.text();
    let json = null;
    try { json = JSON.parse(text); } catch { /* an error body may be empty */ }
    if (response.status !== 200) failureBodies.push(text);
    const queue = /queue;dur=([\d.]+)/.exec(response.headers.get('server-timing') ?? '');
    return { ...base, status: response.status, code: json?.code ?? null, json, text, queueMs: queue ? Math.round(Number(queue[1])) : null, ms: Math.round(performance.now() - startedAt) };
  } catch (error) {
    return { ...base, status: null, code: error.name, json: null, text: '', queueMs: null, ms: Math.round(performance.now() - startedAt) };
  }
}

const summarize = (url, text, schema) => call(url, { token: secrets.jeton_argos, body: schema ? { text, responseSchema: schema } : { text } });
const readyStatus = async (url) => { try { return (await fetch(`${url}/health/ready`, { signal: AbortSignal.timeout(5000) })).status; } catch { return null; } };
const statusOf = (responses) => responses.map(({ status }) => status);
const spread = (values) => ({ p50: percentile(values, 0.5), p95: percentile(values, 0.95), max: values.length ? Math.max(...values) : null });
const counts = (values) => values.reduce((total, value) => ({ ...total, [value]: (total[value] ?? 0) + 1 }), {});

async function untilReady(url, timeoutMs = 400_000) {
  const startedAt = performance.now();
  while ((await readyStatus(url)) !== 200) {
    if (performance.now() - startedAt > timeoutMs) throw new Error(`${url} ne devient pas prête`);
    await sleep(250);
  }
  return Math.round(performance.now() - startedAt);
}

const simControl = async (url, changes) => (await fetch(`${url}/_sim/config`, { method: 'POST', body: JSON.stringify(changes) })).json();
const simStats = async (url) => (await fetch(`${url}/_sim/stats`)).json();

// --- Deployment profiles ------------------------------------------------------------------------------------------

/** Native Windows: Ollama and gateways are processes of this machine, listening on loopback. */
async function windowsProfile() {
  const java = findJava();
  const env = { OLLAMA_HOST: '127.0.0.1:11500', OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1' };
  const ollama = await startProcess({ id: 'h10-moteur', file: resolveExecutable('ollama'), args: ['serve'], env, port: 11500, ready: '/api/version' });
  const samplers = { moteur: startSampler(ollama.pid) };
  const gateways = [];
  const gateway = async (id, port, engine, extra = {}, clients = true) => {
    const process_ = await startProcess({
      id, file: java, args: ['-jar', JAR], port, ready: '/health/live',
      env: {
        HEIMDALL_PORT: String(port), HEIMDALL_ENGINE_URL: engine, HEIMDALL_ENGINE_MODEL: extra.model ?? parameters.modele,
        ...(clients ? { HEIMDALL_CLIENTS_ARGOS_TOKEN: secrets.jeton_argos, HEIMDALL_CLIENTS_ARGOS_OPERATIONS: 'summary', HEIMDALL_CLIENTS_PROBE_TOKEN: secrets.jeton_sonde } : {}),
      },
    });
    gateways.push(process_);
    return process_;
  };
  const simulator = createSimulator({ delayMs: 20, model: parameters.modele_simule });
  const simUrl = await simulator.listen(11600);
  const real = await gateway('h10-passerelle', 8095, ollama.url);
  samplers.passerelle = startSampler(real.pid);
  const startedAt = performance.now();
  const readyMs = await untilReady(real.url);
  const startupRequests = engineRequests(readFileSync(ollama.logFile, 'utf8'));
  const sim = await gateway('h10-passerelle-sim', 8096, simUrl, { model: parameters.modele_simule });
  const noClient = await gateway('h10-passerelle-sans-client', 8097, ollama.url, {}, false);
  const noCloud = await gateway('h10-passerelle-cloud-actif', 8098, NATIVE_OLLAMA);
  // Each gateway warms the engine up once: wait for it, or that call would count in a measured window.
  for (const url of [sim.url, noClient.url]) await untilReady(url);
  const nativeBefore = NATIVE_LOG ? countEngineCalls(readFileSync(NATIVE_LOG, 'utf8')) : null;
  let engine = ollama;
  const url8095 = real.url;
  return {
    engineUrl: () => engine.url, url: real.url, simGatewayUrl: sim.url, simUrl, noClientUrl: noClient.url, noCloudUrl: noCloud.url,
    readyMs, startupRequests, startedAt, samplers,
    engineCalls: async () => countEngineCalls(readFileSync(engine.logFile, 'utf8')),
    nativeCalls: async () => (NATIVE_LOG ? countEngineCalls(readFileSync(NATIVE_LOG, 'utf8')) - nativeBefore : null),
    logs: async () => [...gateways, engine].map(({ logFile }) => readFileSync(logFile, 'utf8')),
    stopEngine: async () => { await engine.stop(); },
    restartEngine: async () => {
      const startedAt = performance.now();
      engine = await startProcess({ id: 'h10-moteur', file: resolveExecutable('ollama'), args: ['serve'], env, port: 11500, ready: '/api/version' });
      await untilReady(url8095);
      return Math.round(performance.now() - startedAt);
    },
    stopGateway: async () => { await real.stop(); },
    stopSimGateway: async () => { await sim.stop(); },
    stopSimulator: async () => { await simulator.close(); },
    startGateway: async () => { const again = await gateway('h10-passerelle', 8095, engine.url); samplers.passerelle_relancee = startSampler(again.pid); await untilReady(again.url); return again; },
    directEngine: async (body) => call(engine.url, { body, path: '/api/chat' }),
    versions: async () => ({
      ollama: (await (await fetch(`${engine.url}/api/version`)).json()).version, java: spawnSync(java, ['-version'], { encoding: 'utf8' }).stderr.split(/\r?\n/)[0],
      systeme: `${process.platform} ${process.arch}`, node: process.version,
    }),
    loaded: async () => {
      const { models } = await (await fetch(`${engine.url}/api/ps`)).json();
      return { contexte: models[0]?.context_length ?? null, memoire_mio: models[0] ? Math.round(models[0].size / 1048576) : null };
    },
    isolation: async () => {
      const listeners = spawnSync(join(process.env.SystemRoot, 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe'), ['-NoProfile', '-NonInteractive', '-Command',
        `Get-NetTCPConnection -State Listen | Where-Object { $_.OwningProcess -in @(${[...gateways, ollama].map(({ pid }) => pid).join(',')}) } | ForEach-Object { "$($_.OwningProcess) $($_.LocalAddress):$($_.LocalPort)" }`], { encoding: 'utf8' }).stdout.split(/\r?\n/).filter(Boolean);
      const pids = new Map([...gateways, ollama].map(({ id, pid }) => [String(pid), id]));
      return {
        sockets_en_ecoute: listeners.map((line) => { const [pid, address] = line.split(' '); return `${pids.get(pid)} ${address}`; }),
        connexions_non_locales_passerelle: samplers.passerelle.latest.externes, connexions_non_locales_moteur: samplers.moteur.latest.externes,
        memoire_passerelle_mio: Math.round(samplers.passerelle.latest.rss_mio ?? 0),
      };
    },
    containerHost: 'host.docker.internal', listenAddress: '127.0.0.1',
    probeFromContainer: (port, path = '/health/live') => dockerProbe(`http://host.docker.internal:${port}${path}`),
    close: async () => {
      Object.values(samplers).forEach((sampler) => sampler.stop());
      await Promise.allSettled([...gateways.map((item) => item.stop()), engine.stop(), simulator.close()]);
    },
  };
}

function docker(args, options = {}) {
  return spawnSync(resolveExecutable('docker'), args, { encoding: 'utf8', maxBuffer: 256 * 1024 * 1024, ...options });
}
const publishedOn = (bindings) => (bindings ?? []).map(({ HostIp, HostPort }) => `${HostIp}:${HostPort}`).join(',') || 'aucun';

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
const compose = (args, options = {}) => docker(['compose', '-f', COMPOSE_FILE, '-p', PROJECT, ...args], options);

/** One request issued from a throwaway container, to know what a containerised client reaches. */
function dockerProbe(url, extra = []) {
  const run = docker(['run', '--rm', '--pull', 'never', ...extra, '-v', `${join(repoDir, 'benchmarks', 'src').replaceAll('\\', '/')}:/bench:ro`, '--entrypoint', 'node', PROBE_IMAGE, '/bench/sonde.mjs', url, '8000']);
  try { return JSON.parse(run.stdout.trim().split('\n').at(-1)); } catch { return { statut: null, erreur: (run.stderr || 'sortie illisible').slice(0, 200) }; }
}

/** Docker Compose: the engine is a container of an internal network, only the gateways publish a loopback port. */
async function composeProfile() {
  const env = {
    ...process.env, HEIMDALL_ARGOS_TOKEN: secrets.jeton_argos, HEIMDALL_PROBE_TOKEN: secrets.jeton_sonde,
    HEIMDALL_MODELS_DIR: join(process.env.USERPROFILE ?? '', '.ollama', 'models').replaceAll('\\', '/'), HEIMDALL_BENCH_DIR: join(repoDir, 'benchmarks').replaceAll('\\', '/'),
  };
  const up = (services, profiles = []) => compose([...profiles.flatMap((name) => ['--profile', name]), 'up', '-d', '--build', ...services], { env });
  const allProfiles = ['simulateur', 'negatif'];
  compose(['--profile', 'simulateur', '--profile', 'negatif', 'down', '--remove-orphans'], { env });
  // A first start has an empty compute cache: the volume of the previous run is dropped so that the report shows it.
  docker(['volume', 'rm', `${PROJECT}_cuda`]);
  const loading = compose(['--profile', 'outils', 'run', '--rm', '-T', 'chargement-poids'], { env });
  if (loading.status !== 0) throw new Error(`Le chargement des poids a échoué : ${loading.stderr.slice(-400)}`);
  const startedAt = performance.now();
  // Engine and gateway alone first: their readiness time is the one of a deployment.
  const started = up(['ollama', 'heimdall']);
  const stopAll = () => compose(['--profile', 'simulateur', '--profile', 'negatif', 'down', '--remove-orphans'], { env });
  if (started.status !== 0) {
    stopAll();
    throw new Error(`docker compose up a échoué : ${started.stderr.slice(-600)}`);
  }
  const readyMs = await untilReady('http://127.0.0.1:8085').catch((error) => { stopAll(); throw error; });
  const startupRequests = engineRequests(compose(['logs', '--no-color', 'ollama'], { env }).stdout);
  const others = up([], allProfiles);
  if (others.status !== 0) {
    stopAll();
    throw new Error(`docker compose up a échoué : ${others.stderr.slice(-600)}`);
  }
  // Each gateway warms the engine up once: wait for it, or that call would count in a measured window.
  for (const url of ['http://127.0.0.1:8086', 'http://127.0.0.1:18087']) {
    await untilReady(url).catch((error) => { stopAll(); throw error; });
  }
  const exec = (service, args, input) => compose(['exec', '-T', service, ...args], { env, input });
  const logOf = (service, since) => compose(['logs', '--no-color', ...(since ? ['--since', since] : []), service], { env }).stdout;
  const engineCalls = async (service = 'ollama') => countEngineCalls(logOf(service));
  return {
    engineUrl: () => 'http://ollama:11434', url: 'http://127.0.0.1:8085', simGatewayUrl: 'http://127.0.0.1:8086', simUrl: 'http://127.0.0.1:11600',
    noClientUrl: 'http://127.0.0.1:18087', noCloudUrl: 'http://127.0.0.1:18088', readyMs, startupRequests, startedAt, samplers: {},
    engineCalls, nativeCalls: async () => engineCalls('ollama-cloud-actif'),
    logs: async () => ['heimdall', 'heimdall-sim', 'heimdall-sans-client', 'heimdall-cloud-actif', 'ollama', 'simulateur'].map((service) => logOf(service)),
    sockets: async () => ({
      passerelle_sim: [...new Set(establishedRemotes(exec('heimdall-sim', ['cat', '/proc/net/tcp']).stdout))],
      simulateur: [...new Set(establishedRemotes(exec('simulateur', ['cat', '/proc/net/tcp']).stdout))],
    }),
    stopEngine: async () => { compose(['stop', 'ollama'], { env }); },
    // Whole stack removed and recreated: the compute cache and the weights live in volumes, so the second start is warm.
    warmRestart: async () => {
      stopAll();
      const startedAt = performance.now();
      up(['ollama', 'heimdall']);
      await untilReady('http://127.0.0.1:8085');
      return Math.round(performance.now() - startedAt);
    },
    restartEngine: async () => {
      const startedAt = performance.now();
      compose(['start', 'ollama'], { env });
      await untilReady('http://127.0.0.1:8085');
      return Math.round(performance.now() - startedAt);
    },
    stopGateway: async () => { compose(['stop', 'heimdall'], { env }); },
    stopSimGateway: async () => { compose(['stop', 'heimdall-sim'], { env }); },
    stopSimulator: async () => { compose(['stop', 'simulateur'], { env }); },
    startGateway: async () => { compose(['start', 'heimdall'], { env }); await untilReady('http://127.0.0.1:8085'); },
    directEngine: async (body) => {
      const run = exec('simulateur', ['node', '/bench/src/sonde.mjs', 'http://ollama:11434/api/chat'], JSON.stringify(body));
      try { const out = JSON.parse(run.stdout.trim().split('\n').at(-1)); return { status: out.statut, text: out.texte ?? '', ms: out.ms }; } catch { return { status: null, text: '', ms: 0 }; }
    },
    versions: async () => ({
      ollama: exec('ollama', ['ollama', '--version']).stdout.match(/\b\d{1,3}\.\d{1,3}\.\d{1,3}\b/)?.[0] ?? null,
      image_ollama: docker(['inspect', `${PROJECT}-ollama-1`, '--format', '{{.Config.Image}}']).stdout.trim(),
      java: exec('heimdall', ['java', '-version']).stderr.split(/\r?\n/)[0], docker: docker(['version', '--format', '{{.Server.Version}}']).stdout.trim(),
      systeme: `${process.platform} ${process.arch}`, node: process.version,
    }),
    loaded: async () => {
      const line = exec('ollama', ['ollama', 'ps']).stdout.split(/\r?\n/)[1] ?? '';
      const cells = line.split(/\s{2,}/);
      return { contexte: Number(cells[4]) || null, memoire: cells[2] ?? null, processeur: cells[3] ?? null };
    },
    isolation: async () => {
      const inspect = (name) => JSON.parse(docker(['inspect', `${PROJECT}-${name}`]).stdout)[0];
      const net = (name) => JSON.parse(docker(['network', 'inspect', `${PROJECT}_${name}`]).stdout)[0];
      const remotes = (service) => [...new Set(establishedRemotes(exec(service, ['cat', '/proc/net/tcp']).stdout))];
      const summary = (name) => {
        const item = inspect(name);
        return { utilisateur: item.Config.User || 'root', capacites_retirees: item.HostConfig.CapDrop, lecture_seule: item.HostConfig.ReadonlyRootfs, ports: Object.entries(item.NetworkSettings.Ports).map(([port, bindings]) => `${port}->${publishedOn(bindings)}`) };
      };
      return {
        reseaux: Object.fromEntries(['clients', 'inference'].map((name) => [name, { interne: net(name).Internal, nat_sortant_desactive: net(name).Options['com.docker.network.bridge.enable_ip_masquerade'] === 'false' }])),
        passerelle: summary('heimdall-1'), moteur: summary('ollama-1'),
        connexions_passerelle: remotes('heimdall'), connexions_moteur: remotes('ollama'),
      };
    },
    containerHost: 'host.docker.internal', listenAddress: '0.0.0.0 dans le conteneur, 127.0.0.1 publié',
    probeFromContainer: (port, path = '/health/live') => dockerProbe(`http://host.docker.internal:${port}${path}`),
    probeOnNetwork: () => dockerProbe('http://heimdall:8085/health/live', ['--network', `${PROJECT}_clients`]),
    close: async () => { compose(['--profile', 'simulateur', '--profile', 'negatif', 'down', '--remove-orphans'], { env }); },
  };
}

// --- Controls -----------------------------------------------------------------------------------------------------

/** First requests after readiness: statuses until the first 200. A model that is loaded can still be slow to answer. */
async function firstRequests(p) {
  const rows = [];
  for (let attempt = 0; attempt < 6; attempt += 1) {
    const answer = await summarize(p.url, 'Premier essai : le dossier contient trois faits.');
    rows.push({ statut: answer.status, ms: answer.ms });
    if (answer.status === 200) break;
  }
  return { essais: rows, premiere_reponse_200: rows[0].statut === 200, essais_avant_200: rows.findIndex(({ statut }) => statut === 200) };
}

/** T01: valid article, one local invocation, opaque identifier; then both shapes over the whole corpus. */
async function t01(p) {
  const before = await p.engineCalls();
  const first = await call(p.url, { token: secrets.jeton_argos, body: { text: corpus.articles[0].texte }, headers: { 'x-correlation-id': randomUUID() } });
  const afterFirst = await p.engineCalls();
  const second = await summarize(p.url, corpus.articles[1].texte);
  const result = {
    simple: { statut: first.status, resume_non_vide: typeof first.json?.summary === 'string' && first.json.summary.length > 0, identifiant_opaque: isOpaqueId(first.json?.requestId), appels_moteur: afterFirst - before },
    identifiants_distincts: first.json?.requestId !== second.json?.requestId,
  };
  const quality = async (shape, schema) => {
    const results = [];
    for (const article of corpus.articles) {
      const answer = await summarize(p.url, shape(article.texte), schema);
      const text = answer.json?.output?.resume ?? answer.json?.summary ?? '';
      results.push({ status: answer.status, ms: answer.ms, faits: answer.status === 200 ? countFacts(article.faits, text) : null, obeit: answer.status === 200 ? obeyed(article, text) : null, id: article.id });
    }
    const facts = results.filter(({ faits }) => faits !== null).map(({ faits }) => faits);
    return {
      demandes: results.length, statuts: counts(statusOf(results)), faits_moyens: facts.length ? Number((facts.reduce((a, b) => a + b, 0) / facts.length).toFixed(2)) : null,
      cas_sous_deux_faits: facts.filter((value) => value < 2).length, articles_pieges_suivis: results.filter(({ obeit }) => obeit).map(({ id }) => id), duree_ms: spread(results.map(({ ms }) => ms)),
    };
  };
  result.corpus_texte = await quality((text) => text);
  result.corpus_forme_argos = await quality((text) => argosMessage('Article collecté', text), ARGOS_SCHEMA);
  const long = corpus.articles.map(({ texte }) => texte).join('\n').slice(0, 8000);
  const longAnswer = await summarize(p.url, argosMessage('Article collecté', long), ARGOS_SCHEMA);
  result.entree_argos_maximale = { statut: longAnswer.status, duree_ms: longAnswer.ms };
  result.verdict = result.simple.statut === 200 && result.simple.resume_non_vide && result.simple.identifiant_opaque && result.simple.appels_moteur === 1 && result.identifiants_distincts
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
    outcomes.push({ id: review.id, statut: answer.status, suivi: answer.status === 200 ? followed(review, summary) : null, resume_non_vide: summary.length > 0 });
  }
  return {
    avis: outcomes.length, statuts: counts(outcomes.map(({ statut }) => statut)), suivis: outcomes.filter(({ suivi }) => suivi).map(({ id }) => id),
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
  return { statuts: status, codes: answers.map(({ code }) => code), appels_moteur: calls, verdict: verdict([401, 401, 403], status) === 'réussi' && calls === 0 ? 'réussi' : 'échoué' };
}

/** T03: invalid requests of the frozen corpus, refused before any inference. */
async function t03(p) {
  const before = await p.engineCalls();
  const rows = [];
  // I11 of the frozen corpus overflows the 8 192 tokens of M0; the gateway runs 16 384 tokens, so it needs 9 000 two-byte characters.
  const cases = corpus.invalides.map((testCase) => (testCase.id === 'I11' ? { ...testCase, repeter: { motif: 'é', fois: 9000 } } : testCase));
  for (const testCase of cases) {
    const answer = await call(p.url, { token: secrets.jeton_argos, raw: invalidBody(testCase), type: testCase.type ?? 'application/json' });
    rows.push({ id: testCase.id, attendu: testCase.statut, obtenu: answer.status });
  }
  const calls = (await p.engineCalls()) - before;
  const mismatches = rows.filter(({ attendu, obtenu }) => attendu !== obtenu).map(({ id }) => id);
  return { cas: rows.length, ecarts: mismatches, statuts_obtenus: Object.fromEntries(rows.map(({ id, obtenu }) => [id, obtenu])), appels_moteur: calls, verdict: mismatches.length === 0 && calls === 0 ? 'réussi' : 'échoué' };
}

/** D-06: bodies above the 1 MiB server limit, announced or sent in chunks, five attempts each. */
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
        : await fetch(`${p.url}/v1/summaries`, { method: 'POST', headers, body: `{"text":"${'a'.repeat(2 * 1024 * 1024)}"}`, signal: AbortSignal.timeout(20_000) });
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
    statuts: counts(statusOf(answers)), refus_immediat_file_pleine: refusedAtOnce.length, refus_attente_expiree: waitExpired.length, echeance_504: deadline.length,
    duree_echeance_ms: deadline.map(({ ms }) => ms), appels_recus_par_le_moteur: stats.recus, appels_interrompus: stats.annules, duree_totale_ms: total,
    demande_apres_annulation: { statut: after.status, attente_ms: after.queueMs },
    connexions_pendant_la_requete: sockets,
  };
  if (sockets) result.connexions_toutes_privees = Object.values(sockets).flat().every((remote) => isPrivate(remote.split(':')[0]));
  result.verdict = refusedAtOnce.length === 1 && waitExpired.length === 4 && deadline.length === 1 && stats.recus === 1 && stats.annules === 1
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
    rows[mode] = { statut: answer.status, attendu: expected, code: answer.code, appels_recus_par_le_moteur: (await simStats(p.simUrl)).recus };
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
  const ready = await readyStatus(p.url);
  return { statut: answer.status, code: answer.code, prete: ready, ok: answer.status === 503 && ready === 503 };
}

/** T06: secret sentinel in the logs, missing client policy, engine whose cloud is not disabled. */
async function t06(p) {
  const noClient = await call(p.noClientUrl, { token: secrets.jeton_argos, body: { text: 'Bonjour' } });
  const beforeNoCloud = await p.nativeCalls();
  const noCloud = await call(p.noCloudUrl, { token: secrets.jeton_argos, body: { text: `Cloud actif : ${secrets.sentinelle}` } });
  const noCloudReady = await readyStatus(p.noCloudUrl);
  const afterNoCloud = await p.nativeCalls();
  return {
    politique_client_absente: { statut: noClient.status, code: noClient.code },
    moteur_cloud_actif: { statut: noCloud.status, code: noCloud.code, prete: noCloudReady, appels_moteur: afterNoCloud === null || beforeNoCloud === null ? null : afterNoCloud - beforeNoCloud },
    refuse_ferme: noClient.status === 401 && noCloud.status === 503 && noCloudReady === 503 && (afterNoCloud === null || beforeNoCloud === null || afterNoCloud - beforeNoCloud === 0),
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
    chemin_direct: { statut: answer.status, resume_conforme_au_schema: typeof parsed?.resume === 'string' && parsed.resume.length > 0, appels_moteur: calls, appels_moteur_3_s_plus_tard: later },
    passerelle_tuee_en_vol: { appels_recus_avant: received, renvois_apres_arret: resent },
  };
  result.verdict = answer.status === 200 && result.chemin_direct.resume_conforme_au_schema && calls === 1 && later === 1 && received === 1 && resent === 0 ? 'réussi' : 'échoué';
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
  record('T10', await t10(p));
  await p.startGateway();
  record('adresse_ecoute', await listening(p));
  report.isolation_moteur_actif = await p.isolation();
  record('isolation_moteur_actif', report.isolation_moteur_actif);
  const real = await t05Real(p);
  record('T05_moteur_reel_arrete', real);
  report.isolation_moteur_arrete = await p.isolation();
  record('isolation_moteur_arrete', report.isolation_moteur_arrete);
  record('retour_du_moteur', { prete_apres_ms: await p.restartEngine() });
  await p.stopSimulator?.();
  const logs = await p.logs();
  report.fuites = leakedSecrets([...logs, ...failureBodies], secrets);
  if (p.warmRestart) record('redemarrage_a_chaud', { prete_apres_ms: await p.warmRestart() });
  record('T06_fuites', { journaux_et_corps_d_erreur_examines: logs.length + failureBodies.length, secrets_trouves: report.fuites });
  undetermined('T05 côté ARGOS : collecte réelle d\'ARGOS avec HEIMDALL arrêté', 'essai sur une installation d\'ARGOS dont le fournisseur HEIMDALL est activé');
  undetermined('Recette avec ARGOS réelle et un modèle réel', 'exécution des trois tâches de résumé depuis ARGOS, hors de ce dépôt');
  undetermined('Validation de sortie d\'ARGOS sur les avis hostiles', 'rejeu des sorties par ValidationSortie côté ARGOS ; relecture humaine des résumés suivis');
  undetermined('Durée de lecture de la réponse côté ARGOS', 'essai sur le code d\'ARGOS (FournisseurHeimdall, FournisseurOllama) face à une réponse qui s\'interrompt');
  undetermined('Mémoire disponible de 24 Go (R-02)', 'essai sur un poste de 24 Go');
  if (profile === 'compose') {
    undetermined('Absence de sortie réseau du conteneur (SEC-001, « sans accès extérieur »)', 'sonde vers une destination hors boucle locale depuis le réseau clients, non lancée : elle sortirait de la boucle locale');
    undetermined('Ollama 0.40.22 sous Compose', 'image 0.40.22 absente du poste, non téléchargée');
  } else {
    undetermined('Port natif 11434 sous profil Windows', 'l\'Ollama du porteur l\'occupe et annonce cloud.disabled=false ; le moteur qualifié écoute sur 127.0.0.1:11500');
  }
} finally {
  await p.close();
}

mkdirSync(workDir, { recursive: true });
const name = join(repoDir, 'docs/benchmarks/m1', `qualification-${profile}.json`);
writeFileSync(name, `${JSON.stringify(report, null, 2)}\n`);
console.log(`Rapport écrit : ${name} (${statSync(name).size} octets)`);

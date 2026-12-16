// H-10: recipe of the gateway with a real ARGOS server, on a disposable instance, loopback only, synthetic data.
//   ARGOS_DIR=<ARGOS checkout> node benchmarks/recette-argos.mjs
// Before: `mvn package` in prototypes/quarkus-gateway and in <ARGOS_DIR>/argos-server; Docker images postgres:18 and
// quay.io/keycloak/keycloak:26.7.4 already present (nothing is pulled).
// The report holds states and counters. Summaries, texts and tokens are never written.
import { spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { existsSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { freemem } from 'node:os';
import { dirname, join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { pathToFileURL } from 'node:url';
import { parameters, repoDir } from './src/config.mjs';
import { sha256 } from './src/corpus.mjs';
import { findJava, resolveExecutable, startProcess, startSampler } from './src/processes.mjs';
import { aiCallRows, engineRequests, leakedSecrets } from './src/qualification.mjs';

const ARGOS_DIR = process.env.ARGOS_DIR;
if (!ARGOS_DIR || !existsSync(join(ARGOS_DIR, 'e2e', 'support', 'pile.mjs'))) throw new Error('ARGOS_DIR doit désigner un dépôt ARGOS');
const JAR = join(repoDir, 'prototypes/quarkus-gateway/target/quarkus-app/quarkus-run.jar');
const ARGOS_JAR = join(ARGOS_DIR, 'argos-server/target/quarkus-app/quarkus-run.jar');
for (const jar of [JAR, ARGOS_JAR]) if (!existsSync(jar)) throw new Error(`Application non construite : ${jar}`);

const PORTS = { base: 55433, keycloak: 8181, sources: 8099, argos: 8090, passerelle: 8085, moteur: 11500, ollamaDirect: 11601 };
const PROJECT = 'argos-h10';
const KEYCLOAK = `${PROJECT}-keycloak`;
const KEYCLOAK_IMAGE = 'quay.io/keycloak/keycloak:26.7.4';
const ISSUER = `http://localhost:${PORTS.keycloak}/realms/argos`;
const API = `http://localhost:${PORTS.argos}`;
/** Test client of the ARGOS test realm, read from the realm file that Keycloak imports. */
const REALM_FILE = join(ARGOS_DIR, 'argos-server/src/test/resources/keycloak/argos-realm.json');
const TEST_CLIENT = JSON.parse(readFileSync(REALM_FILE, 'utf8')).clients.find(({ clientId }) => clientId === 'argos-server');
const WAIT_MS = 180_000;
/** Time left to the summaries that ARGOS asks for in the background. */
const BACKGROUND_SUMMARIES_MS = 5000;
/** Controls of the recipe: one that did not run is published as undetermined. */
const CONTROLS = [
  'resume_alerte', 'resume_actualite', 'appels_ia_passerelle_active', 'journal_passerelle', 'trois_resumes',
  'T05_collecte_passerelle_arretee', 'demandes_recues_par_le_moteur', 'connexions_non_locales_argos', 'fuite_du_jeton',
];
const MINIMUM_FREE_BYTES = 2 * 1024 ** 3;
/** Heap and container limits: the recipe checks behaviour, and shares the machine with other work. */
const LIMITS = { passerelle: '-Xmx256m', argos: '-Xmx512m', keycloak: '1g' };

// The ARGOS end-to-end stack defines the simulated sources and the scheduled jobs: reused, not copied.
process.env.ARGOS_E2E_PORT_SOURCES = String(PORTS.sources);
const { ENVIRONNEMENT_SERVEUR } = await import(pathToFileURL(join(ARGOS_DIR, 'e2e/support/pile.mjs')));
const { identificationBaseE2E, ROLES_BASE_E2E } = await import(pathToFileURL(join(ARGOS_DIR, 'e2e/support/base-e2e.mjs')));

const token = `h10-${randomBytes(12).toString('hex')}`;
const report = {
  genere_le: new Date().toISOString(), commande: 'ARGOS_DIR=<dépôt ARGOS> node benchmarks/recette-argos.mjs',
  modele: parameters.modele, limites_memoire: LIMITS, controles: {},
};
const record = (id, value) => { report.controles[id] = value; console.log(`${id} : ${JSON.stringify(value)}`); };

const docker = (args, options = {}) => {
  const run = spawnSync(resolveExecutable('docker'), args, { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024, ...options });
  if (run.status !== 0) throw new Error(`docker ${args.slice(0, 3).join(' ')} : ${(run.stderr ?? '').slice(-600)}`);
  return run.stdout;
};
const database = (args, options = {}) => docker(['compose', '-f', join(ARGOS_DIR, 'e2e/compose.yaml'), '-p', PROJECT, ...args],
  { env: { ...process.env, ARGOS_E2E_PORT_BASE: String(PORTS.base) }, ...options });
const psql = (args, input) => database(['exec', '-T', 'postgres', 'psql', '-U', ROLES_BASE_E2E.proprietaire, '-d', 'argos', '-v', 'ON_ERROR_STOP=1', '-q', ...args], { input });
const dataset = (file, variables) => psql(Object.entries(variables).flatMap(([name, value]) => ['-v', `${name}=${value}`]), readFileSync(join(ARGOS_DIR, 'e2e/donnees', file)));

/** AI calls of ARGOS grouped by task, provider and outcome, as its own journal holds them. */
const aiCalls = () => aiCallRows(psql(['-t', '-A', '-F', '|'],
  'SELECT tache, fournisseur, issue, count(*) FROM ia_appel GROUP BY 1, 2, 3 ORDER BY 1, 2, 3;'));

function requireFreeMemory() {
  if (freemem() < MINIMUM_FREE_BYTES) throw new Error('Arrêt : moins de 2 Gio de mémoire libre');
}

/** Fingerprint of the application archives of a Quarkus build. */
const fingerprint = (runner) => {
  const dir = join(dirname(runner), 'app');
  return sha256(readdirSync(dir).sort().map((name) => sha256(readFileSync(join(dir, name)))).join(''));
};
const commit = (dir) => spawnSync(resolveExecutable('git'), ['-C', dir, 'rev-parse', 'HEAD'], { encoding: 'utf8' }).stdout.trim();

async function until(what, probe, timeoutMs = WAIT_MS) {
  const startedAt = performance.now();
  let lastError;
  for (;;) {
    const found = await probe().catch((error) => { lastError = error; return null; });
    if (found) return found;
    if (performance.now() - startedAt > timeoutMs) throw new Error(`Attente dépassée : ${what}`, { cause: lastError });
    await sleep(1000);
  }
}

async function bearer(user) {
  const response = await fetch(`${ISSUER}/protocol/openid-connect/token`, {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'password', client_id: TEST_CLIENT.clientId, client_secret: TEST_CLIENT.secret, username: user, password: user }),
  });
  if (!response.ok) throw new Error(`jeton de ${user} : ${response.status}`);
  return (await response.json()).access_token;
}

async function request(user, path, { method = 'GET', body } = {}) {
  return fetch(API + path, {
    method, signal: AbortSignal.timeout(60_000),
    headers: { authorization: `Bearer ${await bearer(user)}`, accept: 'application/json', ...(body ? { 'content-type': 'application/json' } : {}) },
    ...(body ? { body: JSON.stringify(body) } : {}),
  });
}

async function api(user, path, options = {}) {
  const response = await request(user, path, options);
  if (!response.ok) throw new Error(`${options.method ?? 'GET'} ${path} (${user}) : ${response.status}`);
  return response.status === 204 ? null : response.json();
}

// --- Test accounts and spaces, as the ARGOS end-to-end preparation creates them ----------------------------------

const space = async (user, name) => (await api(user, '/api/v1/espaces')).find((item) => item.nom === name)
  ?? api(user, '/api/v1/espaces', { method: 'POST', body: { nom: name } });

async function account(user) {
  if ((await request(user, '/api/v1/moi')).status === 200) return;
  const home = await space('alice', 'Espace recette accueil');
  await api('alice', `/api/v1/espaces/${home.id}/invitations`, { method: 'POST', body: { email: `${user}@argos.test`, role: 'LECTEUR' } });
  await api(user, '/api/v1/moi');
}

async function member(admin, target, user, role) {
  const invitation = await api(admin, `/api/v1/espaces/${target.id}/invitations`, { method: 'POST', body: { email: `${user}@argos.test`, role } });
  await api(user, '/api/v1/moi');
  await api(user, `/api/v1/invitations/${invitation.id}/acceptation`, { method: 'POST' });
}

// --- Simulated sources and collection ---------------------------------------------------------------------------

const PROJECT_ID = '0e2e0000-0000-4000-8000-0000000000c1';
const FORGES = {
  '/gitlab/api/v4/projects/e2e%2Fchaine-front/jobs/artifacts/main/raw/bom.cdx.json?job=sbom': 'sbom-front-v1.json',
  '/github/repos/e2e/chaine-api/contents/bom.json?ref=main': 'sbom-api-v1.json',
};
const FORGES_NEW_COMPONENT = { ...FORGES, '/github/repos/e2e/chaine-api/contents/bom.json?ref=main': 'sbom-api-v2.json' };
const ADVISORY_LIB = { id: 'E2E-CHAINE-0001', modified: '2026-11-19T01:00:00Z', fichier: 'osv-E2E-CHAINE-0001.json' };
const ADVISORY_NEW = { id: 'E2E-CHAINE-0002', modified: '2026-11-19T01:00:01Z', fichier: 'osv-E2E-CHAINE-0002.json' };
const NEWS = (number) => `0e2e0000-0000-4000-8000-0000000007${number}`;

async function publish(osv, forges) {
  const response = await fetch(`http://localhost:${PORTS.sources}/__etat`, { method: 'PUT', body: JSON.stringify({ osv, forges }) });
  if (response.status !== 204) throw new Error(`sources simulées : ${response.status}`);
}
const sourceRequests = async () => (await fetch(`http://localhost:${PORTS.sources}/__requetes`)).json();

/** The immediate alert of gina for an advisory, once ARGOS has collected it and written the alert. */
const alertFor = (advisory) => until(`alerte de ${advisory.id}`, async () => (await api('gina', '/api/v1/alertes?canal=DESKTOP&limite=200'))
  .find((alert) => alert.titre.includes(`faille fictive ${advisory.id.slice(-4)}`)));
const alertSummary = (alert) => ({ etat_resume: alert.contenu.etatResumeIa, resume_present: Boolean(alert.contenu.resumeIa) });
const impactStates = async () => (await api('gina', `/api/v1/projects/${PROJECT_ID}/impacts?size=200`)).items
  .map(({ signalExternalId, etat }) => `${signalExternalId}:${etat}`).sort();
const newsSummary = async (number) => {
  const { etat, methode, texte } = await api('carla', `/api/v1/veille-web/actualites/${NEWS(number)}/resume-ia`, { method: 'POST' });
  return { etat, methode, texte_present: Boolean(texte) };
};

// --- Stack --------------------------------------------------------------------------------------------------------

const running = [];
/** Stands for the Ollama that ARGOS calls directly: it must stay silent, or ARGOS fell back on it. */
const directCalls = [];
const directOllama = createServer((req, res) => {
  directCalls.push(`${req.method} ${req.url}`);
  res.writeHead(503).end();
});
let samplers = {};

async function start(options) {
  requireFreeMemory();
  const started = await startProcess(options);
  running.push(started);
  return started;
}

const engine = () => start({
  id: 'argos-moteur', file: resolveExecutable('ollama'), args: ['serve'], port: PORTS.moteur, ready: '/api/version',
  env: {
    OLLAMA_HOST: `127.0.0.1:${PORTS.moteur}`, OLLAMA_NO_CLOUD: '1', OLLAMA_NUM_PARALLEL: '1', OLLAMA_MAX_LOADED_MODELS: '1', OLLAMA_NOPRUNE: '1',
    ...(process.env.OLLAMA_MODELS ? { OLLAMA_MODELS: process.env.OLLAMA_MODELS } : {}),
  },
});

const gateway = () => start({
  id: 'argos-passerelle', file: findJava(), args: [LIMITS.passerelle, '-jar', JAR], port: PORTS.passerelle, ready: '/health/ready', timeoutMs: 400_000,
  env: {
    HEIMDALL_PORT: String(PORTS.passerelle), HEIMDALL_ENGINE_URL: `http://127.0.0.1:${PORTS.moteur}`, HEIMDALL_ENGINE_MODEL: parameters.modele,
    HEIMDALL_CLIENTS_ARGOS_TOKEN: token, HEIMDALL_CLIENTS_ARGOS_OPERATIONS: 'summary',
  },
});

const argos = () => start({
  id: 'argos-serveur', file: findJava(), args: [LIMITS.argos, '-jar', ARGOS_JAR], port: PORTS.argos, ready: '/q/health/ready', timeoutMs: 300_000,
  env: {
    ...ENVIRONNEMENT_SERVEUR, ...identificationBaseE2E(),
    QUARKUS_HTTP_PORT: String(PORTS.argos), QUARKUS_HTTP_HOST: '127.0.0.1',
    ARGOS_DB_URL: `jdbc:postgresql://localhost:${PORTS.base}/argos`, ARGOS_DB_USER: ROLES_BASE_E2E.connexion, ARGOS_DB_OWNER: ROLES_BASE_E2E.proprietaire,
    ARGOS_OIDC_URL: ISSUER, ARGOS_OIDC_ISSUER_PUBLIC: ISSUER, QUARKUS_OIDC_CREDENTIALS_SECRET: TEST_CLIENT.secret,
    ARGOS_ADMIN_EMAIL: 'alice@argos.test', ARGOS_PUBLIC_URL: API, QUARKUS_MAILER_MOCK: 'true',
    ARGOS_IA_ACTIVE: 'true', ARGOS_OLLAMA_URL: `http://127.0.0.1:${PORTS.ollamaDirect}`,
    ARGOS_IA_HEIMDALL_ACTIVE: 'true', ARGOS_IA_HEIMDALL_URL: `http://127.0.0.1:${PORTS.passerelle}`, ARGOS_IA_HEIMDALL_JETON: token,
  },
});

async function stack() {
  requireFreeMemory();
  database(['up', '-d', '--wait', 'postgres']);
  docker(['run', '-d', '--name', KEYCLOAK, '--pull', 'never', '--memory', LIMITS.keycloak, '-p', `127.0.0.1:${PORTS.keycloak}:8080`,
    '-e', `KC_HOSTNAME=http://localhost:${PORTS.keycloak}`,
    '-v', `${REALM_FILE.replaceAll('\\', '/')}:/opt/keycloak/data/import/argos-realm.json:ro`,
    KEYCLOAK_IMAGE, 'start-dev', '--import-realm']);
  await until('Keycloak', async () => (await fetch(`${ISSUER}/.well-known/openid-configuration`)).ok);
  await start({
    id: 'argos-sources', file: process.execPath, args: [join(ARGOS_DIR, 'e2e/support/sources-simulees.mjs')], port: PORTS.sources,
    ready: '/__pret', env: { ARGOS_E2E_PORT_SOURCES: String(PORTS.sources) },
  });
  await new Promise((resolve, reject) => { directOllama.once('error', reject); directOllama.listen(PORTS.ollamaDirect, '127.0.0.1', resolve); });
}

function cleanUp() {
  spawnSync(resolveExecutable('docker'), ['rm', '-f', KEYCLOAK], { encoding: 'utf8' });
  try { database(['down', '--volumes']); } catch (error) { console.error(error.message); }
}

// --- Recipe -------------------------------------------------------------------------------------------------------

async function prepare() {
  await api('alice', '/api/v1/moi');
  await account('marc');
  await account('carla');
  const team = await space('marc', 'Espace recette chaîne');
  await member('marc', team, 'gina', 'CONTRIBUTEUR');
  await api('gina', '/api/v1/preferences/profils', { method: 'PUT', body: { profilsActifs: ['developpeur'] } });
  // The digest asks for advisory summaries only for a user who chose them (ARGOS, IAG-06).
  await api('gina', '/api/v1/preferences/contenu', { method: 'PUT', body: { contenu: 'FAITS_ET_RESUME' } });
  dataset('chaine.sql', { espace: team.id });
  await api('gina', '/api/v1/subscriptions', {
    method: 'POST',
    body: { scope: 'PERSONAL', channel: 'desktop', frequency: 'immediate', mandatory: false,
      filters: ['pkg:maven/org.e2e.chaine/lib', 'pkg:maven/org.e2e.chaine/nouveau'].map((value) => ({ type: 'PACKAGE', value })) },
  });
  const carla = await api('carla', '/api/v1/moi');
  dataset('actualites.sql', { compte: carla.id });
}

/** The three summary tasks of ARGOS, asked through ARGOS with the gateway up. */
async function summariesThroughGateway(gatewayProcess) {
  await publish([ADVISORY_LIB], FORGES);
  const alert = await alertFor(ADVISORY_LIB);
  record('resume_alerte', alertSummary(alert));
  record('resume_actualite', await newsSummary('11'));
  // Reading the digest asks for the missing advisory summaries in the background.
  await until('résumé d\'avis', async () => {
    await api('gina', '/api/v1/me/veille');
    return aiCalls().some((row) => row.tache === 'resume-avis');
  });
  await sleep(BACKGROUND_SUMMARIES_MS);
  const calls = aiCalls();
  record('appels_ia_passerelle_active', calls);
  const outcomes = gatewayProcess.output().split(/\r?\n/).filter((line) => line.includes('summary client='))
    .map((line) => /outcome=(\w+)/.exec(line)?.[1] ?? 'inconnu');
  record('journal_passerelle', { demandes: outcomes.length, issues: Object.fromEntries([...new Set(outcomes)].map((outcome) => [outcome, outcomes.filter((item) => item === outcome).length])) });
  const produced = (task) => calls.some((row) => row.tache === task && row.fournisseur === 'HEIMDALL' && row.issue === 'PRODUIT');
  record('trois_resumes', { verdict: ['resume-alerte', 'resume-actualite', 'resume-avis'].every(produced) ? 'réussi' : 'échoué' });
}

/** T05: the gateway is stopped, ARGOS still collects, and nothing falls back on another engine. */
async function collectWithGatewayStopped(gatewayProcess) {
  await gatewayProcess.stop();
  const before = aiCalls();
  await publish([ADVISORY_LIB, ADVISORY_NEW], FORGES_NEW_COMPONENT);
  const alert = await alertFor(ADVISORY_NEW);
  const result = {
    avis_lu_sur_la_source: (await sourceRequests()).some((item) => item.includes(ADVISORY_NEW.id)),
    impacts: await impactStates(),
    alerte: alertSummary(alert),
    actualite: await newsSummary('12'),
  };
  await api('gina', '/api/v1/me/veille');
  await sleep(BACKGROUND_SUMMARIES_MS);
  const after = aiCalls();
  result.appels_ia_nouveaux = after.map((row) => ({ ...row, nombre: row.nombre - (before.find((item) => item.tache === row.tache
    && item.fournisseur === row.fournisseur && item.issue === row.issue)?.nombre ?? 0) })).filter((row) => row.nombre > 0);
  result.appels_ollama_direct = directCalls.length;
  result.verdict = result.avis_lu_sur_la_source && result.impacts.includes(`${ADVISORY_NEW.id}:OUVERT`) && !result.alerte.resume_present
    && result.appels_ollama_direct === 0 && result.appels_ia_nouveaux.every((row) => row.issue !== 'PRODUIT') ? 'réussi' : 'échoué';
  record('T05_collecte_passerelle_arretee', result);
}

cleanUp();
let step = 'pile';
let failure = null;
try {
  await stack();
  const ollama = await engine();
  const gatewayProcess = await gateway();
  const server = await argos();
  samplers = { argos: startSampler(server.pid) };
  report.versions = {
    heimdall: commit(repoDir), argos: commit(ARGOS_DIR),
    ollama: (await (await fetch(`${ollama.url}/api/version`)).json()).version,
  };
  report.empreintes = { passerelle: fingerprint(JAR), argos: fingerprint(ARGOS_JAR) };
  step = 'préparation';
  await prepare();
  requireFreeMemory();
  step = 'résumés';
  await summariesThroughGateway(gatewayProcess);
  step = 'collecte sans passerelle';
  await collectWithGatewayStopped(gatewayProcess);
  step = 'relevés';
  record('demandes_recues_par_le_moteur', engineRequests(ollama.output()).filter(({ route }) => route === 'chat').length);
  await samplers.argos.ready();
  const { externes } = samplers.argos.latest;
  // Connections that were never read leave the control undetermined.
  if (externes !== null) record('connexions_non_locales_argos', externes);
  report.fuites = leakedSecrets(running.map(({ output }) => output()), { jeton_argos: token });
  record('fuite_du_jeton', report.fuites);
} catch (error) {
  // The report names the step only: an error message may hold a path of the machine.
  failure = error;
  report.erreur = { etape: step };
} finally {
  Object.values(samplers).forEach((sampler) => sampler.stop());
  await Promise.allSettled(running.map((item) => item.stop()));
  directOllama.close();
  cleanUp();
}

report.indetermines = CONTROLS.filter((id) => !(id in report.controles));
const name = join(repoDir, 'docs/benchmarks/m1', 'recette-argos.json');
writeFileSync(name, `${JSON.stringify(report, null, 2)}\n`);
console.log(`Rapport écrit : ${name}`);
if (failure) throw failure;

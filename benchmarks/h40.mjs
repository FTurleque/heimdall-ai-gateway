// Replacement of the token of a trial application while it keeps asking (H-40), on the simulated engine.
//
//   node benchmarks/h40.mjs
//
// Plays the procedure of docs/etude/exploitation.md: add the next token, switch the application, remove the former token.
// The two changes of the gateway go through its file of clients and a restart. The result file holds outcomes, counters
// and durations only. Tokens and texts are fictitious. No real engine is asked: the file says so.
import { mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parameters, repoDir, workDir } from './src/config.mjs';
import { sha256 } from './src/corpus.mjs';
import { GATEWAY_APP_DIR, startGateway, untilReady } from './src/gateway.mjs';
import { outcome } from './src/isolation.mjs';
import { createSimulator } from './src/simulator.mjs';
import { counts } from './src/stats.mjs';
import { writeAtomically } from './src/store.mjs';

const ID = 'h40';
const PORT = 18090;
const FORMER = 'jeton-fictif-h40-ancien';
const NEXT = 'jeton-fictif-h40-suivant';
const NEIGHBOUR = 'jeton-fictif-h40-voisine';
const ENGINE_MS = 20;
const PAUSE_MS = 50;
/** Time the applications keep asking in each steady step of the procedure. */
const STEP_MS = 3000;
/** Requests sent with the former token once it is removed. */
const CONTROLS = 5;
/** Causes of a gateway that is stopped or starting: the application meets the same ones at any restart. */
const UNAVAILABLE = new Set(['ECONNREFUSED', 'ECONNRESET', 'UND_ERR_SOCKET', 'UNAVAILABLE']);
/** File of the clients, read from the start-up folder of the gateway. */
const CLIENTS_FILE = join(workDir, 'cwd', ID, 'clients.properties');
const OUTPUT = join(repoDir, 'docs/benchmarks/h40/remplacement.json');
const URL = `http://127.0.0.1:${PORT}`;

function declare({ token, next }) {
  const lines = [
    `heimdall.clients.essai.token=${token}`, 'heimdall.clients.essai.operations=summary', 'heimdall.clients.essai.hourly-quota=100000',
    `heimdall.clients.voisine.token=${NEIGHBOUR}`, 'heimdall.clients.voisine.operations=summary',
    'heimdall.clients.voisine.hourly-quota=100000',
  ];
  if (next) lines.push(`heimdall.clients.essai.next-token=${next}`);
  mkdirSync(dirname(CLIENTS_FILE), { recursive: true });
  writeFileSync(CLIENTS_FILE, `${lines.join('\n')}\n`);
}

const summary = (token) => outcome(URL, { path: '/v1/summaries', token, body: { text: 'Le dossier contient trois faits.' } });

/** Application that asks without a break, from the first step to the last. Its token is a setting read before each request. */
function application(token) {
  const settings = { token };
  const results = [];
  const stopping = new AbortController();
  const run = async () => {
    while (!stopping.signal.aborted) {
      results.push(await summary(settings.token));
      await sleep(PAUSE_MS);
    }
  };
  const running = run();
  return {
    settings,
    /** Outcomes since the last call. */
    take: () => counts(results.splice(0).map(({ issue }) => issue)),
    stop: async () => { stopping.abort(); await running; },
  };
}

/** Lines of the trial application in the log of one gateway, by rank of its token. */
const ranks = (gateway) => counts([...gateway.output().matchAll(/summary client=essai token=(\w+)/g)].map(([, rank]) => rank));

async function start(engine) {
  const gateway = await startGateway({
    id: ID, port: PORT, engine, model: parameters.modele_simule, env: { QUARKUS_CONFIG_LOCATIONS: 'clients.properties' },
  });
  await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 50 });
  return gateway;
}

async function replacement(simulator, engine) {
  const steps = [];
  let gateway;
  let trial;
  let neighbour;
  const step = async (name, change) => {
    const startedAt = performance.now();
    await change();
    const changeMs = Math.round(performance.now() - startedAt);
    await sleep(STEP_MS);
    steps.push({ nom: name, changement_ms: changeMs, essai: trial.take(), voisine: neighbour.take(), rangs_au_journal: ranks(gateway) });
  };
  const restart = async (clients) => {
    declare(clients);
    await gateway.stop();
    gateway = await start(engine);
  };
  try {
    declare({ token: FORMER });
    gateway = await start(engine);
    trial = application(FORMER);
    neighbour = application(NEIGHBOUR);
    await step('départ', async () => {});
    await step('ajouter', () => restart({ token: FORMER, next: NEXT }));
    await step('basculer', async () => { trial.settings.token = NEXT; });
    await step('retirer', () => restart({ token: NEXT }));
    await Promise.all([trial.stop(), neighbour.stop()]);
    const before = simulator.stats().recus;
    const controls = [];
    for (let i = 0; i < CONTROLS; i += 1) controls.push(await summary(FORMER));
    return { etapes: steps, ancien_jeton: { issues: counts(controls.map(({ issue }) => issue)), inferences: simulator.stats().recus - before } };
  } finally {
    await Promise.all([trial?.stop(), neighbour?.stop()]);
    await gateway?.stop();
  }
}

/** Names of the unmet expectations: a replacement that refused the application is never published as a success. */
function unexpected({ etapes, ancien_jeton: former }) {
  const [initial, added, switched, removed] = etapes;
  const allowed = (issues) => Object.keys(issues).every((issue) => issue === 'OK' || UNAVAILABLE.has(issue));
  const only = (issues) => issues.OK > 0 && Object.keys(issues).length === 1;
  const checks = {
    aucun_refus: etapes.every(({ essai, voisine }) => allowed(essai) && allowed(voisine)),
    servies_a_chaque_etape: etapes.every(({ essai, voisine }) => essai.OK > 0 && voisine.OK > 0),
    sans_coupure_hors_redemarrage: [initial, switched].every(({ essai, voisine }) => only(essai) && only(voisine)),
    rang_avant_bascule: added.rangs_au_journal.current > 0 && !added.rangs_au_journal.next,
    rang_apres_bascule: switched.rangs_au_journal.next > 0,
    rang_apres_retrait: removed.rangs_au_journal.current > 0 && !removed.rangs_au_journal.next,
    ancien_jeton_refuse: former.issues.UNAUTHENTICATED === CONTROLS,
    ancien_jeton_sans_inference: former.inferences === 0,
  };
  return Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);
}

function jarDigest() {
  const jars = readdirSync(GATEWAY_APP_DIR).filter((name) => name.endsWith('.jar'));
  if (jars.length !== 1) throw new Error('Un seul jar attendu : lancer mvn package');
  return sha256(readFileSync(join(GATEWAY_APP_DIR, jars[0])));
}

async function main() {
  const simulator = createSimulator({ delayMs: ENGINE_MS, model: parameters.modele_simule });
  const engine = await simulator.listen();
  try {
    const result = {
      date: new Date().toISOString(), node: process.version, empreinte_jar: jarDigest(), moteur: 'simulé', moteur_ms: ENGINE_MS,
      ...await replacement(simulator, engine),
      moteur_reel: 'indéterminé',
    };
    result.ecarts = unexpected(result);
    mkdirSync(dirname(OUTPUT), { recursive: true });
    writeAtomically(OUTPUT, result);
    console.log(JSON.stringify(result, null, 1));
    if (result.ecarts.length) throw new Error(`Résultats inattendus : ${result.ecarts.join(', ')}`);
  } finally {
    await simulator.close();
  }
}

await main();

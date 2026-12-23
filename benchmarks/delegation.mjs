// Local delegation study (H-19, specification openspec/specs/delegation-evaluation).
//   node benchmarks/delegation.mjs manifeste      freezes missions, thresholds, paths and versions
//   node benchmarks/delegation.mjs mesurer        runs the Claude Code sessions of paths A, B and C (resumable)
//   node benchmarks/delegation.mjs charge-mixte   measures ARGOS summaries through the gateway with and without delegations
//   node benchmarks/delegation.mjs rapport        writes the published results
// Stop: Ctrl+C or create benchmarks/work/ARRET. Raw outputs stay in benchmarks/work/delegation (ignored).
import { randomBytes } from 'node:crypto';
import { appendFileSync, existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { spawnSync } from 'node:child_process';
import { setTimeout as sleep } from 'node:timers/promises';
import { repoDir, workDir } from './src/config.mjs';
import { loadCorpus, sha256 } from './src/corpus.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { argosClient, postSummary, startGateway } from './src/gateway.mjs';
import { personalData } from './src/manifest.mjs';
import { cleanEnvironment, resolveExecutable } from './src/processes.mjs';
import { percentile } from './src/stats.mjs';
import { ADAPTER_VERSION, GENERATION, LIMITS, createAdapter } from './src/delegation/adapter.mjs';
import {
  METRIC, PATHS, SETTINGS, aggregate, checkCampaign, claudeArguments, pathDefinitions, plan, promptFor, readJsonLines,
  readSession, runClaude,
  settingsDigest, stageMission, verdict,
} from './src/delegation/campaign.mjs';
import { buildMissions, missionsDigest } from './src/delegation/missions.mjs';

const OUT = join(repoDir, 'docs', 'benchmarks', 'h19');
const WORK = join(workDir, 'delegation');
const MANIFEST = join(OUT, 'manifeste.json');
const SESSIONS = join(WORK, 'sessions.jsonl');
const CALLS = join(WORK, 'delegations.jsonl');
const MIXED = join(OUT, 'charge-mixte.json');
const PORTS = { moteur: 11520, passerelle: 8095 };
const ADAPTER = join(import.meta.dirname, 'src', 'delegation', 'adapter.mjs');
const STOP = join(workDir, 'ARRET');
// The owner's thresholds, decided on 2026-12-16 (decision D4 of the archived change etude-delegation-locale).
const THRESHOLDS = {
  date: '2026-12-16',
  source: 'openspec/changes/archive/2026-12-17-etude-delegation-locale/design.md',
  reduction_min_pct: 30,
  inventions_critiques_max: 0,
  hausse_echecs_argos_max: 0,
};

const running = [];
const readJson = (file) => JSON.parse(readFileSync(file, 'utf8'));
const version = (command, args) => {
  const result = spawnSync(command, args, { encoding: 'utf8', timeout: 30_000 });
  return /\d+\.[\w.-]+/.exec(`${result.stdout ?? ''}${result.stderr ?? ''}`)?.[0] ?? null;
};

function writePublished(file, value) {
  const text = `${JSON.stringify(value, null, 2)}\n`;
  const leaks = personalData(text);
  if (leaks.length) throw new Error(`${file} contiendrait ${leaks.length} donnée(s) personnelle(s)`);
  mkdirSync(OUT, { recursive: true });
  writeFileSync(file, text);
}

async function delegationEngine() {
  requireFreeMemory();
  const engine = await startEngineProcess({
    id: 'h19-moteur', port: PORTS.moteur,
    variables: { OLLAMA_NOPRUNE: '1', OLLAMA_CONTEXT_LENGTH: String(GENERATION.num_ctx), OLLAMA_KEEP_ALIVE: '30m', ...modelsDirectory() },
  });
  running.push(engine);
  return { ...engine, digest: (await requireModel(engine.url, SETTINGS.modele_local)).digest };
}

async function manifeste() {
  if (existsSync(MANIFEST)) throw new Error('Le manifeste existe déjà : le déplacer pour geler une autre campagne');
  const missions = buildMissions();
  const engine = await delegationEngine();
  const manifest = {
    genere_le: new Date().toISOString(),
    tache: 'H-19', changement: 'openspec/changes/archive/2026-12-17-etude-delegation-locale',
    autorisation: 'Sessions Claude Code headless autorisées par le propriétaire le 2026-12-17 : 3 essais, '
      + 'modèle par défaut du poste, granite4:7b-a1b-h pour le chemin C',
    seuils: THRESHOLDS,
    metrique: METRIC,
    missions: {
      empreinte: missionsDigest(missions),
      liste: missions.map(({ id, faits, fichiers }) => ({
        id, faits: faits.length, fichiers: Object.keys(fichiers).length,
        caracteres: Object.values(fichiers).reduce((sum, text) => sum + text.length, 0),
      })),
    },
    chemins: pathDefinitions(),
    parametres: SETTINGS,
    parametres_empreinte: settingsDigest(),
    adaptateur: { version: ADAPTER_VERSION, empreinte: sha256(readFileSync(ADAPTER, 'utf8')), limites: LIMITS, generation: GENERATION },
    versions: {
      claude_code: version(resolveExecutable('claude'), ['--version']),
      ollama: version(resolveExecutable('ollama'), ['--version']), node: process.versions.node,
    },
    modele_local: { nom: SETTINGS.modele_local, empreinte: engine.digest },
    modele_claude: 'modèle par défaut du poste, relevé session par session',
  };
  writePublished(MANIFEST, manifest);
  console.log(`Manifeste gelé : ${manifest.missions.empreinte.slice(0, 12)}, ${plan(missions).length} sessions prévues`);
}

/** MCP server of path C: the measurement adapter, bound to the directory and the identifier of one session. */
const adapterServer = (engine, cwd, session) => ({
  type: 'stdio', command: process.execPath, args: [ADAPTER],
  env: {
    DELEGATION_ENGINE_URL: engine?.url ?? '', DELEGATION_ENGINE_LOG: engine?.logFile ?? '', DELEGATION_MODEL: SETTINGS.modele_local,
    DELEGATION_ROOT: cwd, DELEGATION_STATS: CALLS, DELEGATION_SESSION: session,
  },
});

/** JSON result of a session; null when it gave none: `readSession` counts it as a failure and the raw output is kept. */
function sessionOutput(stdout) {
  try {
    return JSON.parse(stdout);
  } catch {
    return null;
  }
}

const sessionLine = (row) => `${row.id} : ${row.issue}, ${row.jetons_claude ?? '?'} jetons, `
  + `${row.faits_trouves ?? '?'}/${row.faits_attendus} faits, `
  + `${row.inventions ?? '?'} invention(s), ${Math.round((row.duree_ms ?? 0) / 1000)} s`;

/** Runs one session in a new directory and keeps its raw output, then its row. */
async function runSession(run, mission, { claude, engine }) {
  const cwd = join(WORK, 'sessions', `${run.id}-${Date.now()}`);
  stageMission(cwd, mission);
  const mcpConfig = { mcpServers: { delegation: adapterServer(engine, cwd, run.id) } };
  const startedAt = new Date().toISOString();
  const result = await runClaude({
    claude, args: claudeArguments(run.chemin, { mcpConfig }), cwd, prompt: promptFor(mission, run.chemin),
    timeoutMs: SETTINGS.delai_session_ms,
    env: cleanEnvironment({ MCP_TOOL_TIMEOUT: '900000' }),
  });
  writeFileSync(join(WORK, 'brut', `${run.id}.json`), JSON.stringify({ code: result.code, stdout: result.stdout, stderr: result.stderr }));
  const output = sessionOutput(result.stdout);
  const mainModel = output?.modelUsage ? Object.keys(output.modelUsage)[0] : null;
  const row = { ...run, debut: startedAt, ...readSession(output, mission), modele_principal: mainModel };
  appendFileSync(SESSIONS, `${JSON.stringify(row)}\n`);
  console.log(sessionLine(row));
}

async function mesurer() {
  const manifest = readJson(MANIFEST);
  const missions = buildMissions();
  checkCampaign(manifest, missions);
  if (sha256(readFileSync(ADAPTER, 'utf8')) !== manifest.adaptateur.empreinte) throw new Error(
    'Campagne refusée : adaptateur différent de celui du manifeste',
  );
  // A stop file left by an earlier run would end this one before its first session.
  rmSync(STOP, { force: true });
  mkdirSync(join(WORK, 'brut'), { recursive: true });
  const done = new Set(readJsonLines(SESSIONS).map((row) => row.id));
  const todo = plan(missions).filter((run) => !done.has(run.id));
  console.log(`${done.size} sessions faites, ${todo.length} à faire`);
  if (todo.length === 0) return;
  const engine = todo.some((run) => run.chemin === 'C') ? await delegationEngine() : null;
  if (engine && engine.digest !== manifest.modele_local.empreinte) throw new Error('Modèle local différent de celui du manifeste');
  const claude = resolveExecutable('claude');
  for (const run of todo) {
    if (existsSync(STOP)) { console.log('Arrêt demandé'); break; }
    requireFreeMemory();
    await runSession(run, missions.find(({ id }) => id === run.mission), { claude, engine });
  }
}

// --- Mixed load (DEL-06) --------------------------------------------------------------------------------------------

const MIXED_SETTINGS = { demandes: 20, intervalle_ms: 6000, delai_client_ms: 90_000, prechauffage: 2 };

async function summary(gateway, token, text) {
  const startedAt = performance.now();
  try {
    const response = await postSummary(gateway, { token, body: { text }, timeoutMs: MIXED_SETTINGS.delai_client_ms });
    // Without a JSON body, the status alone names the failure.
    const body = await response.json().catch(() => ({}));
    return { statut: response.status, code: response.ok ? null : body.code ?? null, ms: Math.round(performance.now() - startedAt) };
  } catch (error) {
    return { statut: null, code: error.name === 'TimeoutError' ? 'DELAI_CLIENT' : 'RESEAU', ms: Math.round(performance.now() - startedAt) };
  }
}

async function flow(gateway, token, articles) {
  const pending = [];
  for (let i = 0; i < MIXED_SETTINGS.demandes; i += 1) {
    pending.push(summary(gateway, token, articles[i % articles.length].texte));
    await sleep(MIXED_SETTINGS.intervalle_ms);
  }
  const results = await Promise.all(pending);
  const ok = results.filter((r) => r.statut === 200).map((r) => r.ms);
  const codes = {};
  for (const r of results.filter((item) => item.statut !== 200)) {
    codes[r.code ?? `HTTP_${r.statut}`] = (codes[r.code ?? `HTTP_${r.statut}`] ?? 0) + 1;
  }
  return {
    demandes: results.length, reussies: ok.length, echecs: results.length - ok.length, echecs_par_code: codes,
    p50_ms: percentile(ok, 0.5), p95_ms: percentile(ok, 0.95), max_ms: ok.length ? Math.max(...ok) : null,
  };
}

/** Delegates one mission after the other until the signal; gives the number of successes and the last error. */
async function delegateUntil(signal, { engine, missions, root, callsFile }) {
  let succeeded = 0;
  let lastError = null;
  let count = 0;
  while (!signal.aborted) {
    const mission = missions[count % missions.length];
    const adapter = createAdapter({
      engineUrl: engine.url, engineLog: engine.logFile, model: SETTINGS.modele_local,
      root: join(root, mission.id), statsFile: callsFile, session: `charge-${count}`,
    });
    count += 1;
    try {
      await adapter.delegate({ fichiers: Object.keys(mission.fichiers), consigne: mission.consigne });
      succeeded += 1;
    } catch (error) {
      lastError = error;
      // A failed delegation adds no engine load: the loop sleeps one second so that timers and the summary flow keep running.
      await sleep(1000);
    }
  }
  return { succeeded, lastError };
}

/** The summary flow while delegations keep the same engine busy. */
async function flowWithDelegations(gateway, token, articles, { engine, missions, callsFile }) {
  const root = join(WORK, 'charge');
  for (const mission of missions) stageMission(join(root, mission.id), mission);
  const stop = new AbortController();
  const delegations = delegateUntil(stop.signal, { engine, missions, root, callsFile });
  let mixed;
  let outcome;
  try {
    await sleep(5000);
    mixed = await flow(gateway.url, token, articles);
  } finally {
    stop.abort();
    outcome = await delegations;
  }
  if (outcome.succeeded === 0) {
    throw new Error(
      `Aucune délégation réussie pendant la charge mixte : mesure invalide (${outcome.lastError?.message ?? 'cause inconnue'})`,
    );
  }
  return mixed;
}

async function chargeMixte() {
  const manifest = readJson(MANIFEST);
  const missions = buildMissions();
  checkCampaign(manifest, missions);
  const engine = await delegationEngine();
  const token = `h19-${randomBytes(12).toString('hex')}`;
  requireFreeMemory();
  const gateway = await startGateway({
    id: 'h19-passerelle', port: PORTS.passerelle, engine: engine.url, model: SETTINGS.modele_local, env: argosClient(token),
    jvm: ['-Xmx256m'], ready: '/health/ready', timeoutMs: 400_000,
  });
  running.push(gateway);
  const articles = loadCorpus().articles;
  for (let i = 0; i < MIXED_SETTINGS.prechauffage; i += 1) await summary(gateway.url, token, articles[i].texte);
  const seule = await flow(gateway.url, token, articles);
  console.log(`Résumés seuls : ${seule.reussies}/${seule.demandes}, p95 ${seule.p95_ms} ms`);
  const callsFile = join(WORK, 'charge-delegations.jsonl');
  const mixte = await flowWithDelegations(gateway, token, articles, { engine, missions, callsFile });
  console.log(`Résumés avec délégations : ${mixte.reussies}/${mixte.demandes}, p95 ${mixte.p95_ms} ms`);
  const calls = readJsonLines(callsFile);
  writePublished(MIXED, {
    genere_le: new Date().toISOString(), commande: 'node benchmarks/delegation.mjs charge-mixte', parametres: MIXED_SETTINGS,
    moteur: { modele: SETTINGS.modele_local, empreinte: engine.digest, parallele: 1, contexte: GENERATION.num_ctx },
    sans_delegation: seule, avec_delegation: mixte,
    delegations: {
      nombre: calls.length, en_erreur: calls.filter((c) => c.statut !== 'OK').length,
      duree_ms_mediane: percentile(calls.map((c) => c.duree_ms), 0.5),
    },
    hausse_echecs: mixte.echecs - seule.echecs,
  });
}

// --- Report -------------------------------------------------------------------------------------------------------

const cell = (value) => {
  if (value === null || value === undefined) return 'indéterminé';
  if (typeof value === 'boolean') return value ? 'oui' : 'non';
  return String(value);
};

function rapport() {
  const manifest = readJson(MANIFEST);
  const missions = buildMissions();
  checkCampaign(manifest, missions);
  const rows = readJsonLines(SESSIONS);
  const calls = readJsonLines(CALLS);
  const mixed = existsSync(MIXED) ? readJson(MIXED) : null;
  const byPath = aggregate(rows, missions, calls);
  const result = verdict(byPath, manifest.seuils, mixed);
  const published = rows.map(({
    id, mission, chemin, essai, debut, issue, tours, duree_ms, cout_usd, jetons_claude, modeles, refus_permissions,
    faits_trouves, faits_attendus, inventions, modele_principal,
  }) => ({
    id, mission, chemin, essai, debut, issue, tours, duree_ms, cout_usd, jetons_claude, modeles, refus_permissions,
    faits_trouves, faits_attendus, inventions, modele_principal,
  }));
  writePublished(join(OUT, 'resultats.json'), {
    genere_le: new Date().toISOString(), commande: 'node benchmarks/delegation.mjs rapport', manifeste: 'manifeste.json',
    sessions: published, agregats: byPath, verdict: result,
  });
  const lines = [
    '# Synthèse générée — étude de délégation (H-19)', '',
    `Générée par \`node benchmarks/delegation.mjs rapport\` le ${new Date().toISOString().slice(0, 10)}. `
      + `Mesures brutes : [resultats.json](resultats.json). Ne pas modifier à la main.`,
    '',
    '## Par chemin', '',
    '| Chemin | Jetons Claude (somme des médianes) | Coût USD (somme des médianes) | '
      + 'Inventions détectées (automatique) | Sessions en échec |',
    '| --- | ---: | ---: | ---: | ---: |',
    ...PATHS.map((p) => `| ${p} | ${cell(byPath[p].jetons_claude)} | `
      + `${cell(byPath[p].cout_usd === null ? null : Math.round(byPath[p].cout_usd * 100) / 100)} | `
      + `${cell(byPath[p].inventions)} | ${byPath[p].echecs} |`), '',
    '## Par mission', '',
    '| Mission | Chemin | Réussies | Jetons Claude (médiane) | Durée médiane (s) | Tours (médiane) | '
      + 'Faits (médiane / attendus) | Inventions | Délégations (erreurs) |',
    '| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |',
  ];
  for (const { id } of missions) {
    for (const p of PATHS) {
      const m = byPath[p].missions[id];
      const delegations = p === 'C' ? `${m.delegations} (${m.delegations_en_erreur})` : '—';
      lines.push(
        `| ${id} | ${p} | ${m.reussis}/${m.essais} | ${cell(m.jetons_claude_mediane)} | `
          + `${cell(m.duree_ms_mediane === null ? null : Math.round(m.duree_ms_mediane / 1000))} | `
          + `${cell(m.tours_mediane)} | ${cell(m.faits_mediane)} / ${m.faits_attendus} | ${cell(m.inventions)} | `
          + `${delegations} |`,
      );
    }
  }
  lines.push('', '## Seuils', '', '| Critère | Seuil | Mesure | Conforme |', '| --- | --- | --- | --- |',
    `| Réduction des jetons Claude de C sur le meilleur de A et B | ≥ ${manifest.seuils.reduction_min_pct} % | `
      + `${cell(result.reduction_pct)} % | ${cell(result.reduction_atteinte)} |`,
    `| Inventions critiques du chemin C | ≤ ${manifest.seuils.inventions_critiques_max} | `
      + `${cell(result.inventions_c)} | ${cell(result.inventions_conformes)} |`,
    `| Hausse des échecs de résumé ARGOS | ≤ ${manifest.seuils.hausse_echecs_argos_max} | `
      + `${cell(result.hausse_echecs_argos)} | ${cell(result.argos_conforme)} |`,
    '', `Réduction de B sur A, pour information : ${cell(result.reduction_b_sur_a_pct)} %.`, '',
    `Conclusion selon les seuils : **${result.conclusion}**.`, '');
  writeFileSync(join(OUT, 'synthese.md'), lines.join('\n'));
  console.log(`Conclusion selon les seuils : ${result.conclusion}`);
}

const commands = { manifeste, mesurer, 'charge-mixte': chargeMixte, rapport };
const command = commands[process.argv[2]];
if (!command) {
  console.error(`Commandes : ${Object.keys(commands).join(', ')}`);
  process.exit(2);
}
const stopAll = () => Promise.allSettled(running.map((item) => item.stop()));
process.once('SIGINT', () => { stopAll().then(() => process.exit(130), () => process.exit(130)); });
try {
  await command();
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
} finally {
  await stopAll();
}

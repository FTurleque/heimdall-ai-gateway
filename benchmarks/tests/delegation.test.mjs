import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { PassThrough } from 'node:stream';
import { after, before, test } from 'node:test';
import { workDir } from '../src/config.mjs';
import { countFacts } from '../src/corpus.mjs';
import { chunk, createAdapter, serve } from '../src/delegation/adapter.mjs';
import { aggregate, checkCampaign, claudeArguments, plan, readSession, settingsDigest, verdict } from '../src/delegation/campaign.mjs';
import { buildMissions, inventions, missionsDigest } from '../src/delegation/missions.mjs';

const missions = buildMissions();
const thresholds = { date: '2026-12-16', reduction_min_pct: 30, inventions_critiques_max: 0, hausse_echecs_argos_max: 0 };
const manifest = (extra = {}) => ({ seuils: thresholds, missions: { empreinte: missionsDigest(missions) }, parametres_empreinte: settingsDigest(), ...extra });

let engine;
let engineUrl;
let received = 0;
let dir;
before(async () => {
  engine = createServer((req, res) => {
    received += 1;
    req.resume();
    req.on('end', () => res.end(JSON.stringify({ done_reason: 'stop', message: { content: 'Synthèse simulée.' } })));
  });
  await new Promise((resolve) => { engine.listen(0, '127.0.0.1', resolve); });
  engineUrl = `http://127.0.0.1:${engine.address().port}`;
  mkdirSync(workDir, { recursive: true });
  dir = mkdtempSync(join(workDir, 'test-delegation-'));
  writeFileSync(join(dir, 'build.log'), missions[1].fichiers['build.log']);
  writeFileSync(join(dir, 'cloud-actif.log'), 'OLLAMA_NO_CLOUD:false\n');
  writeFileSync(join(dir, 'cloud-coupe.log'), 'server config env="map[OLLAMA_NO_CLOUD:true]"\n');
});
after(() => { engine.close(); rmSync(dir, { recursive: true, force: true }); });

const adapter = (extra = {}) => createAdapter({ engineUrl, engineLog: join(dir, 'cloud-coupe.log'), model: 'm', root: dir, ...extra });

test('DEL-01-S1 : chaque mission est prévue sur les trois chemins pour chaque essai', () => {
  const runs = plan(missions);
  assert.equal(runs.length, 36);
  for (const { id } of missions) for (const path of ['A', 'B', 'C']) assert.equal(runs.filter((r) => r.mission === id && r.chemin === path).length, 3);
  assert.equal(missionsDigest(buildMissions()), missionsDigest(missions), 'missions reproductibles');
});

test('DEL-01-S2 : mission modifiée, campagne refusée', () => {
  assert.doesNotThrow(() => checkCampaign(manifest(), missions));
  const changed = buildMissions();
  changed[0].consigne += ' ';
  assert.throws(() => checkCampaign(manifest(), changed), /DEL-01/);
});

test('DEL-02-S1 : seuils absents, campagne refusée', () => {
  assert.throws(() => checkCampaign(manifest({ seuils: undefined }), missions), /DEL-02/);
  assert.throws(() => checkCampaign(manifest({ seuils: { ...thresholds, reduction_min_pct: null } }), missions), /DEL-02/);
});

test('DEL-03 : la référence donne tous les faits, sans invention', () => {
  for (const mission of missions) {
    assert.equal(countFacts(mission.faits, mission.reference), mission.faits.length, mission.id);
    assert.deepEqual(inventions(mission, mission.reference), [], mission.id);
  }
});

test('DEL-03-S1 : un fichier ou une classe absents des entrées comptent comme invention', () => {
  const build = missions[1];
  const answer = `${build.reference} WidgetFactoryTest échoue aussi, voir pom-parent.xml.`;
  assert.equal(countFacts(build.faits, answer), build.faits.length);
  assert.deepEqual(inventions(build, answer), ['WidgetFactoryTest', 'pom-parent.xml']);
  assert.deepEqual(inventions(missions[3], 'UserLookup.java lèvera une NullPointerException.'), []);
});

test('DEL-04-S1 : moteur hors boucle locale ou cloud actif, aucune entrée transmise', async () => {
  const before = received;
  await assert.rejects(adapter({ engineUrl: 'http://192.168.1.4:11434' }).delegate({ fichiers: ['build.log'], consigne: 'x' }), /Moteur refusé/);
  await assert.rejects(adapter({ engineLog: join(dir, 'cloud-actif.log') }).delegate({ fichiers: ['build.log'], consigne: 'x' }), /cloud/);
  await assert.rejects(adapter({ engineLog: join(dir, 'absent.log') }).delegate({ fichiers: ['build.log'], consigne: 'x' }), /cloud/);
  assert.equal(received, before);
});

test('adaptateur : chemin hors du répertoire autorisé refusé', async () => {
  const before = received;
  const root = join(dir, 'racine');
  mkdirSync(root);
  // The file exists next to the allowed root: only the directory check can refuse it.
  writeFileSync(join(dir, 'dehors.log'), 'Contenu synthétique hors de la racine.\n');
  await assert.rejects(adapter({ root }).delegate({ fichiers: ['../dehors.log'], consigne: 'x' }), /hors du répertoire/);
  await assert.rejects(adapter().delegate({ fichiers: [join(dir, 'build.log')], consigne: 'x' }), /refusé/);
  assert.equal(received, before);
});

test('adaptateur : un fichier volumineux est lu par morceaux puis réduit', async () => {
  const before = received;
  const pieces = chunk(missions[1].fichiers['build.log'], 36_000).length;
  const text = await adapter().delegate({ fichiers: ['build.log'], consigne: 'Quels tests échouent ?' });
  assert.ok(pieces > 1);
  assert.ok(received - before >= pieces + 1);
  assert.match(text, /Fichiers lus : build\.log/);
});

test('adaptateur : protocole MCP sur stdio', async () => {
  const input = new PassThrough();
  const output = new PassThrough();
  const answers = [];
  output.on('data', (data) => answers.push(...data.toString().split('\n').filter(Boolean).map((line) => JSON.parse(line))));
  const { closed } = serve(adapter({ engineLog: join(dir, 'cloud-actif.log') }), input, output);
  input.write(`${JSON.stringify({ jsonrpc: '2.0', id: 1, method: 'initialize', params: { protocolVersion: '2025-06-18' } })}\n`);
  input.write(`${JSON.stringify({ jsonrpc: '2.0', method: 'notifications/initialized' })}\n`);
  input.write(`${JSON.stringify({ jsonrpc: '2.0', id: 2, method: 'tools/list' })}\n`);
  input.write(`${JSON.stringify({ jsonrpc: '2.0', id: 3, method: 'tools/call', params: { name: 'deleguer', arguments: { fichiers: ['build.log'], consigne: 'x' } } })}\n`);
  input.end();
  await closed;
  await new Promise((resolve) => { setImmediate(resolve); });
  const byId = Object.fromEntries(answers.map((answer) => [answer.id, answer]));
  assert.equal(byId[1].result.protocolVersion, '2025-06-18');
  assert.equal(byId[2].result.tools[0].name, 'deleguer');
  assert.equal(byId[3].result.isError, true);
  assert.equal(answers.length, 3);
});

test('chemins : réglages du poste ignorés, outils de lecture seule', () => {
  for (const path of ['A', 'B', 'C']) {
    const args = claudeArguments(path, { mcpConfig: {} });
    assert.equal(args[args.indexOf('--setting-sources') + 1], '');
    assert.ok(args.includes('--strict-mcp-config'));
    assert.doesNotMatch(args[args.indexOf('--tools') + 1], /Bash|Edit|Write/);
  }
  assert.ok(claudeArguments('B').includes('--agents'));
  assert.ok(claudeArguments('C', { mcpConfig: {} }).includes('--mcp-config'));
});

test('DEL-05-S1 : consommation non restituée, indéterminée et jamais zéro', () => {
  const mission = missions[1];
  const row = readSession({ is_error: false, result: mission.reference, num_turns: 2, duration_ms: 1000, total_cost_usd: 0.1 }, mission);
  assert.equal(row.jetons_claude, null);
  assert.equal(row.faits_trouves, mission.faits.length);
  const counted = readSession({ is_error: false, result: 'x', modelUsage: { m: { inputTokens: 1, outputTokens: 2, cacheCreationInputTokens: 3, cacheReadInputTokens: 4 } } }, mission);
  assert.equal(counted.jetons_claude, 10);
  const rows = ['A', 'B', 'C'].map((chemin) => ({ ...row, id: `x-${chemin}`, mission: mission.id, chemin }));
  const byPath = aggregate(rows, missions);
  assert.equal(byPath.A.jetons_claude, null);
  assert.equal(verdict(byPath, thresholds, null).conclusion, 'indéterminé');
});

test('seuils : réduction, inventions et charge ARGOS décident la conclusion', () => {
  const byPath = (a, b, c, inv = 0) => ({ A: { jetons_claude: a, inventions: 0 }, B: { jetons_claude: b, inventions: 0 }, C: { jetons_claude: c, inventions: inv } });
  assert.equal(verdict(byPath(100, 80, 50), thresholds, { hausse_echecs: 0 }).conclusion, 'poursuite');
  assert.equal(verdict(byPath(100, 80, 60), thresholds, { hausse_echecs: 0 }).conclusion, 'arrêt');
  assert.equal(verdict(byPath(100, 80, 50, 1), thresholds, { hausse_echecs: 0 }).conclusion, 'arrêt');
  assert.equal(verdict(byPath(100, 80, 50), thresholds, { hausse_echecs: 2 }).conclusion, 'arrêt');
  assert.equal(verdict(byPath(100, 80, 50), thresholds, null).conclusion, 'indéterminé');
});

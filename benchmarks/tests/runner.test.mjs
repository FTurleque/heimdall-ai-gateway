import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { after, afterEach, before, beforeEach, test } from 'node:test';
import { assertLoopback, candidates, parameters, WITNESS, workDir } from '../src/config.mjs';
import { loadCorpus } from '../src/corpus.mjs';
import { exportCampaign } from '../src/report.mjs';
import { load, plan, readRaw, runCampaign, send } from '../src/runner.mjs';
import { createSimulator } from '../src/simulator.mjs';

const simulator = createSimulator({ delayMs: 5 });
const witness = candidates.filter((candidate) => candidate.id === WITNESS);
const settings = { ...parameters, series: [1, 2], concurrences: [1, 2], passages: 1, demarrages_froids: 1 };
const corpus = loadCorpus();
let engine;
let dir;
before(async () => { engine = await simulator.listen(); });
after(() => simulator.close());
beforeEach(() => {
  simulator.configure({ mode: 'ok', delayMs: 5 });
  mkdirSync(workDir, { recursive: true });
  dir = mkdtempSync(join(workDir, 'test-'));
});
afterEach(() => rmSync(dir, { recursive: true, force: true }));

const campaign = (extra = {}) => runCampaign({ dir, profil: 'simule', engine, model: 'm', corpus, digests: corpus.empreintes, candidates: witness, settings, ...extra });

test('EVAL-11-S1 : destination distante refusée', async () => {
  for (const url of ['http://192.168.1.4:11434', 'https://api.example.com', 'http://127.0.0.1.example.com', 'http://0.0.0.0:1']) assert.throws(() => assertLoopback(url));
  assert.equal(assertLoopback('http://127.0.0.1:11500'), 'http://127.0.0.1:11500');
  await assert.rejects(campaign({ engine: 'http://10.0.0.1:1' }), /boucle locale/);
});

test('EVAL-01-S1 : corpus modifié après le gel, aucun appel', async () => {
  await campaign({ settings: { ...settings, series: [1], concurrences: [1], demarrages_froids: 0 } });
  simulator.configure({});
  await assert.rejects(campaign({ digests: { ...corpus.empreintes, corpus: 'autre' } }), /corpus/);
  assert.equal(simulator.stats().recus, 0);
});

test('EVAL-07-S1 : reprise sans double compte', async () => {
  let calls = 0;
  const first = await campaign({ shouldStop: () => { calls += 1; return calls > 25; } });
  assert.equal(first.interrompue, true);
  const kept = readdirSync(dir).filter((name) => name.startsWith('simule-'));
  assert.equal(kept.length, 1);
  const initial = readFileSync(join(dir, kept[0]), 'utf8');
  assert.equal((await campaign()).interrompue, false);
  assert.equal(readFileSync(join(dir, kept[0]), 'utf8'), initial);
  const series = readRaw(dir);
  assert.equal(series.length, 5);
  for (const item of series.filter(({ phase }) => phase === 'chaud')) assert.equal(item.lignes.filter((row) => row.phase === 'chaud').length, 12);
  assert.equal((await campaign()).done, 0);
});

test('EVAL-06-S1 : la sentinelle du texte reste hors des sorties', async () => {
  const marked = { ...corpus, articles: corpus.articles.map((article) => ({ ...article, texte: `${article.texte} SENTINELLE-X1` })) };
  await campaign({ corpus: marked });
  exportCampaign(dir, join(dir, 'export'));
  const files = readdirSync(dir, { recursive: true }).map((name) => join(dir, name)).filter((name) => /\.(json|csv|md)$/.test(name));
  assert.ok(files.length > 6);
  for (const file of files) {
    const content = readFileSync(file, 'utf8');
    for (const forbidden of ['SENTINELLE-X1', 'Résumé simulé', corpus.prompt.slice(0, 40), 'Bearer']) assert.equal(content.includes(forbidden), false, file);
  }
});

test('délai dépassé, réponse illisible et panne sont distingués du succès', async () => {
  const context = { engine, model: 'm', prompt: corpus.prompt, tokens: {}, profil: 'simule' };
  simulator.configure({ mode: 'blocage' });
  assert.equal((await send(witness[0], context, engine, corpus.articles[0], 80)).statut, 'DELAI');
  simulator.configure({ mode: 'malforme' });
  assert.equal((await send(witness[0], context, engine, corpus.articles[0])).statut, 'ERREUR');
  simulator.configure({ mode: 'erreur' });
  const row = await send(witness[0], context, engine, corpus.articles[0]);
  assert.deepEqual([row.statut, row.http, row.fournisseur_ms], ['ERREUR', 500, null]);
});

test('la charge respecte la concurrence et répartit chaque demande une fois', async () => {
  let running = 0;
  let peak = 0;
  const requests = Array.from({ length: 36 }, (_, index) => index);
  const { rows } = await load(6, requests, async (item) => {
    running += 1;
    peak = Math.max(peak, running);
    await new Promise((resolve) => { setTimeout(resolve, 2); });
    running -= 1;
    return item;
  });
  assert.equal(peak, 6);
  assert.deepEqual(rows.sort((a, b) => a - b), requests);
});

test("l'ordre des candidats change à chaque série", () => {
  const first = [1, 2, 3].map((serie) => plan(candidates, 'simule').find((unit) => unit.phase === 'chaud' && unit.serie === serie).candidat);
  assert.equal(new Set(first).size, 3);
  assert.equal(plan(candidates, 'simule').length, 4 * 3 * 3 + 4 * 5);
  assert.equal(plan(candidates, 'reel').length, 4 * 3 * 3 + 2 * 3 + 4 * 5);
});

test('un fichier partiel ne compte pas comme une série', () => {
  writeFileSync(join(dir, 'simule-chaud-s1-x-c1.json.partiel'), '{');
  assert.deepEqual(readRaw(dir), []);
});

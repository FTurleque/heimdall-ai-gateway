import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { setTimeout as sleep } from 'node:timers/promises';
import { afterEach, test } from 'node:test';
import { describeStreams, LEFT, NO_FINAL_EVENT, streamedGeneration, unexpectedStreams } from '../src/flux.mjs';
import { createSimulator, SIMULATED_FRAGMENTS, SIMULATED_SUMMARY } from '../src/simulator.mjs';

const closers = [];
afterEach(async () => { for (const close of closers.splice(0)) await close(); });

async function listen(handler) {
  const server = createServer(handler);
  closers.push(() => { server.closeAllConnections(); server.close(); });
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  return `http://127.0.0.1:${server.address().port}`;
}

async function simulator(options) {
  const engine = createSimulator({ delayMs: 1, ...options });
  closers.push(() => engine.close());
  return { engine, url: await engine.listen() };
}

const chat = (url, body) => fetch(`${url}/api/chat`, { method: 'POST', body: JSON.stringify({ model: 'm', messages: [{ role: 'user', content: 'a' }], ...body }) });
const linesOf = async (response) => (await response.text()).trim().split('\n').map((line) => JSON.parse(line));

test('le simulateur rend une réponse en flux ligne à ligne, terminée par le motif d’arrêt', async () => {
  const { engine, url } = await simulator();
  engine.configure({ fragmentMs: 1 });
  const lines = await linesOf(await chat(url, { stream: true }));
  assert.equal(lines.length, SIMULATED_FRAGMENTS.length + 1);
  assert.equal(lines.slice(0, -1).map(({ message }) => message.content).join(''), SIMULATED_SUMMARY);
  assert.ok(lines.slice(0, -1).every(({ done }) => done === false));
  assert.deepEqual([lines.at(-1).done, lines.at(-1).done_reason, lines.at(-1).message.content], [true, 'stop', '']);
  assert.equal(engine.stats().empreintes[0].flux, true);
  engine.configure({ fragmentMs: 1, arret: 'length' });
  assert.equal((await linesOf(await chat(url, { stream: true }))).at(-1).done_reason, 'length');
  const whole = await (await chat(url, { stream: false })).json();
  assert.deepEqual([whole.message.content, whole.done], [SIMULATED_SUMMARY, true]);
});

test('le simulateur coupe un flux après le nombre de fragments demandé', async () => {
  const { engine, url } = await simulator();
  engine.configure({ fragmentMs: 1, coupe_apres: 2 });
  const response = await chat(url, { stream: true });
  let received = '';
  await assert.rejects(async () => { for await (const chunk of response.body) received += Buffer.from(chunk).toString('utf8'); });
  assert.equal(received.trim().split('\n').length, 2);
});

const MARKER = 'BALISE-SYNTHETIQUE';
const event = (name, data) => `event: ${name}\ndata: ${JSON.stringify(data)}\n\n`;
const head = { 'content-type': 'text/event-stream' };

/** Gateway whose answer the token chooses. */
const gateway = () => listen(async (request, response) => {
  const kind = request.headers.authorization.slice('Bearer '.length);
  assert.equal(request.url, '/v1/generations');
  assert.equal(request.headers.accept, 'text/event-stream');
  if (kind === 'refus') {
    response.writeHead(400, { 'content-type': 'application/json' });
    return response.end(JSON.stringify({ requestId: 'x', code: 'INVALID_INPUT' }));
  }
  response.writeHead(200, head);
  // Written apart, and cut inside a character: an event may come in several pieces.
  const first = Buffer.from(event('fragment', { text: `Sortie ${MARKER} é` }));
  response.write(first.subarray(0, first.length - 5));
  await sleep(5);
  response.write(first.subarray(first.length - 5));
  response.write(event('fragment', { text: '😀 fin' }));
  if (kind === 'lent') await sleep(2_000);
  if (kind === 'erreur') response.write(event('error', { requestId: 'x', code: 'TIMEOUT' }));
  if (kind === 'ok') response.write(event('done', { requestId: 'x' }));
  return response.end();
});

test('un flux ne garde que son issue, ses durées et ses compteurs', async () => {
  const url = await gateway();
  const ok = await streamedGeneration(url, { token: 'ok', body: {} });
  const { ms, ouverture_ms: opened, premier_fragment_ms: first, dernier_fragment_ms: last, evenement_final_ms: final, ...kept } = ok;
  assert.deepEqual(kept, { issue: 'OK', statut: 200, flux: true, fragments: 2, points_de_code: 32 });
  const passages = [opened, first, last, final, ms];
  assert.ok(opened > 0 && passages.every((value, index) => index === 0 || value >= passages[index - 1]), passages.join(' '));
  const failed = await streamedGeneration(url, { token: 'erreur', body: {} });
  assert.deepEqual([failed.issue, failed.flux, failed.fragments], ['TIMEOUT', true, 2]);
  assert.ok(failed.evenement_final_ms >= failed.dernier_fragment_ms);
  const cut = await streamedGeneration(url, { token: 'coupe', body: {} });
  assert.deepEqual([cut.issue, cut.flux, cut.fragments, cut.evenement_final_ms], [NO_FINAL_EVENT, true, 2, null]);
  const refused = await streamedGeneration(url, { token: 'refus', body: {} });
  assert.deepEqual({ ...refused, ms: 0, ouverture_ms: 0 }, {
    issue: 'INVALID_INPUT', statut: 400, flux: false, ms: 0, ouverture_ms: 0, premier_fragment_ms: null, dernier_fragment_ms: null,
    evenement_final_ms: null, fragments: 0, points_de_code: 0,
  });
  assert.ok(!JSON.stringify([ok, failed, cut, refused]).includes(MARKER));
});

test('un client qui part après un fragment le dit, et une demande sans réponse garde le nom de sa panne', async () => {
  const url = await gateway();
  const left = await streamedGeneration(url, { token: 'lent', body: {}, leaveAfter: 1 });
  assert.deepEqual([left.issue, left.fragments, left.flux], [LEFT, 1, true]);
  assert.ok(left.ms < 1_500, `départ après ${left.ms} ms`);
  const silent = await listen(() => {});
  const lost = await streamedGeneration(silent, { token: 'x', body: {}, timeoutMs: 20 });
  assert.deepEqual([lost.issue, lost.statut, lost.flux], ['TimeoutError', null, false]);
});

const stream = (extra = {}) => ({
  issue: 'OK', statut: 200, flux: true, ms: 100, ouverture_ms: 5, premier_fragment_ms: 20, dernier_fragment_ms: 90, evenement_final_ms: 97,
  fragments: 8, points_de_code: 50, ...extra,
});
const all = (value) => ({ p50: value, p95: value, max: value });

test('une série de flux décrit ses issues et ne compte les durées que des succès', () => {
  const failed = stream({ issue: 'TIMEOUT', ms: 30_000, premier_fragment_ms: 900, fragments: 3 });
  const refused = stream({ issue: 'BUSY', statut: 429, flux: false, premier_fragment_ms: null, fragments: 0, points_de_code: 0 });
  assert.deepEqual(describeStreams([stream(), stream({ ms: 200, premier_fragment_ms: 40 }), failed, refused]), {
    demandes: 4, issues: { OK: 2, TIMEOUT: 1, BUSY: 1 }, flux_ouverts: 3, ms: { p50: 100, p95: 200, max: 200 },
    premier_fragment_ms: { p50: 20, p95: 40, max: 40 },
    etapes_ms: {
      ouverture: all(5), premier_fragment: { p50: 15, p95: 35, max: 35 }, fragments: { p50: 50, p95: 70, max: 70 }, evenement_final: all(7),
      fermeture: { p50: 3, p95: 103, max: 103 },
    },
    fragments: all(8), points_de_code: all(50),
  });
  assert.deepEqual(describeStreams([refused]).premier_fragment_ms, all(null));
  // An answer that skipped a step has no duration for it.
  const { fragments, fermeture } = describeStreams([stream({ premier_fragment_ms: null, dernier_fragment_ms: null })]).etapes_ms;
  assert.deepEqual([fragments, fermeture], [all(null), all(3)]);
});

const series = (results) => describeStreams(results);
const campaign = () => ({
  series: {
    seul: { mesure: series([stream(), stream()]), recu: [{ flux: true, instructions: 1, schema: false }, { flux: true, instructions: 1, schema: false }] },
  },
  melangee: { flux: series([stream()]), moteur_en_cours_max: 1 },
  refus: { schema: { attendu: 'INVALID_INPUT', issue: 'INVALID_INPUT', flux: false, inferences: 0 } },
  pannes: { coupee: { attendu: 'BAD_RESPONSE', mesure: series([stream({ issue: 'BAD_RESPONSE' })]), inferences: 1 } },
  depart: { issue: LEFT, suivante: { issue: 'OK', attente_ms: 3 }, attente_max_ms: 1_000 },
});

test('une campagne conforme ne signale aucun écart', () => {
  assert.deepEqual(unexpectedStreams(campaign()), []);
});

test('une campagne signale chaque attente manquée par son nom', () => {
  const result = campaign();
  result.series.seul.recu[1].flux = false;
  result.melangee.moteur_en_cours_max = 2;
  result.refus.schema.flux = true;
  result.pannes.coupee.mesure = series([stream({ issue: 'BAD_RESPONSE', flux: false })]);
  result.depart.suivante.attente_ms = 4_000;
  assert.deepEqual(unexpectedStreams(result),
    ['seul_en_flux', 'melangee_une_demande_a_la_fois', 'refus_schema', 'panne_coupee', 'depart_place_rendue']);
  const silent = campaign();
  silent.series.seul.mesure = series([stream(), stream({ issue: NO_FINAL_EVENT })]);
  silent.melangee.flux = series([stream({ issue: 'BUSY', flux: false })]);
  silent.depart.suivante.attente_ms = null;
  assert.deepEqual(unexpectedStreams(silent), ['seul_servie', 'melangee_servie', 'depart_place_rendue']);
});

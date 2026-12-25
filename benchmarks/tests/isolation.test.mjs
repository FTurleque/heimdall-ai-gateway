import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { afterEach, test } from 'node:test';
import { setTimeout as sleep } from 'node:timers/promises';
import { describe, occasional, outcome, saturate, summariesBefore, unexpected } from '../src/isolation.mjs';

const servers = [];
afterEach(() => { for (const server of servers.splice(0)) { server.closeAllConnections(); server.close(); } });
async function listen(handler) {
  const server = createServer(handler);
  servers.push(server);
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  return `http://127.0.0.1:${server.address().port}`;
}

const chat = { chemin: '/api/chat' };
const embed = { chemin: '/api/embed' };
const ok = (extra = {}) => ({ issue: 'OK', statut: 200, ms: 10, attente_ms: 4, ...extra });
const refused = (issue) => ({ issue, statut: 429, ms: 1, attente_ms: null });

test('une issue ne garde que le code, le statut et les durées', async () => {
  const url = await listen((request, response) => {
    const accepted = request.headers.authorization === 'Bearer admis';
    response.writeHead(accepted ? 200 : 429, accepted ? { 'server-timing': 'queue;dur=12.6, engine;dur=3' } : {});
    response.end(JSON.stringify(accepted ? { summary: 'texte synthétique' } : { requestId: 'x', code: 'BUSY' }));
  });
  const accepted = await outcome(url, { path: '/v1/summaries', token: 'admis', body: {} });
  assert.deepEqual({ ...accepted, ms: 0 }, { issue: 'OK', statut: 200, ms: 0, attente_ms: 13 });
  const busy = await outcome(url, { path: '/v1/summaries', token: 'autre', body: {} });
  assert.deepEqual({ ...busy, ms: 0 }, { issue: 'BUSY', statut: 429, ms: 0, attente_ms: null });
});

test('une demande sans réponse garde le nom de sa panne', async () => {
  const url = await listen(() => {});
  assert.equal((await outcome(url, { path: '/', token: 'x', body: {}, timeoutMs: 20 })).issue, 'TimeoutError');
});

test('la charge garde le nombre demandé de demandes en vol, puis s’arrête', async () => {
  let inFlight = 0;
  let most = 0;
  const load = saturate(async () => {
    inFlight += 1;
    most = Math.max(most, inFlight);
    await sleep(2);
    inFlight -= 1;
    return most % 2 ? ok() : refused('BUSY');
  }, { parallel: 3, pauseMs: 1 });
  await sleep(30);
  const results = await load.stop();
  assert.equal(most, 3);
  assert.equal(inFlight, 0);
  const { length } = results;
  await sleep(10);
  assert.equal(results.length, length);
});

test('les résumés passés avant un lot se comptent depuis son envoi', () => {
  assert.equal(summariesBefore([chat, chat, embed], 0), 2);
  assert.equal(summariesBefore([chat, chat, embed, chat], 2), 0);
  assert.equal(summariesBefore([embed, chat], 1), null);
});

test('le client occasionnel note les résumés passés avant chacune de ses demandes', async () => {
  const log = [];
  const answers = [ok(), refused('BUSY')];
  const results = await occasional(async () => { log.push(chat, embed); return answers.shift(); }, { count: 2, pauseMs: 0, received: () => log });
  assert.deepEqual(results.map(({ resumes_avant: before }) => before), [1, null]);
});

test('une série décrit ses issues et compte les attentes absentes', () => {
  assert.deepEqual(describe([ok(), ok({ ms: 20, attente_ms: null }), refused('BUSY')]), {
    demandes: 3, issues: { OK: 2, BUSY: 1 }, ms: { p50: 10, p95: 20, max: 20 }, attente_ms: { p50: 4, p95: 4, max: 4 }, attentes_absentes: 1,
  });
  assert.deepEqual(describe([refused('BUSY')]).ms, { p50: null, p95: null, max: null });
});

const conforming = () => ({
  seule: { demandes: 2, issues: { OK: 2 } },
  melangee: {
    occasionnelle: { demandes: 2, issues: { OK: 2 }, resumes_avant: [0, 1] },
    saturante: { demandes: 9, issues: { OK: 5, BUSY: 4 } },
    moteur_en_cours_max: 1,
  },
  quota: { saturante: { demandes: 5, issues: { OK: 3, QUOTA_EXHAUSTED: 2 } }, resumes_recus: 3, occasionnelle: { demandes: 1, issues: { OK: 1 } } },
});

test('une mesure conforme n’a aucun écart', () => {
  assert.deepEqual(unexpected(conforming(), { admitted: 3 }), []);
});

test('chaque attente non tenue est nommée', () => {
  const cases = {
    occasionnelle_seule: (result) => { result.seule.issues = { OK: 1, BUSY: 1 }; },
    occasionnelle_servie: (result) => { result.melangee.occasionnelle.issues = { OK: 1, BUSY: 1 }; },
    tour_suivant: (result) => { result.melangee.occasionnelle.resumes_avant = [0, 2]; },
    saturante_servie: (result) => { result.melangee.saturante.issues = { BUSY: 9 }; },
    saturante_refusee: (result) => { result.melangee.saturante.issues = { OK: 9 }; },
    saturante_sans_autre_issue: (result) => { result.melangee.saturante.issues.TIMEOUT = 1; },
    moteur_une_demande_a_la_fois: (result) => { result.melangee.moteur_en_cours_max = 2; },
    quota_sans_inference: (result) => { result.quota.resumes_recus = 4; },
    quota_occasionnelle_servie: (result) => { result.quota.occasionnelle.issues = { QUOTA_EXHAUSTED: 1 }; },
  };
  for (const [name, alter] of Object.entries(cases)) {
    const result = conforming();
    alter(result);
    assert.deepEqual(unexpected(result, { admitted: 3 }), [name]);
  }
  const missing = conforming();
  missing.melangee.occasionnelle.resumes_avant = [0, null];
  assert.deepEqual(unexpected(missing, { admitted: 3 }), ['tour_suivant']);
  assert.deepEqual(unexpected(conforming(), { admitted: 4 }), ['quota_admises', 'quota_refusees', 'quota_sans_inference']);
});

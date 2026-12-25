import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { after, afterEach, before, test } from 'node:test';
import { describeGenerations, generation, unexpectedGenerations } from '../src/generation.mjs';
import { createSimulator, instanceOf, SIMULATED_SUMMARY } from '../src/simulator.mjs';

const servers = [];
afterEach(() => { for (const server of servers.splice(0)) { server.closeAllConnections(); server.close(); } });
async function listen(handler) {
  const server = createServer(handler);
  servers.push(server);
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  return `http://127.0.0.1:${server.address().port}`;
}

const MARKER = 'BALISE-SYNTHETIQUE';
const answers = {
  texte: [200, { requestId: 'x', text: `Sortie ${MARKER} é😀` }],
  objet: [200, { requestId: 'x', output: { resume: MARKER } }],
  vide: [200, { requestId: 'x' }],
  refus: [403, { requestId: 'x', code: 'FORBIDDEN' }],
};

test('une issue ne garde que le code, le statut, les durées et la nature de la sortie', async () => {
  const seen = [];
  const url = await listen((request, response) => {
    seen.push(request.url);
    const [status, body] = answers[request.headers.authorization.slice('Bearer '.length)];
    response.writeHead(status, status === 200 ? { 'server-timing': 'queue;dur=12.6, engine;dur=340.2' } : {});
    response.end(JSON.stringify(body));
  });
  const text = await generation(url, { token: 'texte', body: {} });
  assert.deepEqual({ ...text, ms: 0 }, { issue: 'OK', statut: 200, ms: 0, attente_ms: 13, moteur_ms: 340.2, sortie: 'texte', points_de_code: 28 });
  const object = await generation(url, { token: 'objet', body: {} });
  assert.deepEqual([object.sortie, object.points_de_code], ['objet', null]);
  assert.equal((await generation(url, { token: 'vide', body: {} })).sortie, 'absente');
  const refused = await generation(url, { token: 'refus', body: {} });
  assert.deepEqual({ ...refused, ms: 0 }, { issue: 'FORBIDDEN', statut: 403, ms: 0, attente_ms: null, moteur_ms: null, sortie: null, points_de_code: null });
  assert.deepEqual([...new Set(seen)], ['/v1/generations']);
  assert.ok(!JSON.stringify([text, object, refused]).includes(MARKER));
});

test('une demande sans réponse garde le nom de sa panne', async () => {
  const url = await listen(() => {});
  const lost = await generation(url, { token: 'x', body: {}, timeoutMs: 20 });
  assert.deepEqual([lost.issue, lost.statut, lost.sortie], ['TimeoutError', null, null]);
});

const ok = (extra = {}) => ({ issue: 'OK', statut: 200, ms: 10, attente_ms: 4, moteur_ms: 6, sortie: 'texte', points_de_code: 50, ...extra });
const refused = (issue) => ({ issue, statut: 502, ms: 1, attente_ms: null, moteur_ms: null, sortie: null, points_de_code: null });

test('une série décrit ses issues et ne compte les durées que des succès', () => {
  assert.deepEqual(describeGenerations([ok(), ok({ ms: 20, moteur_ms: null, sortie: 'objet', points_de_code: null }), refused('BAD_RESPONSE')]), {
    demandes: 3, issues: { OK: 2, BAD_RESPONSE: 1 }, sorties: { texte: 1, objet: 1 }, ms: { p50: 10, p95: 20, max: 20 },
    moteur_ms: { p50: 6, p95: 6, max: 6 }, attente_ms: { p50: 4, p95: 4, max: 4 }, points_de_code: { p50: 50, p95: 50, max: 50 },
  });
  const none = describeGenerations([refused('UNAVAILABLE')]);
  assert.deepEqual([none.ms, none.sorties, none.points_de_code], [{ p50: null, p95: null, max: null }, {}, { p50: null, p95: null, max: null }]);
});

const call = (extra = {}) => ({ modele: 'm-a', sortie_max: 300, instructions: 1, flux: false, schema: false, ...extra });
const conforming = () => ({
  series: {
    texte: { attendu: { modele: 'm-a', sortie_max: 300, sortie: 'texte' }, mesure: describeGenerations([ok(), ok()]), recu: [call(), call()] },
    objet: {
      attendu: { modele: 'm-b', sortie_max: 128, sortie: 'objet' }, mesure: describeGenerations([ok({ sortie: 'objet' })]),
      recu: [call({ modele: 'm-b', sortie_max: 128, schema: true })],
    },
  },
  refus: { usage_non_declare: { attendu: 'FORBIDDEN', issue: 'FORBIDDEN', inferences: 0 } },
  pannes: { sortie_coupee: { attendu: 'BAD_RESPONSE', mesure: describeGenerations([refused('BAD_RESPONSE')]), inferences: 1 } },
});

test('une campagne conforme n’a aucun écart', () => {
  assert.deepEqual(unexpectedGenerations(conforming()), []);
});

test('chaque attente non tenue est nommée', () => {
  const cases = {
    texte_servie: (result) => { result.series.texte.mesure = describeGenerations([ok(), refused('BUSY')]); },
    objet_servie: (result) => { result.series.objet.mesure = describeGenerations([ok()]); },
    refus_usage_non_declare: (result) => { result.refus.usage_non_declare.issue = 'OK'; },
    panne_sortie_coupee: (result) => { result.pannes.sortie_coupee.mesure = describeGenerations([ok()]); },
  };
  for (const [name, alter] of Object.entries(cases)) {
    const result = conforming();
    alter(result);
    assert.ok(unexpectedGenerations(result).includes(name), name);
  }
  const routes = {
    modele: { modele: 'm-b' }, sortie_max: { sortie_max: 400 }, instructions: { instructions: 2 }, flux: { flux: true }, schema: { schema: true },
  };
  for (const [name, change] of Object.entries(routes)) {
    const result = conforming();
    result.series.texte.recu[1] = call(change);
    assert.deepEqual(unexpectedGenerations(result), ['texte_route'], name);
  }
  const missing = conforming();
  missing.series.texte.recu.pop();
  assert.deepEqual(unexpectedGenerations(missing), ['texte_route']);
  const inferred = conforming();
  inferred.refus.usage_non_declare.inferences = 1;
  assert.deepEqual(unexpectedGenerations(inferred), ['refus_usage_non_declare']);
  const repeated = conforming();
  repeated.pannes.sortie_coupee.inferences = 2;
  assert.deepEqual(unexpectedGenerations(repeated), ['panne_sortie_coupee']);
});

const SCHEMA = {
  type: 'object', required: ['projets', 'dateEffet'],
  properties: { projets: { type: 'array', items: { type: 'integer' } }, dateEffet: { type: 'string', format: 'date' }, note: { type: 'string' }, sur: { type: 'boolean' }, poids: { type: 'number' } },
};

test('un schéma donne la plus petite valeur qui le suit', () => {
  assert.deepEqual(instanceOf(SCHEMA), { projets: [1], dateEffet: '2026-01-01', note: 'texte simulé', sur: true, poids: 1 });
  assert.deepEqual(instanceOf({ type: 'array' }), []);
  assert.deepEqual(instanceOf({ type: 'object' }), {});
});

const simulator = createSimulator({ delayMs: 1 });
let engine;
before(async () => { engine = await simulator.listen(); });
after(() => simulator.close());

const chat = async (body) => (await fetch(`${engine}/api/chat`, { method: 'POST', body: JSON.stringify(body) })).json();

test('le moteur simulé rend un objet conforme à un schéma, un texte sinon, et compte les instructions', async () => {
  simulator.configure({});
  const messages = [{ role: 'system', content: MARKER }, { role: 'user', content: 'a' }];
  const structured = await chat({ model: 'm', stream: false, messages, format: SCHEMA });
  assert.deepEqual(JSON.parse(structured.message.content), instanceOf(SCHEMA));
  assert.equal((await chat({ model: 'm', messages: [messages[1]] })).message.content, SIMULATED_SUMMARY);
  const [first, second] = simulator.stats().empreintes;
  assert.deepEqual([first.instructions, first.schema, second.instructions, second.schema], [1, true, 0, false]);
  assert.ok(!JSON.stringify(simulator.stats()).includes(MARKER));
});

test('le moteur simulé coupe une sortie à la demande', async () => {
  simulator.configure({ arret: 'length' });
  assert.equal((await chat({ model: 'm', messages: [] })).done_reason, 'length');
  simulator.configure({ arret: 'stop' });
  assert.equal((await chat({ model: 'm', messages: [] })).done_reason, 'stop');
});

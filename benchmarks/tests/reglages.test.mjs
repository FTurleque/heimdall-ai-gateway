import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { afterEach, beforeEach, test } from 'node:test';
import { CAUSES, COMMON_BOUNDS } from '../src/bornes.mjs';
import { formsOf, seriesOfSettings, withGateways } from '../src/reglages.mjs';

const BOUNDS = { echeance_ms: 90_000, longueur: 8_000 };
const SETTINGS = { communes: undefined, reglees: BOUNDS };
const corpus = { demandes: ['R01', 'R02', 'R03'].map((id) => ({ id, ampleur: 'courte', texte: `Texte ${id}` })) };
const references = Object.fromEntries(corpus.demandes.map(({ id }) => [id, { arret: 'stop', points_de_code: 5_000 }]));

/** Everything the fake entry points see, in order: start, readiness, requests, stop. */
let events;
let servers;
beforeEach(() => { events = []; servers = []; });
afterEach(() => Promise.all(servers.map((server) => new Promise((resolve) => { server.close(resolve); }))));

/** A gateway that serves an output of 5,000 code points under the bounds of the trial, and refuses it under the common ones. */
async function start(name, bounds) {
  events.push(`départ ${name}`);
  const server = createServer((request, response) => {
    events.push(`${name}${request.url}`);
    response.writeHead(200, { connection: 'close' }).end(bounds === undefined ? 'BAD_RESPONSE' : 'OK');
  });
  servers.push(server);
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  return { name, url: `http://127.0.0.1:${server.address().port}`, stop: async () => { events.push(`arrêt ${name}`); } };
}

const ask = async (url, { id, streamed }) => {
  const issue = await (await fetch(`${url}/${id}/${streamed ? 'flux' : 'entiere'}`)).text();
  return { forme: streamed ? 'flux' : 'entiere', issue, ms: 1, points_de_code: issue === 'OK' ? 5_000 : null };
};
const ready = async ({ name }) => { events.push(`prête ${name}`); };

test('les deux réglages alternent sur chaque demande, et l’ordre s’inverse d’une forme à l’autre', async () => {
  await seriesOfSettings({ settings: SETTINGS, corpus, references, start, ready, ask });
  assert.deepEqual(events, [
    'départ communes', 'départ reglees', 'prête communes', 'prête reglees',
    'communes/R01/entiere', 'reglees/R01/entiere', 'reglees/R02/entiere', 'communes/R02/entiere', 'communes/R03/entiere', 'reglees/R03/entiere',
    'reglees/R01/flux', 'communes/R01/flux', 'communes/R02/flux', 'reglees/R02/flux', 'reglees/R03/flux', 'communes/R03/flux',
    'arrêt communes', 'arrêt reglees',
  ]);
});

test('chaque réglage publie ses bornes, ses décomptes, le rang et la cause de chaque demande, sans son texte', async () => {
  const series = await seriesOfSettings({ settings: SETTINGS, corpus, references, start, ask });
  assert.deepEqual(Object.keys(series), ['communes', 'reglees']);
  assert.deepEqual([series.communes.bornes, series.reglees.bornes], [COMMON_BOUNDS, BOUNDS]);
  assert.deepEqual([series.communes.issues, series.communes.causes], [{ BAD_RESPONSE: 6 }, { [CAUSES.LENGTH]: 6 }]);
  assert.deepEqual([series.reglees.issues, series.reglees.causes], [{ OK: 6 }, {}]);
  assert.deepEqual(series.reglees.detail.map(({ rang }) => rang), [2, 3, 6, 7, 10, 11]);
  assert.deepEqual(series.communes.detail[0], { rang: 1, demande: 'R01', ampleur: 'courte', forme: 'entiere', issue: 'BAD_RESPONSE', ms: 1, points_de_code: null, cause: CAUSES.LENGTH });
  assert.equal(JSON.stringify(series).includes('Texte'), false);
});

test('le réglage qui passe en premier change avec la demande, et avec la forme d’une même demande', () => {
  const turns = formsOf(corpus).map(({ id, streamed, tour }) => [id, streamed, tour % 2]);
  assert.deepEqual(turns, [['R01', false, 0], ['R02', false, 1], ['R03', false, 0], ['R01', true, 1], ['R02', true, 0], ['R03', true, 1]]);
  assert.deepEqual(formsOf({ demandes: [] }), []);
});

test('chaque passerelle démarrée est arrêtée, après une demande en erreur comme après un démarrage manqué', async () => {
  await assert.rejects(seriesOfSettings({ settings: SETTINGS, corpus, references, start, ask: async () => { throw new Error('coupure'); } }), /coupure/);
  assert.deepEqual(events.slice(-2), ['arrêt communes', 'arrêt reglees']);
  events = [];
  const failing = (name, bounds) => (bounds ? Promise.reject(new Error('port occupé')) : start(name, bounds));
  await assert.rejects(withGateways(SETTINGS, failing, async () => events.push('action')), /port occupé/);
  assert.deepEqual(events, ['départ communes', 'arrêt communes']);
});

import assert from 'node:assert/strict';
import { test } from 'node:test';
import { LEFT } from '../src/flux.mjs';
import {
  differences, loadGaps, loggedMeasures, publishedCounts, publishedLoads, receivedCounts, receivedLoads, unexpectedMeasures,
} from '../src/mesures.mjs';

const reading = {
  since: '2027-01-04T08:00:00Z',
  requests: [
    { client: 'argos', operation: 'summary', outcome: 'OK', count: 2 },
    { client: 'jarvis', operation: 'generation', outcome: 'CANCELLED', count: 1 },
  ],
  admitted: [{ client: 'argos', operation: 'summary', count: 2, queuedMs: 40, engineMs: 401 }],
};

const requests = [
  { client: 'argos', operation: 'summary', issue: 'OK', attente_ms: 0.4, moteur_ms: 200.4 },
  { client: 'argos', operation: 'summary', issue: 'OK', attente_ms: 39.6, moteur_ms: 200.2 },
  { client: 'jarvis', operation: 'generation', issue: LEFT },
];

test('les issues reçues portent les noms que la passerelle publie', () => {
  assert.deepEqual(receivedCounts(requests), { 'argos summary OK': 2, 'jarvis generation CANCELLED': 1 });
  assert.deepEqual(differences(receivedCounts(requests), publishedCounts(reading)), []);
});

test('une demande absente ou en trop se voit des deux côtés', () => {
  assert.deepEqual(differences({ a: 1, b: 2 }, { b: 3, c: 1 }), [
    { cle: 'a', attendu: 1, publie: 0 }, { cle: 'b', attendu: 2, publie: 3 }, { cle: 'c', attendu: 0, publie: 1 },
  ]);
});

test('le journal donne les issues et les durées, ligne par ligne', () => {
  const output = [
    '2026-12-25 10:00:00,000 INFO  [io.h.Resource] (vert.x) summary client=argos token=current profile=base outcome=OK queued_ms=12 engine_ms=200 total_ms=213',
    '2026-12-25 10:00:01,000 INFO  [io.h.Resource] (vert.x) summary client=unknown outcome=UNAUTHENTICATED',
    '2026-12-25 10:00:02,000 INFO  [io.h.Keeper] (keeper) modèle chargé',
    '2026-12-25 10:00:03,000 INFO  [io.h.Resource] (vert.x) summary client=argos token=current outcome=OK queued_ms=3 engine_ms=201',
  ].join('\n');
  assert.deepEqual(loggedMeasures(output), {
    demandes: { 'argos summary OK': 2, 'unknown summary UNAUTHENTICATED': 1 },
    charges: { 'argos summary': { demandes: 2, attente_ms: 15, moteur_ms: 401 } },
  });
});

test('les durées reçues ne couvrent que les demandes servies qui les donnent', () => {
  const loads = receivedLoads([...requests, { client: 'argos', operation: 'summary', issue: 'OK', attente_ms: null, moteur_ms: null }]);
  assert.deepEqual(loads, { 'argos summary': { demandes: 2, attente_ms: 40, moteur_ms: 401 } });
  assert.deepEqual(loadGaps(loads, publishedLoads(reading), 1), []);
});

test('un écart de durée, de nombre ou une charge absente dépasse la tolérance', () => {
  const load = { demandes: 2, attente_ms: 40, moteur_ms: 400 };
  assert.deepEqual(loadGaps({ a: load }, { a: { ...load, moteur_ms: 402 } }, 1), []);
  assert.equal(loadGaps({ a: load }, { a: { ...load, moteur_ms: 403 } }, 1).length, 1);
  assert.equal(loadGaps({ a: load }, { a: { ...load, attente_ms: 37 } }, 1).length, 1);
  assert.equal(loadGaps({ a: load }, { a: { ...load, demandes: 3 } }, 1).length, 1);
  assert.deepEqual(loadGaps({ a: load }, {}, 1), [{ cle: 'a', attendu: load, publie: null }]);
});

test('une campagne nomme ce qui ne concorde pas', () => {
  const agreed = {
    issues: { clients: [], journal: [] }, durees: { reponses: [], journal: [] },
    publiees: publishedCounts(reading), quota: [3600], occupes: [null],
  };
  assert.deepEqual(unexpectedMeasures(agreed, ['argos summary OK']), []);
  assert.deepEqual(unexpectedMeasures({ ...agreed, quota: [], occupes: [12] }, ['minos vectors OK']), [
    'delai_du_quota', 'saturation_sans_delai', 'presente minos vectors OK',
  ]);
  assert.deepEqual(unexpectedMeasures({ ...agreed, quota: [null], issues: { clients: [{}], journal: [] } }, []), ['issues_des_clients', 'delai_du_quota']);
});

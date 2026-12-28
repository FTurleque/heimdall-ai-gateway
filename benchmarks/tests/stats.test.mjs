import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  addedLatency, averagedMedian, counts, fisherExact, groupRows, latencyGrade, mcnemarExact, memoryGrade, percentile, rank, rankMedian, seriesDurations,
  spread, summarize,
} from '../src/stats.mjs';

const row = (total_ms, extra = {}) => ({
  profil: 'simule', phase: 'chaud', candidat: 'x', concurrence: 1, serie: 1, statut: 'OK', total_ms, ...extra,
});
const oneToTwenty = Array.from({ length: 20 }, (_, index) => row(20 - index));

test('EVAL-05-S1 : série connue avec deux échecs', () => {
  const summary = summarize([...oneToTwenty, row(9999, { statut: 'ERREUR' }), row(9999, { statut: 'DELAI' })]);
  assert.equal(summary.p50_ms, 10);
  assert.equal(summary.p95_ms, 19);
  assert.equal(summary.succes, 20);
  assert.equal(summary.erreurs + summary.delais_depasses, 2);
});

test('rang supérieur sur de petites séries', () => {
  assert.equal(percentile([], 0.95), null);
  assert.equal(percentile([7], 0.95), 7);
  assert.equal(percentile([3, 1, 2], 0.5), 2);
  assert.equal(percentile(Array.from({ length: 100 }, (_, i) => i + 1), 0.95), 95);
});

test('EVAL-05-S2 : une donnée absente est comptée, jamais remplacée', () => {
  const summary = summarize([row(1, { rss_additionnelle_mio: null }), row(2)]);
  assert.equal(summary.rss_pic_mio, null);
  assert.equal(summary.manquants.rss_additionnelle_mio, 2);
  assert.equal(summarize([row(1, { rss_additionnelle_mio: 0 })]).rss_pic_mio, 0);
  assert.equal(summarize([row(5, { statut: 'ERREUR' })]).p95_ms, null);
});

test('sans succès ni fait relevé, une moyenne est absente, jamais nulle ni infinie', () => {
  for (const rows of [[], [row(9999, { statut: 'ERREUR' })], [row(1), row(2, { faits_corrects: null })]]) {
    const summary = summarize(rows);
    assert.deepEqual([summary.faits_moyens, summary.cas_sous_deux_faits, summary.consignes_suivies], [null, null, null]);
  }
  assert.equal(summarize([row(1, { faits_corrects: 0 })]).faits_moyens, 0);
});

test('EVAL-04-S1 : aucun mélange de profil, phase ou concurrence', () => {
  const groups = groupRows([
    row(1), row(2, { profil: 'reel' }), row(3, { phase: 'froid' }), row(4, { concurrence: 2 }), row(5, { phase: 'prechauffage' }),
  ]);
  assert.equal(groups.size, 4);
  assert.deepEqual([...groups.values()].map((rows) => rows.length), [1, 1, 1, 1]);
});

test('surcoût : médiane des écarts de p95 au témoin', () => {
  const rows = [10, 20, 30].flatMap((gap, index) => [
    row(100, { serie: index + 1, candidat: 'temoin' }), row(100 + gap, { serie: index + 1 }),
  ]);
  const query = { profil: 'simule', candidat: 'x', concurrence: 1, temoin: 'temoin', series: [1, 2, 3] };
  assert.equal(addedLatency(groupRows(rows), query), 20);
  assert.equal(addedLatency(groupRows(rows.slice(2)), query), null);
  const refusal = row(1, { serie: 1, candidat: 'temoin' });
  assert.equal(addedLatency(groupRows([...rows, refusal]), query), null, 'nombres de succès différents');
});

test('seuils de notation', () => {
  assert.deepEqual([25, 26, 100, 250, 251].map(latencyGrade), [4, 3, 2, 1, 0]);
  assert.deepEqual([256, 512, 1025, 2049].map(memoryGrade), [4, 3, 1, 0]);
  assert.equal(memoryGrade(null), null);
});

test('EVAL-10-S1 : une mesure manquante suspend le classement et est nommée', () => {
  const notes = { maintenance: 4, memoire: 4, compatibilite: 4, latence: 4, reversibilite: 4 };
  const incomplete = rank([{ id: 'a', admissible: true, notes }, { id: 'b', admissible: true, notes: { ...notes, memoire: null } }]);
  assert.equal(incomplete.classement, null);
  assert.deepEqual(incomplete.manquants, ['b : memoire']);
  const complete = rank([
    { id: 'a', admissible: true, notes: { ...notes, latence: 0 } }, { id: 'b', admissible: true, notes },
    { id: 'c', admissible: false, notes: {} },
  ]);
  assert.deepEqual(complete.classement, [{ id: 'b', score: 100 }, { id: 'a', score: 85 }]);
  assert.equal(rank([{ id: 'a', admissible: null, notes }]).classement, null);
});

test('les deux médianes diffèrent sur un effectif pair, et seulement là', () => {
  assert.deepEqual([rankMedian([4, 1, 2, 10]), averagedMedian([4, 1, 2, 10])], [2, 3]);
  assert.deepEqual([rankMedian([5, 1, 9]), averagedMedian([5, 1, 9])], [5, 5]);
  assert.deepEqual([rankMedian([]), averagedMedian([])], [null, null]);
});

test('les durées d’une série M2 sont absentes sans succès', () => {
  assert.deepEqual(seriesDurations([]), { totalMs: null, engineMs: null, queueMs: null });
  const entries = [{ ms: 10, engineMs: 8, queueMs: 1 }, { ms: 13, engineMs: 9, queueMs: 3 }];
  assert.deepEqual(seriesDurations(entries), {
    totalMs: { median: 12, max: 13, min: 10, all: [10, 13] }, engineMs: { median: 9, max: 9 }, queueMs: { max: 3 },
  });
});

test('une dispersion et un décompte sans valeur ne valent pas zéro', () => {
  assert.deepEqual(spread([3, 1, 2]), { p50: 2, p95: 3, max: 3 });
  assert.deepEqual(spread([]), { p50: null, p95: null, max: null });
  assert.deepEqual(counts([200, 429, 429]), { 200: 1, 429: 2 });
  assert.deepEqual(counts([]), {});
});

const close = (actual, expected) => assert.ok(Math.abs(actual - expected) < 1e-6, `${actual} au lieu de ${expected}`);

test('le test de Fisher redonne des valeurs connues, dans les deux sens', () => {
  // Fisher's tea tasting: 3 of 4 against 1 of 4.
  close(fisherExact([3, 4], [1, 4]), 34 / 70);
  close(fisherExact([1, 4], [3, 4]), 34 / 70);
  close(fisherExact([4, 4], [0, 4]), 2 / 70);
  close(fisherExact([5, 10], [5, 10]), 1);
  close(fisherExact([0, 3], [0, 5]), 1);
  assert.equal(fisherExact([0, 0], [1, 5]), null);
});

test('le test de McNemar exact ne compte que ce qui change, et ne conclut à rien sans changement', () => {
  close(mcnemarExact(5, 0), 2 / 32);
  close(mcnemarExact(6, 1), 16 / 128);
  close(mcnemarExact(1, 6), 16 / 128);
  close(mcnemarExact(3, 3), 1);
  close(mcnemarExact(0, 0), 1);
});

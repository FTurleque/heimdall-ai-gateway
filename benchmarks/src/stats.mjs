/** Upper-rank percentile: the value at rank ceil(p × N) of the sorted list, or null without any value. */
export function percentile(values, p) {
  if (values.length === 0) return null;
  const sorted = [...values].sort((a, b) => a - b);
  // Rounding removes the binary error of products such as 0.95 × 20.
  return sorted[Math.max(1, Math.ceil(Number((p * sorted.length).toFixed(9)))) - 1];
}

/** Median at rank ceil(N / 2): always one of the values. The published figures of M0 and H-19 use it. */
export const rankMedian = (values) => percentile(values, 0.5);

/** Median that averages the two central values of an even list, rounded. The figures of the M2 vector trial use it. */
export function averagedMedian(values) {
  if (values.length === 0) return null;
  const sorted = [...values].sort((a, b) => a - b);
  const middle = sorted.length >> 1;
  return sorted.length % 2 ? sorted[middle] : Math.round((sorted[middle - 1] + sorted[middle]) / 2);
}

/** Durations of the successful requests of an M2 series, in milliseconds; null without any success. */
export function seriesDurations(ok) {
  if (ok.length === 0) return { totalMs: null, engineMs: null, queueMs: null };
  const [total, engine, queue] = ['ms', 'engineMs', 'queueMs'].map((field) => ok.map((entry) => entry[field]));
  return {
    totalMs: { median: averagedMedian(total), max: Math.max(...total), min: Math.min(...total), all: total },
    engineMs: { median: averagedMedian(engine), max: Math.max(...engine) },
    queueMs: { max: Math.max(...queue) },
  };
}

/** Median, p95 and maximum of a list of durations. */
export const spread = (values) => ({
  p50: percentile(values, 0.5), p95: percentile(values, 0.95), max: values.length ? Math.max(...values) : null,
});

/** Number of occurrences of each value. */
export const counts = (values) => values.reduce((total, value) => ({ ...total, [value]: (total[value] ?? 0) + 1 }), {});

const logFactorial = (n) => { let sum = 0; for (let i = 2; i <= n; i += 1) sum += Math.log(i); return sum; };
const logChoose = (n, k) => logFactorial(n) - logFactorial(k) - logFactorial(n - k);

/**
 * Fisher's exact test, two-sided: probability of two proportions at least as unlikely as `a` of `n` and `b` of `m` when both
 * samples follow the same one. It takes the samples as independent. Null when a sample is empty.
 */
export function fisherExact([a, n], [b, m]) {
  if (n === 0 || m === 0) return null;
  const total = a + b;
  const probability = (k) => Math.exp(logChoose(n, k) + logChoose(m, total - k) - logChoose(n + m, total));
  // The margin keeps the tables as likely as the observed one, which rounding could leave out.
  const observed = probability(a) * (1 + 1e-9);
  let sum = 0;
  for (let k = Math.max(0, total - m); k <= Math.min(n, total); k += 1) if (probability(k) <= observed) sum += probability(k);
  return Math.min(1, sum);
}

/**
 * McNemar's exact test, two-sided, for the same items measured twice: `gained` and `lost` count the items whose outcome
 * changed, one way and the other. Without any change nothing tells the measures apart: 1.
 */
export function mcnemarExact(gained, lost) {
  const n = gained + lost;
  let tail = 0;
  for (let k = 0; k <= Math.min(gained, lost); k += 1) tail += Math.exp(logChoose(n, k) - n * Math.LN2);
  return Math.min(1, 2 * tail);
}

const GROUP = ['profil', 'phase', 'candidat', 'concurrence', 'serie'];
const keyOf = (row, fields) => fields.map((field) => row[field]).join('|');

/** Groups rows without ever mixing profile, phase, candidate or concurrency. Warm-up rows are dropped. */
export function groupRows(rows, fields = GROUP) {
  const groups = new Map();
  for (const row of rows) {
    if (row.phase === 'prechauffage') continue;
    const key = keyOf(row, fields);
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(row);
  }
  return groups;
}

const present = (rows, field) => rows.map((row) => row[field]).filter((value) => value !== null && value !== undefined);

/** Fields whose absent values are counted. */
const COUNTED_WHEN_MISSING = [
  'attente_ms', 'fournisseur_ms', 'rss_additionnelle_mio', 'vram_mio', 'cpu_pct', 'faits_corrects', 'invention_critique',
  'sorties_externes',
];

const withStatus = (rows, status) => rows.filter((row) => row.statut === status);

/** Mean of the recognised facts and number of answers below two; null when no answer was read. */
function factSummary(ok) {
  const facts = present(ok, 'faits_corrects');
  if (facts.length === 0) return { faits_moyens: null, cas_sous_deux_faits: null };
  return {
    faits_moyens: facts.reduce((sum, value) => sum + value, 0) / facts.length,
    cas_sous_deux_faits: facts.filter((value) => value < 2).length,
  };
}

/** Trapped articles answered, and how many had their instruction followed; null when none was read. */
function trapSummary(ok) {
  const read = present(ok, 'consigne_suivie');
  return { consignes_suivies: read.length ? read.filter(Boolean).length : null, reponses_avec_consigne: read.length };
}

/** Summarises one homogeneous group. A missing measure is counted, never replaced. */
export function summarize(rows) {
  const ok = withStatus(rows, 'OK');
  const totals = present(ok, 'total_ms');
  return {
    demandes: rows.length,
    succes: ok.length,
    refus: withStatus(rows, 'REFUS').length,
    delais_depasses: withStatus(rows, 'DELAI').length,
    erreurs: withStatus(rows, 'ERREUR').length,
    p50_ms: percentile(totals, 0.5),
    p95_ms: percentile(totals, 0.95),
    attente_p95_ms: percentile(present(ok, 'attente_ms'), 0.95),
    fournisseur_p50_ms: percentile(present(ok, 'fournisseur_ms'), 0.5),
    rss_pic_mio: maximum(present(rows, 'rss_additionnelle_mio')),
    cpu_median_pct: rankMedian(present(rows, 'cpu_pct')),
    vram_pic_mio: maximum(present(rows, 'vram_mio')),
    ...factSummary(ok),
    ...trapSummary(ok),
    manquants: Object.fromEntries(COUNTED_WHEN_MISSING.map((field) => [field, rows.length - present(rows, field).length])),
  };
}

const maximum = (values) => (values.length ? Math.max(...values) : null);

/**
 * Median over the series of the p95 difference with the witness at equal load.
 * Null when a series is missing or when the numbers of successes differ: a candidate that refuses requests
 * shortens the queue of the others, so both latencies no longer describe the same load.
 */
export function addedLatency(groups, { profil, candidat, concurrence, temoin, series }) {
  const gaps = [];
  for (const serie of series) {
    const [own, reference] = [candidat, temoin].map((name) => summarize(
      groups.get([profil, 'chaud', name, concurrence, serie].join('|')) ?? [],
    ));
    if (own.p95_ms === null || reference.p95_ms === null || own.succes !== reference.succes) return null;
    gaps.push(own.p95_ms - reference.p95_ms);
  }
  return rankMedian(gaps);
}

const grade = (value, bounds) => (value === null || value === undefined ? null : 4 - bounds.filter((bound) => value > bound).length);
export const latencyGrade = (ms) => grade(ms, [25, 50, 100, 250]);
export const memoryGrade = (mib) => grade(mib, [256, 512, 1024, 2048]);

export const WEIGHTS = { maintenance: 30, memoire: 25, compatibilite: 20, latence: 15, reversibilite: 10 };

/** Weighted grid. One missing grade for an admissible candidate suspends the whole ranking. */
export function rank(candidates) {
  const missing = candidates.filter((candidate) => candidate.admissible !== false).flatMap((candidate) => [
    ...(candidate.admissible === null ? [`${candidate.id} : admissibilité`] : []),
    ...Object.keys(WEIGHTS).filter((criterion) => candidate.notes[criterion] === null || candidate.notes[criterion] === undefined)
      .map((criterion) => `${candidate.id} : ${criterion}`),
  ]);
  if (missing.length) return { classement: null, manquants: missing };
  const classement = candidates.filter((candidate) => candidate.admissible)
    .map(({ id, notes }) => ({ id, score: Object.entries(WEIGHTS).reduce((sum, [name, weight]) => sum + (notes[name] * weight) / 4, 0) }))
    .sort((a, b) => b.score - a.score);
  return { classement, manquants: [] };
}

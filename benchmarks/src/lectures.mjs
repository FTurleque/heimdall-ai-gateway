// Calls the gateway makes to its engine around one inference (H-50): which ones, how many and how long.
// A result holds paths, counters and durations; never an instruction, a text, an output nor a vector.
import { counts, spread } from './stats.mjs';

const INFERENCES = new Set(['/api/chat', '/api/embed']);
const LOAD = '/api/generate';

/** Reads every operation makes before its inference once the model is in memory, and those the vectors make again after it. */
const STATUS = '/api/status';
const PROFILE_READS = ['/api/tags', '/api/version'];
const IDENTITY = [STATUS, ...PROFILE_READS];
const generation = (profiled) => [STATUS, ...(profiled ? PROFILE_READS : []), '/api/show', '/api/ps'];
export const EXPECTED = {
  sans_profil: {
    resume: { avant: [STATUS, '/api/ps'], apres: [] }, generation: { avant: generation(false), apres: [] },
    flux: { avant: generation(false), apres: [] }, vecteurs: { avant: [...IDENTITY, '/api/ps'], apres: IDENTITY },
  },
  avec_profil: {
    resume: { avant: [...IDENTITY, '/api/ps'], apres: [] }, generation: { avant: generation(true), apres: [] },
    flux: { avant: generation(true), apres: [] }, vecteurs: { avant: [...IDENTITY, '/api/ps'], apres: IDENTITY },
  },
};

/**
 * Splits the exchanges of one request around its inference.
 *
 * @throws when they hold no inference, several ones, or the load of a model: the durations would not be those of the reads
 */
export function aroundInference(exchanges) {
  const at = exchanges.findIndex(({ chemin }) => INFERENCES.has(chemin));
  const inferences = exchanges.filter(({ chemin }) => INFERENCES.has(chemin));
  if (inferences.length !== 1 || exchanges.some(({ chemin }) => chemin === LOAD)) throw new Error('Une seule inférence attendue, sans chargement');
  return { avant: exchanges.slice(0, at), inference: exchanges[at], apres: exchanges.slice(at + 1) };
}

/**
 * Sends requests until one is served: the first one can expire while the engine loads the model.
 *
 * @throws when none of the admitted attempts is served
 */
export async function warmUp(operation, attempts, serve) {
  for (let attempt = 1; attempt <= attempts; attempt += 1) {
    if ((await serve()).issue === 'OK') return;
  }
  throw new Error(`${operation} : aucune demande servie avant la série`);
}

const total = (exchanges) => Number(exchanges.reduce((sum, { ms }) => sum + ms, 0).toFixed(2));
const suiteOf = (exchanges) => exchanges.map(({ chemin }) => chemin);

/** Durations of each read by path, then of all the reads of a request. */
function describeReads(requests) {
  const byPath = Map.groupBy(requests.flat(), ({ chemin }) => chemin);
  return {
    suites: counts(requests.map((reads) => suiteOf(reads).join(' '))),
    par_lecture_ms: Object.fromEntries([...byPath].map(([path, reads]) => [path, spread(reads.map(({ ms }) => ms))])),
    ensemble_ms: spread(requests.map(total)),
  };
}

/** What a series publishes: the reads before and after the inferences, and the durations they compare to. */
export function describeSeries(requests) {
  const parts = requests.map(({ exchanges }) => aroundInference(exchanges));
  return {
    demandes: requests.length, avant: describeReads(parts.map(({ avant }) => avant)), apres: describeReads(parts.map(({ apres }) => apres)),
    inference_ms: spread(parts.map(({ inference }) => inference.ms)), demande_ms: spread(requests.map(({ ms }) => ms)),
  };
}

/** Operations of a setting whose requests did not all make the expected reads, in the expected order. */
export function unexpectedReads(series) {
  const gaps = [];
  for (const [setting, operations] of Object.entries(EXPECTED)) {
    for (const [operation, sides] of Object.entries(operations)) {
      for (const [side, paths] of Object.entries(sides)) {
        const suites = Object.keys(series[setting]?.[operation]?.[side].suites ?? {});
        if (suites.length !== 1 || suites[0] !== paths.join(' ')) gaps.push(`${setting} : ${operation}, ${side}`);
      }
    }
  }
  return gaps;
}

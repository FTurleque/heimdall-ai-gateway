// Bounds of a generation usage (H-39): what a trial keeps of each request, why a request was refused, what it must show.
// An outcome holds codes, durations and lengths; never a request, an instruction or an output.
import { failureCode } from './gateway.mjs';
import { requireAnonymous } from './rapport-pieges.mjs';
import { counts } from './stats.mjs';

/** Bounds of a usage that declares none, as the gateway ships them. */
export const COMMON_BOUNDS = { echeance_ms: 30_000, longueur: 4_000 };

export const CAUSES = { DEADLINE: 'échéance', LENGTH: 'longueur', TOKENS: 'borne de jetons', CONTEXT: 'contexte', UNKNOWN: 'indéterminée' };

const duration = (ms) => `${ms / 1000}S`;

/** Variables that declare a usage of an application, with its own bounds and their ceilings when `bounds` is given. */
export function usageEnvironment({ alias, usage, token, route, bounds }) {
  const client = `HEIMDALL_CLIENTS_${alias.toUpperCase()}`;
  const prefix = `${client}_GENERATION_${usage.toUpperCase()}`;
  return {
    [`${client}_TOKEN`]: token, [`${client}_OPERATIONS`]: 'generation',
    [`${prefix}_${route.manifeste ? 'PROFILE_MANIFEST' : 'MODEL'}`]: route.manifeste ?? route.modele,
    ...(bounds ? {
      HEIMDALL_GENERATION_MAX_TOTAL_CEILING: duration(bounds.echeance_ms),
      HEIMDALL_GENERATION_MAX_OUTPUT_LENGTH_CEILING: String(bounds.longueur),
      [`${prefix}_MAX_TOTAL`]: duration(bounds.echeance_ms), [`${prefix}_MAX_OUTPUT_LENGTH`]: String(bounds.longueur),
    } : {}),
  };
}

/**
 * Manifest of the trial: the status and the runtime of a published profile, with its digest and the oldest engine it
 * accepts, and the context the gateway checks a request against. The gateway sends no option to an EMBEDDED runtime: the
 * engine keeps the context the runtime was built with.
 *
 * @param options.strategie owner of the instruction: INJECTED for a runtime that carries none
 */
export const trialManifest = ({ modele, statut, condense_declare: digest, moteur_minimum: moteur }, { contexte, sortie, id = 'essai', strategie = 'EMBEDDED' }) => `${[
  'schema_version: 1', `id: ${id}`, 'version: "0"', `status: ${statut}`, 'runtime:', '  provider: ollama', `  model_name: ${JSON.stringify(modele)}`,
  `  digest_prefix: "${digest}"`,
  ...(moteur ? [`  minimum_version: "${moteur}"`] : []),
  `prompt_strategy: ${strategie}`, `generation: {num_ctx: ${contexte}, num_predict: ${sortie}}`,
].join('\n')}\n`;

/** Bounds in tokens that a manifest states for its generations, on one line. */
export function declaredTokens(manifest) {
  const line = /^generation:.*$/m.exec(manifest)?.[0] ?? '';
  const read = (field) => Number(new RegExp(String.raw`${field}: *(\d+)`).exec(line)?.[1]);
  const tokens = { contexte: read('num_ctx'), sortie: read('num_predict') };
  if (!(tokens.contexte > 0 && tokens.sortie > 0)) throw new Error('Manifeste sans contexte ou sans sortie maximale');
  return tokens;
}

const REASONS = [
  [/ absent du poste$/, 'modèle absent du moteur'],
  [/mémoire libre/, 'mémoire libre insuffisante'],
  [/ ne devient pas prête /, 'passerelle jamais prête'],
  [/^Manifeste absent/, 'manifeste absent'],
  [/^Empreinte du modèle différente/, 'autre condensé que celui du manifeste'],
  [/^État du moteur illisible/, 'état du moteur illisible'],
  [/^Ollama est introuvable /, 'Ollama introuvable'],
  [/^Le port \d+ est déjà occupé/, 'port déjà occupé'],
  // Every engine of a trial is named after Ollama; any other process is then the gateway.
  [/^\S*ollama\S* ne démarre pas \(code /, 'moteur mort au démarrage, sur un code de sortie'],
  [/^\S*ollama\S* ne démarre pas \(signal /, 'moteur mort au démarrage, par un signal'],
  [/^\S*ollama\S* n'est pas prêt après /, 'moteur jamais prêt dans son délai de démarrage'],
  [/^\S+ ne démarre pas \(code /, 'passerelle morte au démarrage, sur un code de sortie'],
  [/^\S+ ne démarre pas \(signal /, 'passerelle morte au démarrage, par un signal'],
  [/^\S+ n'est pas prêt après /, 'passerelle jamais prête dans son délai de démarrage'],
];

/**
 * What a trial that could not run publishes: a fixed reason and a code. The message of an error stays out, since it can
 * hold a path of the workstation.
 */
export const undetermined = (error) => ({
  resultat: 'indéterminé', cause: REASONS.find(([pattern]) => pattern.test(error.message))?.[1] ?? 'essai interrompu', code: failureCode(error),
});

/**
 * Runs a real trial; one that cannot run is published undetermined. The full message only reaches the console.
 *
 * @throws when the result would hold a personal data: nothing is then published
 */
export async function attempt(measure) {
  let result;
  try {
    result = await measure();
  } catch (error) {
    console.error(error.message);
    return undetermined(error);
  }
  requireAnonymous(JSON.stringify(result));
  return result;
}

/** Text of a given length in code points, made of short words, without a blank at its edges. */
export function textOf(length) {
  const word = 'fait ';
  return word.repeat(Math.ceil(length / word.length)).slice(0, length - 1).concat('s');
}

/** Speed the engine states for its output, in tokens per second; null without a count or a duration. */
const speed = (tokens, nanoseconds) => (tokens > 0 && nanoseconds > 0 ? Number(((tokens * 1e9) / nanoseconds).toFixed(1)) : null);

/**
 * Asks the engine itself, outside the gateway, and keeps how long its output is, how long it took and why it stopped: what
 * no bound of the gateway cut. The body is the one the gateway sends for a profile that carries its own instruction.
 */
export async function engineReference(engine, { model, text, timeoutMs }) {
  const startedAt = performance.now();
  try {
    const response = await fetch(`${engine}/api/chat`, {
      method: 'POST', signal: AbortSignal.timeout(timeoutMs), headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ model, stream: false, keep_alive: 300, messages: [{ role: 'user', content: text }] }),
    });
    const answer = await response.json();
    return {
      statut: response.status, arret: answer.done_reason ?? null, ms: Math.round(performance.now() - startedAt),
      points_de_code: typeof answer.message?.content === 'string' ? [...answer.message.content.trim()].length : null,
      jetons_demande: answer.prompt_eval_count ?? null, jetons: answer.eval_count ?? null, jetons_par_s: speed(answer.eval_count, answer.eval_duration),
    };
  } catch (error) {
    return { statut: null, arret: null, ms: Math.round(performance.now() - startedAt), points_de_code: null, jetons_demande: null, jetons: null, jetons_par_s: null, erreur: failureCode(error) };
  }
}

/**
 * Bound that refused a request, read from what the engine produced without any: the gateway gives one code for an output
 * too long and for one cut at the token bound. Null for a request that was served.
 */
export function causeOf({ issue }, reference, bounds) {
  if (issue === 'OK') return null;
  if (issue === 'TIMEOUT') return CAUSES.DEADLINE;
  if (issue === 'CONTEXT_LIMIT') return CAUSES.CONTEXT;
  if (issue !== 'BAD_RESPONSE' || reference?.points_de_code == null) return CAUSES.UNKNOWN;
  // The length is checked while the output comes, hence before the reason of its end.
  if (reference.points_de_code > bounds.longueur) return CAUSES.LENGTH;
  return reference.arret === 'length' ? CAUSES.TOKENS : CAUSES.UNKNOWN;
}

/**
 * Measures every setting on an item before the next item, and starts with the other setting every other time: two settings
 * compared under the same engine then share what changes during the series.
 *
 * @param settings names of the settings, in the order of an even turn
 * @param measure called with a setting and an item, one at a time
 * @param turnOf turn of an item, its index by default: the settings come in reverse order when it is odd
 * @returns the results of each setting, by name, each with its rank in the whole series
 */
export async function alternate(settings, items, measure, turnOf = (item, index) => index) {
  const results = Object.fromEntries(settings.map((name) => [name, []]));
  let rank = 0;
  for (const [index, item] of items.entries()) {
    for (const name of turnOf(item, index) % 2 === 0 ? settings : settings.toReversed()) {
      rank += 1;
      results[name].push({ rang: rank, ...await measure(name, item) });
    }
  }
  return results;
}

/** Fragments each stream received per second after the first one, by request: the pace of the engine. Null under two fragments. */
export const streamPaces = (requests) => Object.fromEntries(requests.filter(({ forme }) => forme === 'flux').map(({ demande, ms, premier_fragment_ms: first, fragments }) => [
  demande, fragments > 1 && ms > first ? Number((((fragments - 1) * 1000) / (ms - first)).toFixed(1)) : null,
]));

const range = (values) => (values.length ? { min: Math.min(...values), max: Math.max(...values) } : null);

/** Outcomes, causes and extreme values of a series. No percentile: a trial holds too few requests for one. */
export function describeTrial(requests) {
  const ok = requests.filter(({ issue }) => issue === 'OK');
  return {
    demandes: requests.length, issues: counts(requests.map(({ issue }) => issue)),
    causes: counts(requests.map(({ cause }) => cause).filter((cause) => cause !== null)),
    servies: { ms: range(ok.map(({ ms }) => ms)), points_de_code: range(ok.map(({ points_de_code: length }) => length)) },
  };
}

/**
 * Names of the unmet expectations of the simulated campaign.
 *
 * @param result.series requests of each series, by name, each with the outcome it must give and the calls the engine received
 * @param result.voisine summary of another application, sent while a long usage holds the engine
 */
export function unexpectedBounds({ series, voisine }) {
  const checks = {};
  for (const [name, requests] of Object.entries(series)) {
    checks[`${name}_demandes`] = requests.length > 0;
    for (const { cas, attendu, issue, inferences } of requests) checks[`${name}_${cas}`] = issue === attendu && inferences === 1;
  }
  checks.voisine_occupee = voisine.issue === 'BUSY';
  return Object.entries(checks).filter(([, met]) => !met).map(([check]) => check);
}

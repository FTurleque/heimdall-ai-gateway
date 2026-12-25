// Generations asked of the gateway (H-32): what a series keeps of each answer, and what it must show.
// An outcome holds a code, a status, durations and the kind of the output; never an instruction, a text or an output.
import { failureCode, postSummary, queueTime } from './gateway.mjs';
import { counts, spread } from './stats.mjs';
import { serverTimings } from './timing.mjs';

export const GENERATION_PATH = '/v1/generations';

/** Kind of the output of an answer: `texte`, `objet`, or `absente` when it holds neither. */
const outputKind = (answer) => {
  if (typeof answer.text === 'string') return 'texte';
  return answer.output !== null && typeof answer.output === 'object' ? 'objet' : 'absente';
};

/** Sends one generation and keeps its outcome only: `OK`, the code of the refusal, or the name of a network failure. */
export async function generation(url, { token, body, timeoutMs = 120_000 }) {
  const startedAt = performance.now();
  try {
    const response = await postSummary(url, { path: GENERATION_PATH, token, body, timeoutMs });
    const answer = await response.json();
    const engine = serverTimings(response.headers.get('server-timing')).engine;
    return {
      issue: response.ok ? 'OK' : answer.code, statut: response.status, ms: performance.now() - startedAt,
      attente_ms: queueTime(response), moteur_ms: engine ?? null, sortie: response.ok ? outputKind(answer) : null,
      points_de_code: typeof answer.text === 'string' ? [...answer.text].length : null,
    };
  } catch (error) {
    return {
      issue: failureCode(error), statut: null, ms: performance.now() - startedAt, attente_ms: null, moteur_ms: null, sortie: null,
      points_de_code: null,
    };
  }
}

const rounded = (values) => Object.fromEntries(Object.entries(values)
  .map(([name, value]) => [name, value === null ? null : Number(value.toFixed(1))]));

const present = (results, field) => results.map((result) => result[field]).filter((value) => value !== null);

/** Outcomes and durations of a series. Durations and output sizes cover the successes only; an absent value is not a zero. */
export function describeGenerations(results) {
  const ok = results.filter(({ issue }) => issue === 'OK');
  return {
    demandes: results.length,
    issues: counts(results.map(({ issue }) => issue)),
    sorties: counts(present(ok, 'sortie')),
    ms: rounded(spread(ok.map(({ ms }) => ms))),
    moteur_ms: rounded(spread(present(ok, 'moteur_ms'))),
    attente_ms: rounded(spread(present(ok, 'attente_ms'))),
    points_de_code: spread(present(ok, 'points_de_code')),
  };
}

const only = ({ issues, demandes }, issue) => demandes > 0 && issues[issue] === demandes;

/**
 * Names of the unmet expectations of the simulated campaign.
 *
 * @param result.series served series, by name, each with the route the engine must have seen
 * @param result.refus refusals before any inference, by name, each with the code it must give
 * @param result.pannes failures of the engine, by name, each with the code it must give
 */
export function unexpectedGenerations({ series, refus, pannes }) {
  const checks = {};
  for (const [name, { attendu, mesure, recu }] of Object.entries(series)) {
    checks[`${name}_servie`] = only(mesure, 'OK') && mesure.sorties[attendu.sortie] === mesure.demandes;
    checks[`${name}_route`] = recu.length === mesure.demandes && recu.every((call) => call.modele === attendu.modele
      && call.sortie_max === attendu.sortie_max && call.instructions === 1 && call.flux === false
      && call.schema === (attendu.sortie === 'objet'));
  }
  for (const [name, { attendu, issue, inferences }] of Object.entries(refus)) {
    checks[`refus_${name}`] = issue === attendu && inferences === 0;
  }
  for (const [name, { attendu, mesure, inferences }] of Object.entries(pannes)) {
    checks[`panne_${name}`] = only(mesure, attendu) && inferences === mesure.demandes;
  }
  return Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);
}

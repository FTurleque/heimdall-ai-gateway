// Generations read as events (H-34): what a series keeps of each stream, and what it must show.
// An outcome holds a code, a status, durations and counters; never an instruction, a message or a fragment.
import { failureCode } from './gateway.mjs';
import { GENERATION_PATH } from './generation.mjs';
import { counts, spread } from './stats.mjs';

/** Outcome of a stream that closed without its final event. */
export const NO_FINAL_EVENT = 'SANS_ISSUE';
/** Outcome of a stream its client left on purpose. */
export const LEFT = 'PARTI';

export const EVENT_STREAM = 'text/event-stream';

/** Events of a `text/event-stream` body, as they arrive: the name and the JSON data of each. */
export async function* eventsOf(body) {
  const decoder = new TextDecoder();
  let pending = '';
  for await (const chunk of body) {
    pending += decoder.decode(chunk, { stream: true });
    for (let end = pending.indexOf('\n\n'); end !== -1; end = pending.indexOf('\n\n')) {
      const lines = pending.slice(0, end).split('\n');
      pending = pending.slice(end + 2);
      const field = (name) => lines.filter((line) => line.startsWith(`${name}:`)).map((line) => line.slice(name.length + 1).trim()).join('');
      if (field('event')) yield { event: field('event'), data: JSON.parse(field('data') || '{}') };
    }
  }
}

/**
 * Asks one generation for events and keeps its outcome only: `OK` after the event of completion, the code of the final
 * error or of an ordinary refusal, `SANS_ISSUE` for a stream closed without a final event, `PARTI` when the client left,
 * or the name of a network failure. Durations run from the sending of the request: to the head of the answer, to the first
 * and the last fragment, to the final event, then to the end of the connection for `ms`.
 *
 * @param options.leaveAfter fragments after which the client closes the connection; never when absent
 */
export async function streamedGeneration(url, { token, body, timeoutMs = 120_000, leaveAfter }) {
  const startedAt = performance.now();
  const result = {
    issue: NO_FINAL_EVENT, statut: null, flux: false, ms: null, ouverture_ms: null, premier_fragment_ms: null, dernier_fragment_ms: null,
    evenement_final_ms: null, fragments: 0, points_de_code: 0,
  };
  const leaving = new AbortController();
  try {
    const response = await fetch(url + GENERATION_PATH, {
      method: 'POST', signal: AbortSignal.any([AbortSignal.timeout(timeoutMs), leaving.signal]),
      headers: { authorization: `Bearer ${token}`, 'content-type': 'application/json', accept: EVENT_STREAM },
      body: JSON.stringify(body),
    });
    result.ouverture_ms = performance.now() - startedAt;
    result.statut = response.status;
    result.flux = (response.headers.get('content-type') ?? '').startsWith(EVENT_STREAM);
    if (!result.flux) {
      result.issue = response.ok ? 'OK' : (await response.json()).code;
    } else {
      for await (const { event, data } of eventsOf(response.body)) {
        if (event !== 'fragment') result.evenement_final_ms = performance.now() - startedAt;
        if (event === 'done') result.issue = 'OK';
        if (event === 'error') result.issue = data.code;
        if (event !== 'fragment') continue;
        result.fragments += 1;
        result.dernier_fragment_ms = performance.now() - startedAt;
        result.premier_fragment_ms ??= result.dernier_fragment_ms;
        result.points_de_code += [...data.text].length;
        if (result.fragments === leaveAfter) {
          result.issue = LEFT;
          leaving.abort();
          break;
        }
      }
    }
  } catch (error) {
    if (result.issue !== LEFT) result.issue = failureCode(error);
  }
  result.ms = performance.now() - startedAt;
  return result;
}

const rounded = (values) => Object.fromEntries(Object.entries(values)
  .map(([name, value]) => [name, value === null ? null : Number(value.toFixed(1))]));

/** Consecutive steps of a served stream: their durations add up to its whole one, their medians do not. */
const STEPS = {
  ouverture: [null, 'ouverture_ms'], premier_fragment: ['ouverture_ms', 'premier_fragment_ms'], fragments: ['premier_fragment_ms', 'dernier_fragment_ms'],
  evenement_final: ['dernier_fragment_ms', 'evenement_final_ms'], fermeture: ['evenement_final_ms', 'ms'],
};

/** Median, p95 and maximum of each step, over the streams that went through it. */
const stepsOf = (streams) => Object.fromEntries(Object.entries(STEPS).map(([name, [from, to]]) => {
  const passed = streams.filter((stream) => stream[to] !== null && (from === null || stream[from] !== null));
  return [name, rounded(spread(passed.map((stream) => stream[to] - (from === null ? 0 : stream[from]))))];
}));

/** Outcomes and durations of a series of streams. Durations and counters cover the successes only; an absent value is not a zero. */
export function describeStreams(results) {
  const ok = results.filter(({ issue }) => issue === 'OK');
  return {
    demandes: results.length,
    issues: counts(results.map(({ issue }) => issue)),
    flux_ouverts: results.filter(({ flux }) => flux).length,
    ms: rounded(spread(ok.map(({ ms }) => ms))),
    premier_fragment_ms: rounded(spread(ok.map(({ premier_fragment_ms: first }) => first))),
    etapes_ms: stepsOf(ok),
    fragments: spread(ok.map(({ fragments }) => fragments)),
    points_de_code: spread(ok.map(({ points_de_code: length }) => length)),
  };
}

const only = ({ issues, demandes }, issue) => demandes > 0 && issues[issue] === demandes;

/**
 * Names of the unmet expectations of the simulated campaign.
 *
 * @param result.series served series, by name, each with the calls the engine received
 * @param result.melangee streams served while another application saturates its queue
 * @param result.refus requests for events refused before any inference, by name: an ordinary answer, no stream
 * @param result.pannes failures after a fragment, by name, each with the code of its final event
 * @param result.depart a client that left an open stream, then the wait of the next request
 */
export function unexpectedStreams({ series, melangee, refus, pannes, depart }) {
  const checks = {};
  for (const [name, { mesure, recu }] of Object.entries(series)) {
    checks[`${name}_servie`] = only(mesure, 'OK') && mesure.flux_ouverts === mesure.demandes;
    checks[`${name}_en_flux`] = recu.length === mesure.demandes
      && recu.every((call) => call.flux === true && call.instructions === 1 && call.schema === false);
  }
  checks.melangee_servie = only(melangee.flux, 'OK') && melangee.flux.flux_ouverts === melangee.flux.demandes;
  checks.melangee_une_demande_a_la_fois = melangee.moteur_en_cours_max === 1;
  for (const [name, { attendu, issue, flux, inferences }] of Object.entries(refus)) {
    checks[`refus_${name}`] = issue === attendu && flux === false && inferences === 0;
  }
  for (const [name, { attendu, mesure, inferences }] of Object.entries(pannes)) {
    checks[`panne_${name}`] = only(mesure, attendu) && mesure.flux_ouverts === mesure.demandes && inferences === mesure.demandes;
  }
  checks.depart_place_rendue = depart.issue === LEFT && depart.suivante.issue === 'OK'
    && depart.suivante.attente_ms !== null && depart.suivante.attente_ms < depart.attente_max_ms;
  return Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);
}

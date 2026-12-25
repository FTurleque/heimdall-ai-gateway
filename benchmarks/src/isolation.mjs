// Mixed load of two applications on one engine: an application that saturates its queue and an occasional one (H-11).
import { setTimeout as sleep } from 'node:timers/promises';
import { failureCode, postSummary, queueTime } from './gateway.mjs';
import { counts, spread } from './stats.mjs';

const SUMMARY_PATH = '/api/chat';
const VECTOR_PATH = '/api/embed';

/** Sends one request and keeps its outcome only: `OK`, the code of the refusal, or the name of a network failure. */
export async function outcome(url, { path, token, body, timeoutMs = 60_000 }) {
  const startedAt = performance.now();
  try {
    const response = await postSummary(url, { path, token, body, timeoutMs });
    const answer = await response.json();
    return {
      issue: response.ok ? 'OK' : answer.code, statut: response.status, ms: performance.now() - startedAt, attente_ms: queueTime(response),
    };
  } catch (error) {
    return { issue: failureCode(error), statut: null, ms: performance.now() - startedAt, attente_ms: null };
  }
}

/** Keeps `parallel` requests in flight until `stop()`: more than the active slot and the queue hold, so that some are refused. */
export function saturate(send, { parallel, pauseMs }) {
  const results = [];
  const stopping = new AbortController();
  const client = async () => {
    while (!stopping.signal.aborted) {
      const result = await send();
      results.push(result);
      if (result.issue !== 'OK') await sleep(pauseMs);
    }
  };
  const clients = Array.from({ length: parallel }, client);
  return { results, stop: async () => { stopping.abort(); await Promise.all(clients); return results; } };
}

/** Summaries the engine received between position `from` of its log and the next batch; null when no batch followed. */
export function summariesBefore(received, from) {
  const after = received.slice(from).map(({ chemin }) => chemin);
  const batch = after.indexOf(VECTOR_PATH);
  return batch === -1 ? null : after.slice(0, batch).filter((path) => path === SUMMARY_PATH).length;
}

/** Sends `count` requests one after the other and notes how many summaries went before each. */
export async function occasional(send, { count, pauseMs, received }) {
  const results = [];
  for (let i = 0; i < count; i += 1) {
    await sleep(pauseMs);
    const from = received().length;
    const result = await send();
    results.push({ ...result, resumes_avant: result.issue === 'OK' ? summariesBefore(received(), from) : null });
  }
  return results;
}

const rounded = (values) => Object.fromEntries(Object.entries(values)
  .map(([name, value]) => [name, value === null ? null : Number(value.toFixed(1))]));

/** Outcomes and durations of a series. Durations cover the successes only. */
export function describe(results) {
  const ok = results.filter(({ issue }) => issue === 'OK');
  const waits = ok.map(({ attente_ms: wait }) => wait).filter((wait) => wait !== null);
  return {
    demandes: results.length,
    issues: counts(results.map(({ issue }) => issue)),
    ms: rounded(spread(ok.map(({ ms }) => ms))),
    attente_ms: rounded(spread(waits)),
    attentes_absentes: ok.length - waits.length,
  };
}

/**
 * Names of the unmet expectations. A summary already leaving for the engine when the occasional request arrives is the
 * treatment in progress: one at most goes before it, never the queue of the other application.
 */
export function unexpected({ seule, melangee, quota }, { admitted }) {
  const only = ({ issues, demandes }, issue) => demandes > 0 && issues[issue] === demandes;
  const { occasionnelle, saturante } = melangee;
  const checks = {
    occasionnelle_seule: only(seule, 'OK'),
    occasionnelle_servie: only(occasionnelle, 'OK'),
    tour_suivant: occasionnelle.resumes_avant.length === occasionnelle.demandes
      && occasionnelle.resumes_avant.every((before) => before !== null && before <= 1),
    saturante_servie: saturante.issues.OK > 0,
    saturante_refusee: saturante.issues.BUSY > 0,
    saturante_sans_autre_issue: Object.keys(saturante.issues).every((issue) => ['OK', 'BUSY'].includes(issue)),
    moteur_une_demande_a_la_fois: melangee.moteur_en_cours_max === 1,
    quota_admises: quota.saturante.issues.OK === admitted,
    quota_refusees: quota.saturante.issues.QUOTA_EXHAUSTED === quota.saturante.demandes - admitted
      && quota.saturante.demandes > admitted,
    quota_sans_inference: quota.resumes_recus === admitted,
    quota_occasionnelle_servie: only(quota.occasionnelle, 'OK'),
  };
  return Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);
}

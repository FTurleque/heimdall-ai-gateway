// Counters published by the gateway (H-37), compared with what the clients of the bench received and with its log.
// Every key is `application operation outcome`, or `application operation` for a load. No content is read.
import { LEFT } from './flux.mjs';

/** Name the gateway gives to a client that left. */
export const CANCELLED = 'CANCELLED';
/** Name the gateway gives to a request whose token designates no application. */
export const ANONYMOUS = 'unknown';

const OPERATIONS = new Set(['summary', 'vectors', 'generation', 'metrics']);

const add = (totals, key, count = 1) => { totals[key] = (totals[key] ?? 0) + count; };
const sorted = (totals) => Object.fromEntries(Object.entries(totals).sort(([a], [b]) => (a < b ? -1 : 1)));

/** Requests the clients sent, by application, operation and outcome; a departure bears the name the gateway gives it. */
export function receivedCounts(requests) {
  const totals = {};
  for (const { client, operation, issue } of requests) add(totals, `${client} ${operation} ${issue === LEFT ? CANCELLED : issue}`);
  return sorted(totals);
}

/** Requests of a reading of `/v1/metrics`, by application, operation and outcome. */
export const publishedCounts = ({ requests }) => sorted(Object.fromEntries(requests
  .map(({ client, operation, outcome, count }) => [`${client} ${operation} ${outcome}`, count])));

const emptyLoad = () => ({ demandes: 0, attente_ms: 0, moteur_ms: 0 });

function addLoad(loads, key, { attente_ms: wait, moteur_ms: engine }) {
  loads[key] ??= emptyLoad();
  loads[key].demandes += 1;
  loads[key].attente_ms += wait;
  loads[key].moteur_ms += engine;
}

const roundedLoads = (loads) => sorted(Object.fromEntries(Object.entries(loads).map(([key, load]) => [key, {
  demandes: load.demandes, attente_ms: Math.round(load.attente_ms), moteur_ms: Math.round(load.moteur_ms),
}])));

/** Operation and `name=value` fields of a line about a request; null for any other line. */
function requestLine(line) {
  const words = line.split(' ');
  const position = words.findIndex((word) => word.startsWith('client='));
  const operation = words[position - 1];
  if (!OPERATIONS.has(operation)) return null;
  const fields = Object.fromEntries(words.slice(position).filter((word) => word.includes('=')).map((word) => word.trim().split('=')));
  return { operation, ...fields };
}

/** Requests and durations the gateway wrote in its log, line by line. */
export function loggedMeasures(output) {
  const requests = {};
  const loads = {};
  for (const line of output.split('\n').map(requestLine).filter(Boolean)) {
    add(requests, `${line.client} ${line.operation} ${line.outcome}`);
    if (line.queued_ms !== undefined) {
      addLoad(loads, `${line.client} ${line.operation}`, { attente_ms: Number(line.queued_ms), moteur_ms: Number(line.engine_ms) });
    }
  }
  return { demandes: sorted(requests), charges: roundedLoads(loads) };
}

/** Durations the clients read in the answers of the served requests, by application and operation. An answer without them is left out. */
export function receivedLoads(requests) {
  const loads = {};
  for (const request of requests) {
    if (request.issue === 'OK' && Number.isFinite(request.attente_ms) && Number.isFinite(request.moteur_ms)) {
      addLoad(loads, `${request.client} ${request.operation}`, request);
    }
  }
  return roundedLoads(loads);
}

/** Durations of a reading of `/v1/metrics`, by application and operation. */
export const publishedLoads = ({ admitted }) => sorted(Object.fromEntries(admitted
  .map(({ client, operation, count, queuedMs, engineMs }) => [`${client} ${operation}`, { demandes: count, attente_ms: queuedMs, moteur_ms: engineMs }])));

/** Keys whose counts differ between two readings, with both values; empty when they agree. */
export function differences(expected, published) {
  return [...new Set([...Object.keys(expected), ...Object.keys(published)])].sort((a, b) => (a < b ? -1 : 1))
    .filter((key) => (expected[key] ?? 0) !== (published[key] ?? 0))
    .map((key) => ({ cle: key, attendu: expected[key] ?? 0, publie: published[key] ?? 0 }));
}

/**
 * Loads that differ from a reference by more than the tolerance. Each request may bring its own rounding: the tolerance is
 * a number of milliseconds per request. Only the loads of the reference are compared.
 */
export function loadGaps(reference, published, toleranceMs) {
  return Object.entries(reference).filter(([key, expected]) => {
    const load = published[key];
    if (load === undefined || load.demandes !== expected.demandes) return true;
    return ['attente_ms', 'moteur_ms'].some((field) => Math.abs(load[field] - expected[field]) > toleranceMs * expected.demandes);
  }).map(([key, expected]) => ({ cle: key, attendu: expected, publie: published[key] ?? null }));
}

/**
 * Names of the unmet expectations of a campaign.
 *
 * @param result.issues differences of the outcomes with the clients and with the log
 * @param result.durees gaps of the durations with the answers and with the log
 * @param result.publiees outcomes of the reading
 * @param result.quota refusals of the exhausted application, each with its announced delay
 * @param result.occupes delays announced by the `BUSY` refusals
 * @param required keys the campaign must have produced, so that an empty reading never agrees
 */
export function unexpectedMeasures({ issues, durees, publiees, quota, occupes }, required) {
  const checks = {
    issues_des_clients: issues.clients.length === 0,
    issues_du_journal: issues.journal.length === 0,
    durees_des_reponses: durees.reponses.length === 0,
    durees_du_journal: durees.journal.length === 0,
    delai_du_quota: quota.length > 0 && quota.every((delay) => Number.isInteger(delay) && delay >= 1 && delay <= 3600),
    saturation_sans_delai: occupes.length > 0 && occupes.every((delay) => delay === null),
    ...Object.fromEntries(required.map((key) => [`presente ${key}`, publiees[key] > 0])),
  };
  return Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);
}

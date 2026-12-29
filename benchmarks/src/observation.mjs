// What the gateway sends to its engine and what the engine answers, read on the loopback between them (H-35).
// An exchange holds a path, statuses, names of fields, counters and durations; never an instruction, a message or an output.
import { createServer } from 'node:http';
import { setTimeout as sleep } from 'node:timers/promises';
import { failureCode, postSummary, readiness } from './gateway.mjs';

/** Calls the gateway makes to its engine: the only ones the relay forwards. */
const ENGINE_PATHS = ['/api/chat', '/api/embed', '/api/generate', '/api/ps', '/api/show', '/api/status', '/api/tags', '/api/version'];

/** Causes of an engine error that the bench recognises. Any other message is `autre`: it may quote a content. */
const ERROR_CAUSES = [
  [/grammar/i, 'grammaire du schéma'],
  [/not found/i, 'modèle absent'],
  [/memory/i, 'mémoire'],
  [/unexpectedly stopped|terminated|wsarecv|EOF|connection/i, 'exécuteur arrêté'],
  [/repeat|loop/i, 'répétition arrêtée'],
];

export const errorCause = (message) => ERROR_CAUSES.find(([pattern]) => pattern.test(message))?.[1] ?? 'autre';

/** Shape of the body of a chat call: which fields it has, not what they hold. */
export const shapeOf = (body) => ({
  champs: Object.keys(body).sort((left, right) => left.localeCompare(right)),
  roles: (body.messages ?? []).map(({ role }) => role),
  flux: body.stream === true, options: body.options ? Object.keys(body.options).sort((left, right) => left.localeCompare(right)) : null,
  octets_messages: (body.messages ?? []).reduce((total, { content }) => total + Buffer.byteLength(content), 0),
});

/** End of a chat answer, whole or streamed: its last line that is JSON. */
export function endOfAnswer(text) {
  const last = text.trim().split('\n').at(-1);
  let answer;
  try {
    answer = JSON.parse(last);
  } catch {
    // An answer cut before its end has no readable last line.
    return { arret: null, jetons_demande: null, jetons: null, erreur: null };
  }
  return {
    arret: answer.done_reason ?? null, jetons_demande: answer.prompt_eval_count ?? null, jetons: answer.eval_count ?? null,
    erreur: typeof answer.error === 'string' ? errorCause(answer.error) : null,
  };
}

/**
 * Relay on the loopback in front of an engine. It forwards the calls of the gateway as they are and keeps the exchanges.
 * Any other path is refused with 404, so that the address called never holds a text of the request.
 *
 * @param engine address of the engine
 * @param options.onError receives the message of an engine error, for the console of the workstation only
 * @param options.decimals decimals kept of a duration in milliseconds: some states of an engine take less than one
 */
export function createObserver(engine, { onError = () => {}, decimals = 0 } = {}) {
  const exchanges = [];
  let blocked = false;

  const forward = async (path, request, response, body, exchange) => {
    const gone = new AbortController();
    response.on('close', () => gone.abort());
    const answer = await fetch(engine + path, {
      method: request.method, signal: gone.signal, headers: { 'content-type': 'application/json' }, ...(body.length ? { body } : {}),
    });
    exchange.statut = answer.status;
    response.writeHead(answer.status, { 'content-type': answer.headers.get('content-type') ?? 'application/json' });
    const chunks = [];
    for await (const chunk of answer.body) {
      chunks.push(chunk);
      response.write(chunk);
    }
    if (exchange.forme) {
      const text = Buffer.concat(chunks).toString('utf8');
      Object.assign(exchange, endOfAnswer(text));
      if (exchange.erreur) onError(text);
    }
  };

  const server = createServer(async (request, response) => {
    const startedAt = performance.now();
    const path = ENGINE_PATHS.find((known) => known === request.url);
    const chat = path === '/api/chat';
    const exchange = { chemin: path ?? 'autre', statut: null };
    try {
      const chunks = [];
      for await (const chunk of request) chunks.push(chunk);
      const body = Buffer.concat(chunks);
      if (chat) exchange.forme = shapeOf(JSON.parse(body.toString('utf8')));
      if (!path) {
        exchange.statut = 404;
        response.writeHead(404, { 'content-type': 'application/json' });
      } else if (chat && blocked) {
        exchange.retenu = true;
        response.writeHead(503, { 'content-type': 'application/json' });
      } else {
        await forward(path, request, response, body, exchange);
      }
    } catch (error) {
      exchange.coupure = failureCode(error);
      response.destroy();
    }
    exchange.ms = Number((performance.now() - startedAt).toFixed(decimals));
    exchanges.push(exchange);
    response.end();
  });

  return {
    /** Exchanges that ended, in their order. */
    exchanges: () => [...exchanges],
    chats: () => exchanges.filter(({ chemin }) => chemin === '/api/chat'),
    /** Holds back the chat calls: the gateway then tells which requests it lets through, without any inference. */
    block: (value) => { blocked = value; },
    listen: () => new Promise((resolve, reject) => {
      server.once('error', reject);
      server.listen(0, '127.0.0.1', () => resolve(`http://127.0.0.1:${server.address().port}`));
    }),
    close: () => new Promise((resolve) => {
      server.close(resolve);
      server.closeAllConnections();
    }),
  };
}

/** Sends one request and keeps its status, its code and the profile its answer names; never its text. */
export async function served(url, { path, token, body, flux = false, timeoutMs = 120_000 }) {
  const startedAt = performance.now();
  const done = (result) => ({ ...result, ms: Math.round(performance.now() - startedAt) });
  try {
    const response = await postSummary(url, { path, token, body, timeoutMs, headers: flux ? { accept: 'text/event-stream' } : {} });
    const text = await response.text();
    const code = response.ok ? (/^event: ?error\ndata: ?.*"code":"([A-Z_]+)"/m.exec(text)?.[1] ?? 'OK') : JSON.parse(text).code;
    return done({ statut: response.status, issue: code, profil: response.headers.get('heimdall-profile') });
  } catch (error) {
    return done({ statut: null, issue: failureCode(error), profil: null });
  }
}

/**
 * What the readiness probe answers over a whole duration: how many times each status came, `null` when none did.
 */
export async function readinessOver(url, { durationMs, pollMs }) {
  const statuts = {};
  const startedAt = performance.now();
  do {
    const { statut } = await readiness(url);
    statuts[statut] = (statuts[statut] ?? 0) + 1;
    await sleep(pollMs);
  } while (performance.now() - startedAt < durationMs);
  return { duree_ms: Math.round(performance.now() - startedAt), statuts };
}

/**
 * What the log of the gateway says of a refused runtime: the number of its lines, whether each names the expected profile,
 * and their causes. No line leaves this function.
 *
 * @param label `id@version` of the profile
 */
export function loggedRefusals(log, label) {
  const lines = [...log.matchAll(/profile runtime refused: profile=(\S+) version=(\S+) cause=([A-Z_]+)/g)];
  return {
    lignes: lines.length, profil_attendu: lines.length > 0 && lines.every(([, id, version]) => `${id}@${version}` === label),
    causes: [...new Set(lines.map(([, , , cause]) => cause))],
  };
}

/**
 * Largest length that `accepts` admits, between 1 and `high`, for a rule that admits every shorter one.
 *
 * @returns null when even the shortest is refused
 */
export async function largestAccepted(accepts, high) {
  if (!await accepts(1)) return null;
  if (await accepts(high)) return high;
  let [admitted, refused] = [1, high];
  while (refused - admitted > 1) {
    const middle = Math.floor((admitted + refused) / 2);
    if (await accepts(middle)) admitted = middle;
    else refused = middle;
  }
  return admitted;
}

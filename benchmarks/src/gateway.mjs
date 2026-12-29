// The gateway built from prototypes/quarkus-gateway, as every campaign starts it, waits for it and calls it.
import { readdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { assertLoopback, quarkusJar, repoDir } from './config.mjs';
import { sha256 } from './corpus.mjs';
import { findJava, startProcess } from './processes.mjs';

export const GATEWAY_JAR = join(repoDir, quarkusJar);
/** Folder of the jar that holds the code of the gateway; the launcher above only points to it. */
export const GATEWAY_APP_DIR = join(dirname(GATEWAY_JAR), 'app');

const applicationJars = () => readdirSync(GATEWAY_APP_DIR).filter((name) => name.endsWith('.jar')).sort();
const digestOf = (jar) => sha256(readFileSync(join(GATEWAY_APP_DIR, jar)));

/** Fingerprint of the code of the gateway: the launcher jar does not change with it. */
export const applicationDigest = () => sha256(applicationJars().map(digestOf).join('\n'));

/**
 * Digest of the only application jar, as `sha256sum` gives it: the `empreinte_jar` that H-40 publishes. `applicationDigest`
 * hashes a list of digests, so its value differs for the same file.
 */
export function jarDigest() {
  const jars = applicationJars();
  if (jars.length !== 1) throw new Error('Un seul jar attendu : lancer mvn package');
  return digestOf(jars[0]);
}

let java;

/** Variables that declare ARGOS as the client allowed to ask for summaries. */
export const argosClient = (token) => ({ HEIMDALL_CLIENTS_ARGOS_TOKEN: token, HEIMDALL_CLIENTS_ARGOS_OPERATIONS: 'summary' });

/**
 * Starts the gateway on a loopback engine.
 *
 * @param options.model engine model, absent when the environment names a profile manifest
 * @param options.jvm JVM options placed before the jar
 * @param options.ready path that tells the process has started, liveness by default
 * @param options.timeoutMs start-up limit of `startProcess`, its own default when absent
 */
export async function startGateway({ id, port, engine, model, env = {}, jvm = [], ready = '/health/live', timeoutMs }) {
  assertLoopback(engine);
  // Looked up once: the version check must not count in the start-up time of a later gateway.
  java ??= findJava();
  return startProcess({
    id, file: java, args: [...jvm, '-jar', GATEWAY_JAR], port, ready, timeoutMs,
    env: { HEIMDALL_PORT: String(port), HEIMDALL_ENGINE_URL: engine, ...(model ? { HEIMDALL_ENGINE_MODEL: model } : {}), ...env },
  });
}

/**
 * Code of a network failure, such as ECONNREFUSED, or its name: never a message, which may hold an address or a path.
 * An expired delay is a DOMException, whose code is a number: its name, TimeoutError, is the cause to publish.
 */
export const failureCode = (error) => [error.cause?.code, error.code].find((code) => typeof code === 'string') ?? error.name;

/** Readiness probe: the status, or a null status with the cause of the failure. */
export async function readiness(url) {
  try {
    return { statut: (await fetch(`${url}/health/ready`, { signal: AbortSignal.timeout(5000) })).status };
  } catch (error) {
    return { statut: null, erreur: failureCode(error) };
  }
}

/** Waits for a ready gateway and returns the elapsed time. Each caller states its own limit and polling interval. */
export async function untilReady(url, { timeoutMs, pollMs }) {
  if (!(timeoutMs > 0 && pollMs > 0)) throw new Error('Délai et intervalle attendus');
  const startedAt = performance.now();
  for (;;) {
    const { statut, erreur } = await readiness(url);
    if (statut === 200) return Math.round(performance.now() - startedAt);
    if (performance.now() - startedAt > timeoutMs) {
      const cause = erreur ?? `statut ${statut}`;
      throw new Error(`${url} ne devient pas prête (${cause})`);
    }
    await sleep(pollMs);
  }
}

/** Sends one summary request and gives the raw response: each campaign reads and times it its own way. */
export const postSummary = (url, {
  token, body, raw, type = 'application/json', headers = {}, timeoutMs, path = '/v1/summaries',
}) => fetch(url + path, {
  method: 'POST', signal: AbortSignal.timeout(timeoutMs),
  headers: { ...(token ? { authorization: `Bearer ${token}` } : {}), 'content-type': type, ...headers },
  body: raw ?? JSON.stringify(body),
});

/** Time spent in the queue of the gateway, null when the response does not state it. */
export function queueTime(response) {
  const queue = /queue;dur=([\d.]+)/.exec(response.headers.get('server-timing') ?? '');
  return queue ? Math.round(Number(queue[1])) : null;
}

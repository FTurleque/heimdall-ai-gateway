// Reference profile (H-33): three applications, each with its own rights, behind one gateway and one engine.
// A result holds outcomes, counters, durations and memory; never a text, an output nor a vector.
import { setTimeout as sleep } from 'node:timers/promises';
import { holdsDigest } from './engine.mjs';
import { failureCode, postSummary, readiness } from './gateway.mjs';
import { GENERATION_PATH } from './generation.mjs';
import { counts, spread } from './stats.mjs';
import { serverTimings } from './timing.mjs';
import { VECTORS_PATH } from './vecteurs.mjs';

/** Deadline of a request, queue included, as the gateway ships it (ARCH-008). */
export const DEADLINE_MS = 30_000;

/** Operations each application needs, and no other (MOT-02). */
export const CLIENTS = { argos: ['summary', 'generation'], minos: ['vectors'], jarvis: ['vectors', 'generation'] };
/** Operator that reads the counters, and asks for no inference. */
export const OPERATOR = 'vigie';
export const OPERATIONS = ['summary', 'vectors', 'generation'];
/** Usage of both applications that share the profile, and the usage whose profile the engine does not hold. */
export const SHARED_USAGE = 'question';
export const ABSENT_USAGE = 'absent';

export const tokenOf = (client) => `jeton-fictif-${client}-jeton-fictif-${client}`;

const forward = (path) => path.replaceAll('\\', '/');

/**
 * Clients file of the profile, with fictitious tokens and the routes of the trial.
 *
 * @param options.manifest manifest of the shared profile
 * @param options.absent manifest of a profile the engine does not hold
 * @param options.vectorModel model of the vectors
 * @param options.version version of the engine, which names the vector space: no other version is declared equivalent
 */
export const referenceProperties = ({ manifest, absent, vectorModel, version }) => `${[
  ...Object.entries(CLIENTS).flatMap(([client, operations]) => [
    `heimdall.clients.${client}.token=${tokenOf(client)}`, `heimdall.clients.${client}.operations=${operations.join(',')}`,
  ]),
  `heimdall.clients.${OPERATOR}.token=${tokenOf(OPERATOR)}`, `heimdall.clients.${OPERATOR}.operations=metrics`,
  'heimdall.profiles.admitted-statuses=experimental',
  ...Object.entries(CLIENTS).filter(([, operations]) => operations.includes('generation'))
    .map(([client]) => `heimdall.clients.${client}.generation.${SHARED_USAGE}.profile-manifest=${forward(manifest)}`),
  `heimdall.clients.jarvis.generation.${ABSENT_USAGE}.profile-manifest=${forward(absent)}`,
  `heimdall.vectors.model=${vectorModel}`, `heimdall.vectors.reference-version=${version}`,
].join('\n')}\n`;

const rounded = (value) => (value === undefined || value === null ? null : Math.round(value));

/** Path and body of a request; `texts` replaces the short synthetic text. */
export function requestOf(operation, { usage = SHARED_USAGE, texts = ['Le dossier de Brumeval contient trois faits : une date, un lieu et un nom.'] } = {}) {
  return {
    summary: () => ({ path: '/v1/summaries', body: { text: texts[0] } }),
    vectors: () => ({ path: VECTORS_PATH, body: { texts } }),
    generation: () => ({ path: GENERATION_PATH, body: { usage, text: `Réponds en une phrase courte : où se passe la scène ?\n\n${texts[0]}` } }),
  }[operation]();
}

/** Sends one request of an application and keeps its outcome, its durations and the profile the answer names. */
export async function ask(url, { client, operation, usage, texts, timeoutMs = 90_000 }) {
  const startedAt = performance.now();
  const done = (result) => ({ client, operation, ...result, ms: rounded(performance.now() - startedAt) });
  try {
    const response = await postSummary(url, { ...requestOf(operation, { usage, texts }), token: tokenOf(client), timeoutMs });
    const answer = await response.json();
    const { queue, engine } = serverTimings(response.headers.get('server-timing'));
    return done({
      issue: response.ok ? 'OK' : answer.code, statut: response.status, profil: response.headers.get('heimdall-profile'),
      attente_ms: rounded(queue), moteur_ms: rounded(engine),
    });
  } catch (error) {
    return done({ issue: failureCode(error), statut: null, profil: null, attente_ms: null, moteur_ms: null });
  }
}

/** Operations that the token of an application must not open. */
export const forbiddenOf = (client) => OPERATIONS.filter((operation) => !CLIENTS[client].includes(operation));

async function inTurn(url, pairs) {
  const results = [];
  for (const [client, operation] of pairs) results.push(await ask(url, { client, operation }));
  return results;
}

/** Every operation outside the rights of each application, then the inferences the engine received meanwhile (MOT-02-S1). */
export async function askForbidden(url, inferences) {
  const before = inferences();
  const demandes = await inTurn(url, Object.keys(CLIENTS).flatMap((client) => forbiddenOf(client).map((operation) => [client, operation])));
  return { demandes, inferences: inferences() - before };
}

/** Every operation inside the rights of each application (MOT-02-S2). */
export const askPermitted = (url) => inTurn(url, Object.entries(CLIENTS).flatMap(([client, operations]) => operations.map((operation) => [client, operation])));

/** Loads that an engine gave up, read from what one run of it wrote. */
export const abandonedLoads = (output) => output.split('aborting load').length - 1;

/** Models an engine lists under a digest, whole or by its first characters, and how many other tags share the name of the profile. */
export async function copiesOf(engine, { modele, condense }) {
  const { models } = await (await fetch(`${engine}/api/tags`)).json();
  const same = models.filter(({ digest }) => holdsDigest(digest, condense)).map(({ name }) => name);
  const family = `${modele.split(':')[0]}:`;
  return { exemplaires: same, autres_versions: models.filter(({ name, digest }) => name.startsWith(family) && !holdsDigest(digest, condense)).length };
}

/**
 * Two applications on one profile at the same time, then a route to a profile the engine does not hold (MOT-06). The pair
 * is asked twice: as the engine is, where the load of the profile may outlast the wait of the second application, then on
 * the loaded profile. Only the second pair is judged.
 *
 * @param load loads the profile in the engine, outside the gateway
 */
export async function shareProfile(url, engine, profile, load = async () => {}) {
  const together = () => Promise.all(['argos', 'jarvis'].map((client) => ask(url, { client, operation: 'generation' })));
  const ensemble_sans_chargement = await together();
  await load();
  const ensemble = await together();
  const liste = await copiesOf(engine, profile);
  const absent = await ask(url, { client: 'jarvis', operation: 'generation', usage: ABSENT_USAGE });
  const apres = await inTurn(url, [['argos', 'generation'], ['jarvis', 'generation'], ['minos', 'vectors'], ['argos', 'summary']]);
  return { ensemble_sans_chargement, ensemble, liste, absent, apres };
}

/** Loops of the common load: an application, its operation, its connections, and the texts of each request. */
export const loadSources = ({ article, batch }) => [
  { client: 'argos', operation: 'summary', connexions: 1, texts: [article] },
  { client: 'argos', operation: 'generation', connexions: 1 },
  { client: 'minos', operation: 'vectors', connexions: 2, texts: batch },
  { client: 'jarvis', operation: 'vectors', connexions: 1 },
  { client: 'jarvis', operation: 'generation', connexions: 1 },
];

/** Every loop at once for a duration: each connection sends its next request `pauseMs` after an answer (MOT-07-S1). */
export async function commonLoad(url, sources, { durationMs, pauseMs }) {
  const end = performance.now() + durationMs;
  const loop = async ({ client, operation, texts }) => {
    const results = [];
    do {
      results.push(await ask(url, { client, operation, texts }));
      await sleep(pauseMs);
    } while (performance.now() < end);
    return results;
  };
  return (await Promise.all(sources.flatMap((source) => Array.from({ length: source.connexions }, () => loop(source))))).flat();
}

const known = (results, field) => results.map((result) => result[field]).filter((value) => value !== null);

/** Served requests, refusals by code, wait and engine time of a list. A duration without any value stays null, never a zero. */
export function describeLoad(results) {
  const ok = results.filter(({ issue }) => issue === 'OK');
  const refused = results.filter(({ issue }) => issue !== 'OK');
  return {
    demandes: results.length, servies: ok.length, refus: counts(refused.map(({ issue }) => issue)),
    attente_ms: spread(known(ok, 'attente_ms')), moteur_ms: spread(known(ok, 'moteur_ms')), total_ms: spread(known(ok, 'ms')),
    duree_des_refus_ms: spread(known(refused, 'ms')),
  };
}

/** The same figures by application, then by application and operation. */
export function describeClients(results) {
  const by = (keyOf) => Object.fromEntries([...new Set(results.map(keyOf))].sort((left, right) => left.localeCompare(right, 'en'))
    .map((key) => [key, describeLoad(results.filter((result) => keyOf(result) === key))]));
  return { par_client: by(({ client }) => client), par_operation: by(({ client, operation }) => `${client} ${operation}`) };
}

/** Every ordered change between the three models, once each. */
export const CYCLE = ['summary', 'vectors', 'generation', 'summary', 'generation', 'vectors', 'summary'];
/** Application that asks for each operation while the models change. */
const ASKER = { summary: 'argos', vectors: 'minos', generation: 'jarvis' };

const mib = (bytes) => (Number.isFinite(bytes) ? Math.round(bytes / 2 ** 20) : null);

/** Models an engine holds in memory, with their size and the part of it that is on the graphics card. */
export async function loadedModels(engine) {
  const { models } = await (await fetch(`${engine}/api/ps`, { signal: AbortSignal.timeout(10_000) })).json();
  return models.map(({ name, size, size_vram: vram, context_length: context }) => ({
    modele: name, memoire_mio: mib(size), dont_carte_mio: mib(vram), contexte: context ?? null,
  }));
}

/** A request longer than the deadline, or that the gateway cut there. */
export const late = ({ ms, issue }) => issue === 'TIMEOUT' || ms > DEADLINE_MS;

/**
 * Calls a model in the engine itself, outside the gateway and its deadline, as the gateway calls it: with the context of
 * the summaries for a base model, without any option for a profile that carries its own.
 */
export async function askEngine(engine, { model, operation, context, timeoutMs = 600_000 }) {
  const startedAt = performance.now();
  const body = operation === 'vectors'
    ? { model, input: ['Texte synthétique.'], truncate: false }
    : {
      model, stream: false, messages: [{ role: 'user', content: 'Réponds par un seul mot.' }],
      ...(context ? { options: { num_ctx: context, num_predict: 16, temperature: 0 } } : {}),
    };
  const response = await fetch(`${engine}${operation === 'vectors' ? '/api/embed' : '/api/chat'}`, {
    method: 'POST', signal: AbortSignal.timeout(timeoutMs), headers: { 'content-type': 'application/json' }, body: JSON.stringify(body),
  });
  const answer = await response.json();
  if (!response.ok) throw new Error(`Le moteur refuse un appel : statut ${response.status}`);
  const load = answer.load_duration;
  return { issue: 'OK', ms: rounded(performance.now() - startedAt), chargement_ms: Number.isFinite(load) ? Math.round(load / 1e6) : null };
}

/**
 * Two requests in a row for each model of a cycle: the first one after a change, the second one on the loaded model
 * (MOT-07-S2).
 *
 * @param send asks for an operation and gives its outcome and its duration
 * @param options.engine engine whose memory is read
 * @param options.names model of each operation
 * @param options.observe further facts of a step, such as the memory of the card
 */
export async function changeModels(send, { engine, names, cycle = CYCLE, observe = async () => ({}) }) {
  const steps = [];
  for (const [index, operation] of cycle.entries()) {
    const held = (await loadedModels(engine)).some(({ modele }) => modele === names[operation]);
    const froid = await send(operation);
    const chaud = await send(operation);
    steps.push({
      de: cycle[index - 1] ?? null, vers: operation, modele_deja_charge: held, froid, chaud, echeance_depassee: late(froid) || late(chaud),
      en_memoire: await loadedModels(engine), ...await observe(),
    });
  }
  return steps;
}

/** The same cycle through the gateway: an outcome, and what the readiness probe then says of the summaries. */
export const throughGateway = (url) => async (operation) => {
  const { issue, statut, ms, attente_ms: wait, moteur_ms: engine } = await ask(url, { client: ASKER[operation], operation });
  return { issue, statut, ms, attente_ms: wait, moteur_ms: engine };
};
export const readinessOf = async (url) => ({ sonde: (await readiness(url)).statut });

/**
 * Asks again through the gateway until an answer comes, `attempts` times at most: what an application meets when a model
 * has never been loaded since the engine started.
 */
export async function firstAccess(send, { attempts = 4 } = {}) {
  const results = [];
  while (results.length < attempts && results.at(-1)?.issue !== 'OK') results.push(await send());
  return { essais: results, servie: results.at(-1).issue === 'OK', echeance_depassee: results.some(late) };
}

/**
 * Outcome of an access tried from a container: reached, refused by an answer or a closed port, or undetermined when the
 * trial itself did not run. The message of a failure stays out: it may hold a path.
 */
export function accessOutcome({ statut, erreur, ms }) {
  if (statut !== null) return { issue: statut < 400 ? 'réussie' : 'refusée', statut, ms: ms ?? null };
  if (ms === undefined) return { issue: 'indéterminée', statut, cause: 'conteneur non exécuté' };
  return { issue: ['ECONNREFUSED', 'ECONNRESET', 'EHOSTUNREACH', 'ENETUNREACH'].includes(erreur) ? 'refusée' : 'indéterminée', statut, cause: erreur, ms };
}

/**
 * Names of the unmet expectations of the rights, of the shared profile and of the common load.
 *
 * @param expected.servis whether the load must serve every application: on a real engine, a refusal is a result
 */
export function unexpectedReference({ refus, permises, partage, charge }, { profil, modele, servis = false }) {
  const only = (requests, issue, statut) => requests.length > 0 && requests.every((request) => request.issue === issue && request.statut === statut);
  const checks = {
    refus_hors_droits: only(refus.demandes, 'FORBIDDEN', 403) && Object.keys(CLIENTS).every((client) => refus.demandes.some((request) => request.client === client)),
    refus_sans_inference: refus.inferences === 0,
    operations_permises: only(permises, 'OK', 200) && permises.length === Object.values(CLIENTS).flat().length,
    profil_partage: only(partage.ensemble, 'OK', 200) && partage.ensemble.length === 2 && partage.ensemble.every((request) => request.profil === profil),
    un_seul_exemplaire: partage.liste.exemplaires.length === 1 && partage.liste.exemplaires[0] === modele,
    profil_absent: only([partage.absent], 'UNAVAILABLE', 503),
    autres_servis: only(partage.apres, 'OK', 200),
    charge_des_trois_clients: Object.keys(CLIENTS).every((client) => charge.par_client[client]?.[servis ? 'servies' : 'demandes'] > 0),
    compteurs_de_la_passerelle: charge.ecarts_avec_les_compteurs.length === 0,
  };
  return Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);
}

/** Outcomes counted by the gateway between two readings of its counters, without those of the operator. */
export function countsBetween(before, after) {
  return Object.fromEntries(Object.entries(after).map(([key, count]) => [key, count - (before[key] ?? 0)])
    .filter(([key, count]) => count > 0 && !key.startsWith(`${OPERATOR} `)));
}

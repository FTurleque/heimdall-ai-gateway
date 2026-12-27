// Vector policy taken from an embedding manifest (H-36): the trials, their expected outcome and what is kept of an answer.
// A result holds statuses, counters, durations and signature fields; never a text nor a vector.
import { sha256 } from './corpus.mjs';
import { failureCode, postSummary } from './gateway.mjs';
import { admittedStatuses } from './pieges.mjs';

export const VECTORS_PATH = '/v1/vectors';
export const PROFILE = { id: 'essai-vecteurs', version: '0.0.0' };

/** Synthetic manifest of an embedding profile: it qualifies nothing, it only names a model the engine holds. */
export const embeddingManifest = ({ modele, condense, dimension, moteur_minimum: moteur }) => `${[
  'schema_version: 1', `id: ${PROFILE.id}`, `version: "${PROFILE.version}"`, 'status: experimental', 'type: embedding', 'runtime:',
  '  provider: ollama', `  model_name: ${JSON.stringify(modele)}`, `  full_digest: "${condense}"`,
  ...(moteur ? [`  minimum_version: "${moteur}"`] : []), `vector_dimension: ${dimension}`,
].join('\n')}\n`;

/** Variables of a client of the vectors and of the policy, which names a model or a manifest. */
export const vectorEnvironment = ({ token, version, modele, manifeste }) => ({
  HEIMDALL_CLIENTS_ESSAI_TOKEN: token, HEIMDALL_CLIENTS_ESSAI_OPERATIONS: 'vectors', HEIMDALL_VECTORS_REFERENCE_VERSION: version,
  ...(manifeste ? { ...admittedStatuses, HEIMDALL_VECTORS_PROFILE_MANIFEST: manifeste } : { HEIMDALL_VECTORS_MODEL: modele }),
});

/** Another digest of the same form: its first character differs, so that no prefix of the real one matches. */
export const otherDigest = (digest) => (digest.startsWith('f') ? '0' : 'f') + digest.slice(1);

/** One gateway per trial: what its policy names, the outcome of a batch and the state of the operation it must give. */
export const trialsOf = ({ condense, dimension }) => ({
  cle: { manifeste: null, issue: 'OK', etat: 'ready' },
  manifeste: { manifeste: { condense, dimension }, issue: 'OK', etat: 'ready' },
  autre_condense: { manifeste: { condense: otherDigest(condense), dimension }, issue: 'UNAVAILABLE', etat: 'unavailable' },
  version_minimale_superieure: { manifeste: { condense, dimension, moteur_minimum: '999.0.0' }, issue: 'UNAVAILABLE', etat: 'unavailable' },
  autre_dimension: { manifeste: { condense, dimension: dimension + 1 }, issue: 'BAD_RESPONSE', etat: 'ready' },
});

/**
 * Sends one batch.
 *
 * @returns what may be published in `resultat`, and apart from it the digest of the vectors, to compare two answers with
 */
export async function askBatch(url, { token, texts, timeoutMs = 60_000 }) {
  const startedAt = performance.now();
  const done = (result, empreinte = null) => ({ resultat: { ...result, ms: Math.round(performance.now() - startedAt) }, empreinte });
  try {
    const response = await postSummary(url, { path: VECTORS_PATH, token, body: { texts }, timeoutMs });
    const profil = response.headers.get('heimdall-profile');
    const body = await response.json();
    if (!response.ok) return done({ statut: response.status, issue: body.code, profil, vecteurs: body.vectors?.length ?? 0, signature: null });
    return done({ statut: response.status, issue: 'OK', profil, vecteurs: body.vectors.length, signature: body.signature }, sha256(JSON.stringify(body.vectors)));
  } catch (error) {
    return done({ statut: null, issue: failureCode(error), profil: null, vecteurs: 0, signature: null });
  }
}

/** State of the vectors in the readiness probe, whose HTTP status speaks for the summaries only. */
export async function vectorState(url) {
  return (await (await fetch(`${url}/health/ready`, { signal: AbortSignal.timeout(5000) })).json()).vectors;
}

/**
 * Differences between the trials and what they must show. The first request of a trial may expire while the engine loads
 * the model: it is published, and not judged.
 *
 * @param size number of texts of a batch
 */
export function unexpectedTrials(results, trials, size) {
  const gaps = [];
  for (const [name, { issue, etat }] of Object.entries(trials)) {
    const { demandes, etat: seen, appels_vecteurs: calls } = results[name];
    if (!demandes.length || demandes.some((request) => request.issue !== issue || request.vecteurs !== (issue === 'OK' ? size : 0))) gaps.push(`${name} : issue`);
    if (seen !== etat) gaps.push(`${name} : état`);
    if ((calls > 0) === (issue === 'UNAVAILABLE')) gaps.push(`${name} : appels de vecteurs`);
    if (demandes.some(({ profil }) => profil !== null)) gaps.push(`${name} : en-tête de profil`);
  }
  const signatures = ['cle', 'manifeste'].flatMap((name) => results[name].demandes.map(({ signature }) => signature?.id));
  if (signatures.includes(undefined) || new Set(signatures).size !== 1) gaps.push('signatures différentes');
  return gaps;
}

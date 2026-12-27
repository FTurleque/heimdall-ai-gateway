// Vectors of two engine versions for the same texts (H-33). Vectors are compared in memory: a result holds cosines only.

const dot = (a, b) => a.reduce((sum, value, index) => sum + value * b[index], 0);
const cosine = (a, b) => dot(a, b) / Math.sqrt(dot(a, a) * dot(b, b));

/** Lowest cosine a text may have for two versions to share a vector space (18 December 2026 comparison). */
export const THRESHOLD = 0.999;

/** Cosine of each text and largest gap between two components; null when the two sets cannot be compared. */
export function compareVectors(reference, candidate, threshold = THRESHOLD) {
  if (!Array.isArray(reference) || !Array.isArray(candidate) || reference.length === 0 || reference.length !== candidate.length
    || reference.some((vector, index) => vector.length !== candidate[index].length)) return null;
  const cosines = reference.map((vector, index) => cosine(vector, candidate[index]));
  const gaps = reference.map((vector, index) => vector.reduce((worst, value, k) => Math.max(worst, Math.abs(value - candidate[index][k])), 0));
  return {
    textes: cosines.length, cosinus_par_texte: cosines.map((value) => Number(value.toFixed(6))),
    cosinus_minimal: Number(Math.min(...cosines).toFixed(6)), textes_sous_le_seuil: cosines.length - cosines.filter((value) => value >= threshold).length,
    vecteurs_identiques: gaps.filter((gap) => gap === 0).length, ecart_maximal: Number(Math.max(...gaps).toPrecision(4)),
  };
}

/** Status and JSON body of a raw HTTP/1.0 answer, as `comparer.mjs` keeps them. */
export function rawAnswer(raw) {
  const split = raw.indexOf('\r\n\r\n');
  return { statut: Number(raw.subarray(0, raw.indexOf('\r\n')).toString().split(' ')[1]), corps: JSON.parse(raw.subarray(split + 4).toString('utf8')) };
}

/**
 * Whether both engines computed on the device of a pass: a card is never compared with a processor.
 *
 * @param measured.reference whether the reference held its model on the card
 * @param measured.installed models the installed engine holds, with the part of each that is on the card
 */
export const onDevice = (device, { reference, installed }) => reference === (device === 'gpu') && installed.length > 0
  && installed.every(({ dont_carte_mio: card }) => card !== null && (card > 0) === (device === 'gpu'));

/**
 * What the comparisons allow to say, never a declaration of equivalence: the owner decides it.
 *
 * @param comparisons one comparison per device, null when it is missing
 * @param identical whether both engines read the same manifest and the same weights
 */
export function verdictOf(comparisons, identical) {
  const all = Object.values(comparisons);
  if (all.some((comparison) => comparison !== null && comparison.textes_sous_le_seuil > 0)) return 'seuil non atteint';
  return identical && all.length > 0 && all.every((comparison) => comparison !== null) ? 'seuil atteint' : 'indéterminé';
}

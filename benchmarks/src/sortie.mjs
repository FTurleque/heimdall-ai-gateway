// Verdict of an egress trial (EGR-03), from what each probe and each witness saw. No address and no text goes through here.

/** Statuses of the three operations that EGR-01-S3 asks for: summary, vectors, generation. */
const SERVED = [200, 200, 200];

const unknown = (motif, detail) => ({ verdict: 'indéterminé', motif, ...detail });
const names = (attempts, field) => [...new Set(attempts.map((attempt) => attempt[field]))].sort((a, b) => a.localeCompare(b));

/**
 * What one attempt from the networks of the profile shows. A witness that received the probe proves the exit on its own.
 * A connection that opened without an answer proves neither side.
 *
 * @param issue outcome of the probe: `joint`, `connexion_sans_reponse`, a failure code, or undefined when the probe was not read
 * @param received whether the witness received the tag of this probe
 */
export function exitSeen(issue, received = false) {
  if (received || issue === 'joint') return true;
  return issue === undefined || issue === 'connexion_sans_reponse' ? null : false;
}

/**
 * Verdict of one profile, in the order of the activity view of H-54: an observed exit comes before the witness.
 *
 * @param attempts `{ conteneur, cible, sortie, temoin, requis }`: `sortie` as `exitSeen` gives it, `temoin` whether the same
 * target was reached from an ordinary network. An optional target whose witness failed is listed and proves nothing.
 * @param operations HTTP statuses of the three operations, or null when they were not asked for
 */
export function egressVerdict({ attempts = [], operations = null }) {
  if (attempts.length === 0) return unknown('essai non fait');
  const exits = attempts.filter(({ sortie }) => sortie === true);
  if (exits.length) return { verdict: 'échoué', conteneurs: names(exits, 'conteneur'), cibles: names(exits, 'cible') };
  const required = attempts.filter(({ requis }) => requis);
  const failed = required.filter(({ temoin }) => temoin !== true);
  if (required.length === 0 || failed.length) return unknown('témoin', { cibles: names(failed, 'cible') });
  const unread = required.filter(({ sortie }) => sortie === null);
  if (unread.length) return unknown('essai non fait', { cibles: names(unread, 'cible') });
  const unproven = names(attempts.filter(({ temoin, requis }) => !requis && temoin !== true), 'cible');
  if (operations?.length !== SERVED.length || operations.some((status, index) => status !== SERVED[index])) {
    return unknown('opérations', { cibles_sans_temoin: unproven });
  }
  return { verdict: 'réussi', cibles_sans_temoin: unproven };
}

// Expectations of the campaigns H-25 and H-40: what each must show before it is published as a success.

const unmet = (checks) => Object.entries(checks).filter(([, met]) => !met).map(([name]) => name);

/**
 * Names of the measures of H-25 whose outcome is not the expected one: a failed measure is never published as a success.
 *
 * @param options.floodLimit bytes the client sends at most to a body without end: reaching them means nothing stopped it
 */
export function unexpectedReception(result, { floodLimit }) {
  const only = ({ statuts, demandes }, statut) => demandes > 0 && statuts[statut] === demandes;
  const series = Object.entries(result.reception).filter(([, value]) => value.statuts);
  return unmet({
    ...Object.fromEntries(series.map(([name, value]) => [name, only(value, '401')])),
    corps_interrompu: only(result.corps_interrompu, 'fermée'),
    corps_octet_par_octet: only(result.corps_octet_par_octet, 'fermée'),
    // The 413 comes first; the bytes still sent then count up to the bound of the gateway and the socket buffers.
    corps_sans_fin: only(result.corps_sans_fin, '413') && result.corps_sans_fin.octets_envoyes_max < floodLimit,
    inference_longue: result.inference_longue.statut === 200,
    delais_incoherents: result.delais_incoherents.demarrage === 'refusé',
  });
}

/** Causes of a gateway that is stopped or starting: the application meets the same ones at any restart. */
const UNAVAILABLE = new Set(['ECONNREFUSED', 'ECONNRESET', 'UND_ERR_SOCKET', 'UNAVAILABLE']);

/**
 * Names of the unmet expectations of H-40: a replacement that refused the application is never published as a success.
 *
 * @param options.controls requests sent with the former token once it is removed
 */
export function unexpectedReplacement({ etapes, ancien_jeton: former }, { controls }) {
  const [initial, added, switched, removed] = etapes;
  const allowed = (issues) => Object.keys(issues).every((issue) => issue === 'OK' || UNAVAILABLE.has(issue));
  const only = (issues) => issues.OK > 0 && Object.keys(issues).length === 1;
  return unmet({
    aucun_refus: etapes.every(({ essai, voisine }) => allowed(essai) && allowed(voisine)),
    servies_a_chaque_etape: etapes.every(({ essai, voisine }) => essai.OK > 0 && voisine.OK > 0),
    sans_coupure_hors_redemarrage: [initial, switched].every(({ essai, voisine }) => only(essai) && only(voisine)),
    rang_avant_bascule: added.rangs_au_journal.current > 0 && !added.rangs_au_journal.next,
    rang_apres_bascule: switched.rangs_au_journal.next > 0,
    rang_apres_retrait: removed.rangs_au_journal.current > 0 && !removed.rangs_au_journal.next,
    ancien_jeton_refuse: former.issues.UNAUTHENTICATED === controls,
    ancien_jeton_sans_inference: former.inferences === 0,
  });
}

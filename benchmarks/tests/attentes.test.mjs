import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { test } from 'node:test';
import { unexpectedReception, unexpectedReplacement } from '../src/attentes.mjs';
import { repoDir } from '../src/config.mjs';

const series = (statut, demandes = 3) => ({ demandes, statuts: { [statut]: demandes } });
const FLOOD = { floodLimit: 1_000 };
const reception = () => ({
  reception: { octets: 262_144, une_a_la_fois: series('401'), simultanees: { connexions: 64, ...series('401') } },
  corps_interrompu: series('fermée'), corps_octet_par_octet: series('fermée'),
  corps_sans_fin: { ...series('413'), octets_envoyes_max: 999 },
  inference_longue: { statut: 200 }, delais_incoherents: { demarrage: 'refusé' },
});

/** Checks that each change alone is reported under its name, and nothing else. */
const eachDeviation = (conforming, unexpected, changes) => {
  assert.deepEqual(unexpected(conforming()), []);
  for (const [label, name, change] of changes) {
    const result = conforming();
    change(result);
    assert.deepEqual(unexpected(result), [name], label);
  }
};

test('H-25 : une réception conforme ne signale rien, chaque écart est signalé par son nom', () => {
  eachDeviation(reception, (result) => unexpectedReception(result, FLOOD), [
    ['un autre statut', 'une_a_la_fois', (result) => { result.reception.une_a_la_fois.statuts = { 401: 2, fermée: 1 }; }],
    ['une série vide', 'une_a_la_fois', (result) => { result.reception.une_a_la_fois = { demandes: 0, statuts: {} }; }],
    ['un refus en parallèle', 'simultanees', (result) => { result.reception.simultanees.statuts = { 503: 3 }; }],
    ['un corps interrompu servi', 'corps_interrompu', (result) => { result.corps_interrompu = series('401'); }],
    ['un corps lent servi', 'corps_octet_par_octet', (result) => { result.corps_octet_par_octet = series('401'); }],
    ['un corps sans fin fermé sans 413', 'corps_sans_fin', (result) => { result.corps_sans_fin.statuts = { fermée: 3 }; }],
    ['un corps sans fin lu jusqu’à la borne du client', 'corps_sans_fin', (result) => { result.corps_sans_fin.octets_envoyes_max = 1_000; }],
    ['une inférence longue coupée', 'inference_longue', (result) => { result.inference_longue.statut = null; }],
    ['des délais incohérents admis', 'delais_incoherents', (result) => { result.delais_incoherents.demarrage = 'accepté'; }],
  ]);
});

const step = (essai, rangs) => ({ essai, voisine: { OK: 9 }, rangs_au_journal: rangs });
const replacement = () => ({
  etapes: [step({ OK: 9 }, { current: 9 }), step({ OK: 9, ECONNREFUSED: 2 }, { current: 9 }), step({ OK: 9 }, { current: 4, next: 5 }),
    step({ OK: 9, UNAVAILABLE: 1 }, { current: 9 })],
  ancien_jeton: { issues: { UNAUTHENTICATED: 5 }, inferences: 0 },
});

test('H-40 : un remplacement conforme ne signale rien, chaque écart est signalé par son nom', () => {
  eachDeviation(replacement, (result) => unexpectedReplacement(result, { controls: 5 }), [
    ['un refus de l’application', 'aucun_refus', ({ etapes }) => { etapes[1].essai.UNAUTHENTICATED = 1; }],
    ['un refus de la voisine', 'aucun_refus', ({ etapes }) => { etapes[3].voisine.FORBIDDEN = 1; }],
    ['une étape sans réponse servie', 'servies_a_chaque_etape', ({ etapes }) => { etapes[1].essai = { ECONNREFUSED: 2 }; }],
    ['une coupure sans redémarrage', 'sans_coupure_hors_redemarrage', ({ etapes }) => { etapes[2].voisine.ECONNRESET = 1; }],
    ['le jeton suivant employé avant la bascule', 'rang_avant_bascule', ({ etapes }) => { etapes[1].rangs_au_journal.next = 1; }],
    ['le jeton suivant jamais employé', 'rang_apres_bascule', ({ etapes }) => { etapes[2].rangs_au_journal = { current: 9 }; }],
    ['le rang suivant après le retrait', 'rang_apres_retrait', ({ etapes }) => { etapes[3].rangs_au_journal.next = 1; }],
    ['l’ancien jeton encore admis', 'ancien_jeton_refuse', (result) => { result.ancien_jeton.issues = { UNAUTHENTICATED: 4, OK: 1 }; }],
    ['une inférence avec l’ancien jeton', 'ancien_jeton_sans_inference', (result) => { result.ancien_jeton.inferences = 1; }],
  ]);
});

test('les relevés publiés de H-25 et de H-40 tiennent leurs attentes', () => {
  const read = (path) => JSON.parse(readFileSync(join(repoDir, 'docs/benchmarks', path), 'utf8'));
  assert.deepEqual(unexpectedReception(read('h25/reception.json'), { floodLimit: 1024 ** 3 }), []);
  assert.deepEqual(unexpectedReplacement(read('h40/remplacement.json'), { controls: 5 }), []);
});

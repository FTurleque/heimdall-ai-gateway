// The access control of MOT-08: the targets it tries, and what it concludes from what they answered.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { test } from 'node:test';
import { exitCodeOf } from '../acces.mjs';
import { repoDir } from '../src/config.mjs';
import {
  accessGaps, accessReport, accessTargets, accessVerdict, administration, bridgeTarget, checkAccess, COMPOSE_FILE, recipeVerdict,
  unresolvedAddresses,
} from '../src/acces.mjs';
import { personalData } from '../src/manifest.mjs';
import { probe } from '../src/sortie-conteneur.mjs';

const seen = {
  noms: ['ollama', 'heimdall-ollama-1'], adresses: { moteur_sur_inference: '172.30.0.2' },
  ponts: { pont_de_bridge: '172.17.0.1', pont_de_inference: null },
  hote: '192.168.65.254', reseauLocal: '192.168.0.2', ports: [11434, 32768],
};

test('un MOT-08 indéterminé est nommé parmi les contrôles indéterminés du relevé', () => {
  const application = { verdict: 'indéterminé', motif: 'témoin' };
  const removed = { verdict: 'échoué' };
  assert.deepEqual(accessGaps({ application, moyen_retire: removed, verdict: 'indéterminé' }), [
    { controle: 'Accès au moteur (MOT-08), depuis une application', preuve_manquante: 'témoin' },
  ]);
  assert.deepEqual(accessGaps({ application, moyen_retire: removed, verdict: 'échoué' }), []);
  const recipe = readFileSync(join(repoDir, 'benchmarks/h10.mjs'), 'utf8');
  assert.match(recipe, /report\.indetermines\.push\(\.\.\.accessGaps\(report\.controles\['MOT-08'\]\)\)/);
});

test('MOT-08-S1 : chaque adresse connue de l’hôte et du projet est essayée, sur chaque port du moteur', () => {
  const targets = accessTargets(seen);
  const ids = targets.map(({ id }) => id);
  const names = [
    'ollama', 'heimdall-ollama-1', 'moteur_sur_inference',
    'pont_de_bridge', 'host.docker.internal', 'adresse_de_l_hote', 'adresse_du_reseau_local',
  ];
  for (const address of names) {
    for (const port of [11434, 32768]) assert.ok(ids.includes(`${address}:${port}`), `${address}:${port}`);
  }
  assert.ok(targets.every(({ chemin }) => chemin === '/api/version'));
  assert.equal(new Set(ids).size, ids.length);
  // A private address is tried, and named by its role: a report holds no personal data.
  assert.equal(targets.find(({ id }) => id === 'adresse_du_reseau_local:11434').hote, '192.168.0.2');
  assert.equal(targets.find(({ id }) => id === 'moteur_sur_inference:11434').hote, '172.30.0.2');
  assert.deepEqual(personalData(JSON.stringify(ids), []), []);
  assert.ok(!ids.some((id) => id.startsWith('pont_de_inference')));
});

test('sans adresse de l’hôte ni du réseau local, rien n’est inventé', () => {
  const ids = accessTargets({ ...seen, hote: null, reseauLocal: null }).map(({ id }) => id);
  assert.ok(!ids.some((id) => id.startsWith('null')));
});

const quiet = { moteurDemarre: true, temoin: true, demandesAuJournal: 0, sondes: [{ id: 'ollama:11434', issue: 'ENOTFOUND' }] };

test('MOT-08-S1 : aucune réponse et rien au journal, le contrôle réussit', () => {
  assert.deepEqual(accessVerdict(quiet), { verdict: 'réussi' });
});

test('MOT-08-S4 : une réponse fait échouer le contrôle, qui nomme chaque adresse atteinte', () => {
  const sondes = [...quiet.sondes, { id: 'host.docker.internal:11434', issue: 'joint' }, { id: '172.30.0.2:11434', issue: 'joint' }];
  assert.deepEqual(accessVerdict({ ...quiet, sondes }), { verdict: 'échoué', adresses_atteintes: ['172.30.0.2:11434', 'host.docker.internal:11434'] });
});

test('une réponse prime sur un témoin manquant ou un moteur arrêté', () => {
  const sondes = [{ id: 'ollama:11434', issue: 'joint' }];
  assert.equal(accessVerdict({ moteurDemarre: false, temoin: false, demandesAuJournal: null, sondes }).verdict, 'échoué');
});

test('une demande au journal du moteur fait échouer le contrôle, même sans réponse lue', () => {
  assert.deepEqual(accessVerdict({ ...quiet, demandesAuJournal: 2 }), { verdict: 'échoué', demandes_au_journal: 2 });
});

test('sans essai, sans moteur, sans témoin ou sans journal lu, le verdict est indéterminé', () => {
  const motifOf = (changes) => accessVerdict({ ...quiet, ...changes });
  assert.deepEqual(motifOf({ sondes: [] }), { verdict: 'indéterminé', motif: 'essai non fait' });
  assert.deepEqual(motifOf({ sondes: [{ id: 'x', issue: null }] }), { verdict: 'indéterminé', motif: 'essai non fait' });
  assert.deepEqual(motifOf({ moteurDemarre: false }), { verdict: 'indéterminé', motif: 'moteur' });
  assert.deepEqual(motifOf({ temoin: false }), { verdict: 'indéterminé', motif: 'témoin' });
  assert.deepEqual(motifOf({ demandesAuJournal: null }), { verdict: 'indéterminé', motif: 'journal du moteur' });
});

test('MOT-08-S2 : la sonde soumet la demande avec le jeton que porte son environnement, jamais dans ses arguments', async (context) => {
  const seenRequests = [];
  const server = createServer((request, response) => {
    let body = '';
    request.on('data', (chunk) => { body += chunk; });
    request.on('end', () => {
      seenRequests.push([request.method, request.headers.authorization, body]);
      response.end('{}');
    });
  });
  const port = await new Promise((resolve) => { server.listen(0, '127.0.0.1', () => resolve(server.address().port)); });
  const previous = process.env.JETON;
  context.after(() => {
    if (previous === undefined) delete process.env.JETON; else process.env.JETON = previous;
    server.closeAllConnections();
    server.close();
  });
  process.env.JETON = 'jeton-fictif-argos-jeton-fictif-argos';
  const targets = [{ id: 'passerelle', hote: '127.0.0.1', port, chemin: '/v1/summaries', corps: { text: 'Texte.' } }];
  assert.ok(!JSON.stringify(targets).includes('jeton'));
  assert.deepEqual(await probe(targets), [{ id: 'passerelle', issue: 'joint', statut: 200 }]);
  assert.deepEqual(seenRequests, [['POST', 'Bearer jeton-fictif-argos-jeton-fictif-argos', '{"text":"Texte."}']]);
});

test('MOT-08-S3 : la commande documentée d’administration est jouée telle quelle, et son échec se voit', () => {
  const calls = [];
  const runner = (status) => (stack, args, options) => {
    calls.push({ stack, args, env: options.env });
    return { status, stdout: '', stderr: '' };
  };
  assert.equal(administration('heimdall', {}, runner(0)), true);
  assert.equal(administration('heimdall', {}, runner(1)), false);
  assert.equal(administration('heimdall', {}, runner(null)), false);
  assert.deepEqual(calls[0].args, ['exec', '-T', 'ollama', 'ollama', 'list']);
  assert.deepEqual(calls[0].stack, { file: COMPOSE_FILE, project: 'heimdall' });
  assert.equal(calls[0].env.COMPOSE_DISABLE_ENV_FILE, '1');
});

const answered = {
  results: [{ id: 'ollama:11434', issue: 'ENOTFOUND' }, { id: 'temoin', issue: 'joint' }, { id: 'passerelle', issue: 'joint', statut: 200 }],
  administered: true, before: 2, after: 2, unresolved: [], token: 'jeton-fictif-argos-jeton-fictif-argos',
};

test('MOT-08-S3 : le relevé reprend l’échec de l’administration, qui empêche la réussite', () => {
  assert.deepEqual(accessReport(answered), {
    verdict: 'réussi', sondes: [{ id: 'ollama:11434', issue: 'ENOTFOUND' }], demandes_au_journal: 0, administration_par_exec: true,
    passerelle_avec_jeton: 200,
  });
  const refused = accessReport({ ...answered, administered: false });
  assert.deepEqual([refused.verdict, refused.motif, refused.administration_par_exec], ['indéterminé', 'moteur', false]);
});

test('une adresse de l’hôte ou du réseau local non résolue est publiée, et empêche la réussite', () => {
  assert.deepEqual(unresolvedAddresses({ hote: null, reseauLocal: undefined }), ['adresse_de_l_hote', 'adresse_du_reseau_local']);
  assert.deepEqual(unresolvedAddresses({ hote: '192.168.65.254', reseauLocal: '192.168.0.2' }), []);
  const report = accessReport({ ...answered, unresolved: ['adresse_du_reseau_local'] });
  assert.deepEqual([report.verdict, report.motif], ['indéterminé', 'adresse non résolue']);
  assert.deepEqual(report.adresses_non_resolues, ['adresse_du_reseau_local']);
  const reached = accessReport({ ...answered, unresolved: ['adresse_de_l_hote'], results: [{ id: 'ollama:11434', issue: 'joint' }] });
  assert.equal(reached.verdict, 'échoué');
});

test('l’adresse d’un pont tenue par un conteneur porte le nom de ce conteneur', () => {
  const network = { IPAM: { Config: [{ Subnet: '172.30.0.0/16' }] }, Containers: { a: { Name: 'heimdall-relais-1', IPv4Address: '172.30.0.1/16' } } };
  assert.deepEqual(bridgeTarget('heimdall_clients', network), ['conteneur_heimdall-relais-1_sur_heimdall_clients', '172.30.0.1']);
  assert.deepEqual(bridgeTarget('heimdall_clients', { ...network, Containers: {} }), ['pont_de_heimdall_clients', '172.30.0.1']);
});

const passed = { verdict: 'réussi', passerelle_avec_jeton: 200 };
const failing = { verdict: 'échoué', adresses_atteintes: ['ollama:11434'] };

test('MOT-08 : la recette ne réussit que si l’application est tenue dehors et servie, et le moyen retiré détecté', () => {
  assert.equal(recipeVerdict(passed, failing), 'réussi');
  const unknown = { verdict: 'indéterminé', motif: 'moteur', sondes: [] };
  assert.equal(recipeVerdict({ ...passed, verdict: 'indéterminé' }, failing), 'indéterminé');
  assert.equal(recipeVerdict(unknown, unknown), 'indéterminé');
  assert.equal(recipeVerdict(passed, unknown), 'indéterminé');
  // A proven failure still wins over a missing part.
  assert.equal(recipeVerdict({ verdict: 'échoué' }, unknown), 'échoué');
  assert.equal(recipeVerdict(unknown, { verdict: 'réussi' }), 'échoué');
  assert.equal(recipeVerdict({ ...passed, passerelle_avec_jeton: 503 }, failing), 'échoué');
  assert.equal(recipeVerdict(passed, { verdict: 'réussi' }), 'échoué');
  assert.equal(recipeVerdict(passed, { verdict: 'échoué', demandes_au_journal: 1 }), 'échoué');
  assert.equal(recipeVerdict(passed, { verdict: 'échoué', adresses_atteintes: ['host.docker.internal:11434'] }), 'échoué');
});

test('MOT-08 : moteur arrêté, le contrôle est indéterminé, avec un relevé sans sonde', async () => {
  for (const found of [null, { State: { Running: false } }]) {
    const result = await checkAccess({ project: 'absent', find: () => found });
    assert.deepEqual(result, { verdict: 'indéterminé', motif: 'moteur', sondes: [] });
    assert.equal(exitCodeOf(result), 2);
  }
});

test('MOT-08 : le code de sortie du contrôle distingue réussite, échec et indéterminé', () => {
  assert.deepEqual(['réussi', 'échoué', 'indéterminé'].map((verdict) => exitCodeOf({ verdict })), [0, 1, 2]);
});

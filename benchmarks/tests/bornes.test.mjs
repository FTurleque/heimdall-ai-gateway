import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { test } from 'node:test';
import {
  CAUSES, causeOf, COMMON_BOUNDS, declaredTokens, describeTrial, engineReference, textOf, trialManifest, undetermined, unexpectedBounds, usageEnvironment,
} from '../src/bornes.mjs';
import { embeddedProfile } from '../src/pieges.mjs';

const usage = { alias: 'jarvis', usage: 'raisonnement', token: 'jeton-fictif-essai' };

test('un usage sans bornes ne déclare aucune clé de borne ni de plafond', () => {
  const variables = usageEnvironment({ ...usage, route: { modele: 'local:7b' } });
  assert.deepEqual(Object.keys(variables).filter((name) => /MAX_|CEILING/.test(name)), []);
  assert.equal(variables.HEIMDALL_CLIENTS_JARVIS_GENERATION_RAISONNEMENT_MODEL, 'local:7b');
});

test('un usage borné déclare ses bornes et leurs plafonds', () => {
  const variables = usageEnvironment({ ...usage, route: { manifeste: 'profil.yaml' }, bounds: { echeance_ms: 90_000, longueur: 8_000 } });
  assert.equal(variables.HEIMDALL_CLIENTS_JARVIS_GENERATION_RAISONNEMENT_PROFILE_MANIFEST, 'profil.yaml');
  assert.equal('HEIMDALL_CLIENTS_JARVIS_GENERATION_RAISONNEMENT_MODEL' in variables, false);
  for (const name of ['HEIMDALL_CLIENTS_JARVIS_GENERATION_RAISONNEMENT_MAX_TOTAL', 'HEIMDALL_GENERATION_MAX_TOTAL_CEILING']) assert.equal(variables[name], '90S');
  for (const name of ['HEIMDALL_CLIENTS_JARVIS_GENERATION_RAISONNEMENT_MAX_OUTPUT_LENGTH', 'HEIMDALL_GENERATION_MAX_OUTPUT_LENGTH_CEILING']) assert.equal(variables[name], '8000');
});

test('le manifeste d’essai garde le modèle et porte ses propres bornes en jetons', () => {
  const manifest = trialManifest({ modele: 'local:7b', statut: 'candidate', condense_declare: '012345678901' }, { contexte: 16_384, sortie: 1_536 });
  assert.match(manifest, /^ {2}model_name: "local:7b"$/m);
  assert.match(manifest, /^status: candidate$/m);
  assert.match(manifest, /^ {2}digest_prefix: "012345678901"$/m);
  assert.equal(manifest.includes('minimum_version'), false);
  assert.deepEqual(declaredTokens(manifest), { contexte: 16_384, sortie: 1_536 });
  assert.throws(() => declaredTokens('generation: {num_ctx: 8192}\n'), /sortie maximale/);
  assert.throws(() => declaredTokens('candidate_generation: {num_ctx: 1, num_predict: 1}\n'), /sortie maximale/);
});

test('le manifeste d’essai garde l’identité du profil publié, version minimale comprise', () => {
  const published = (runtime) => embeddedProfile(['id: publie', 'version: 0.1.0', 'status: stable', 'prompt_strategy: EMBEDDED',
    'runtime:', '  model_name: local:7b', ...runtime, ''].join('\n'));
  for (const runtime of [['  digest_prefix: 0123456789ab'], [`  full_digest: ${'a'.repeat(64)}`, '  minimum_version: 0.31.2'],
    ['  digest_prefix: 0123456789ab', '  minimum_version: 0.31.2-rc1']]) {
    const profile = published(runtime);
    assert.deepEqual(embeddedProfile(trialManifest(profile, { contexte: 16_384, sortie: 1_536 })), { ...profile, nom: 'essai@0' });
  }
});

test('un texte a la longueur demandée, sans blanc à ses bords', () => {
  for (const length of [1, 4_000, 7_999, 8_000, 8_001]) {
    const text = textOf(length);
    assert.equal([...text].length, length);
    assert.equal(text.trim(), text);
  }
});

test('la cause d’un refus se lit de la sortie que le moteur produit sans borne', () => {
  const long = { arret: 'stop', points_de_code: 4_001 };
  const cut = { arret: 'length', points_de_code: 4_000 };
  assert.equal(causeOf({ issue: 'OK' }, long, COMMON_BOUNDS), null);
  assert.equal(causeOf({ issue: 'TIMEOUT' }, long, COMMON_BOUNDS), CAUSES.DEADLINE);
  assert.equal(causeOf({ issue: 'BAD_RESPONSE' }, long, COMMON_BOUNDS), CAUSES.LENGTH);
  assert.equal(causeOf({ issue: 'CONTEXT_LIMIT' }, long, COMMON_BOUNDS), CAUSES.CONTEXT);
  assert.equal(causeOf({ issue: 'BAD_RESPONSE' }, { ...cut, points_de_code: 4_001 }, COMMON_BOUNDS), CAUSES.LENGTH);
  assert.equal(causeOf({ issue: 'BAD_RESPONSE' }, cut, COMMON_BOUNDS), CAUSES.TOKENS);
  for (const [issue, reference] of [['BAD_RESPONSE', { arret: 'stop', points_de_code: 10 }], ['BAD_RESPONSE', { arret: null, points_de_code: null }],
    ['BAD_RESPONSE', undefined], ['UNAVAILABLE', long]]) assert.equal(causeOf({ issue }, reference, COMMON_BOUNDS), CAUSES.UNKNOWN);
});

test('une série sans succès n’a ni durée ni longueur, et compte ses causes', () => {
  assert.deepEqual(describeTrial([{ issue: 'TIMEOUT', cause: CAUSES.DEADLINE, ms: 30_000, points_de_code: null }]), {
    demandes: 1, issues: { TIMEOUT: 1 }, causes: { [CAUSES.DEADLINE]: 1 }, servies: { ms: null, points_de_code: null },
  });
  const served = describeTrial([{ issue: 'OK', cause: null, ms: 5, points_de_code: 7 }, { issue: 'OK', cause: null, ms: 9, points_de_code: 3 }]);
  assert.deepEqual(served.servies, { ms: { min: 5, max: 9 }, points_de_code: { min: 3, max: 7 } });
  assert.deepEqual(served.causes, {});
});

test('la référence garde des nombres et un motif d’arrêt, jamais la sortie', async () => {
  const answers = [[200, { message: { content: ' abc\n' }, done_reason: 'length', prompt_eval_count: 9, eval_count: 20, eval_duration: 2e9 }], [500, { error: 'panne BALISE' }]];
  const bodies = [];
  const server = createServer(async (request, response) => {
    const chunks = [];
    for await (const chunk of request) chunks.push(chunk);
    bodies.push(JSON.parse(Buffer.concat(chunks).toString('utf8')));
    const [status, answer] = answers.shift();
    // A connection kept open would fail in its own way once the server is closed.
    response.writeHead(status, { 'content-type': 'application/json', connection: 'close' }).end(JSON.stringify(answer));
  });
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  const engine = `http://127.0.0.1:${server.address().port}`;
  try {
    const { ms, ...kept } = await engineReference(engine, { model: 'local:7b', text: 'Texte.', timeoutMs: 5_000 });
    assert.ok(ms >= 0);
    assert.deepEqual(kept, { statut: 200, arret: 'length', points_de_code: 3, jetons_demande: 9, jetons: 20, jetons_par_s: 10 });
    assert.deepEqual(bodies[0], { model: 'local:7b', stream: false, keep_alive: 300, messages: [{ role: 'user', content: 'Texte.' }] });
    const failed = await engineReference(engine, { model: 'local:7b', text: 'Texte.', timeoutMs: 5_000 });
    assert.equal(failed.statut, 500);
    assert.equal(JSON.stringify(failed).includes('BALISE'), false);
  } finally {
    await new Promise((resolve) => { server.close(resolve); });
  }
  assert.equal((await engineReference(engine, { model: 'local:7b', text: 'Texte.', timeoutMs: 5_000 })).erreur, 'ECONNREFUSED');
});

test('un essai impossible publie une raison fixe et un code, jamais le message', () => {
  const missing = join(import.meta.dirname, 'dossier-prive', 'absent.yaml');
  assert.throws(() => readFileSync(missing), (error) => {
    assert.ok(error.message.includes('dossier-prive'));
    assert.deepEqual(undetermined(error), { resultat: 'indéterminé', cause: 'essai interrompu', code: 'ENOENT' });
    return true;
  });
  assert.equal(undetermined(new Error('Modèle local:7b absent du poste')).cause, 'modèle absent du moteur');
  assert.equal(undetermined(new Error('Moins de 2 Gio de mémoire libre : arrêt')).cause, 'mémoire libre insuffisante');
  assert.equal(undetermined(new Error('http://127.0.0.1:1 ne devient pas prête (statut 503)')).cause, 'passerelle jamais prête');
});

test('la campagne simulée nomme chaque attente manquée', () => {
  const met = { cas: 'lente', attendu: 'OK', issue: 'OK', inferences: 1 };
  assert.deepEqual(unexpectedBounds({ series: { reglees: [met] }, voisine: { issue: 'BUSY' } }), []);
  assert.deepEqual(unexpectedBounds({ series: { reglees: [{ ...met, issue: 'TIMEOUT' }], communes: [] }, voisine: { issue: 'OK' } }),
    ['reglees_lente', 'communes_demandes', 'voisine_occupee']);
  assert.deepEqual(unexpectedBounds({ series: { reglees: [{ ...met, inferences: 2 }] }, voisine: { issue: 'BUSY' } }), ['reglees_lente']);
});

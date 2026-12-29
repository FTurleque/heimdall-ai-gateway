import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { after, before, test } from 'node:test';
import { attempt } from '../src/bornes.mjs';
import { repoDir } from '../src/config.mjs';
import { sha256 } from '../src/corpus.mjs';
import { requireModel } from '../src/engine.mjs';
import {
  accessOutcome, ask, askEngine, askForbidden, changeModels, CLIENTS, commonLoad, copiesOf, countsBetween, CYCLE, describeClients, describeLoad,
  firstAccess, forbiddenOf, late, loadedModels, loadSources, referenceProperties, requestOf, shareProfile, unexpectedReference,
} from '../src/reference.mjs';
import { createSimulator } from '../src/simulator.mjs';

const PROFILE = 'profil:0.1.3';
const simulator = createSimulator({ delayMs: 1, model: 'resume:latest', others: [{ name: 'vecteurs:latest' }, { name: PROFILE, instruction: 'Consigne.' }] });
let engine;
before(async () => { engine = await simulator.listen(); });
after(() => simulator.close());

test('chaque application n’ouvre que ses opérations', () => {
  assert.deepEqual(forbiddenOf('argos'), ['vectors']);
  assert.deepEqual(forbiddenOf('minos'), ['summary', 'generation']);
  assert.deepEqual(forbiddenOf('jarvis'), ['summary']);
});

const lines = referenceProperties({ manifest: String.raw`dossier\profil.yaml`, absent: 'absent.yaml', vectorModel: 'vecteurs:latest', version: '0.32.0' }).split('\n');

test('le fichier des clients donne un même profil à deux applications et n’admet que le statut experimental', () => {
  for (const line of [
    'heimdall.clients.minos.operations=vectors', 'heimdall.profiles.admitted-statuses=experimental',
    'heimdall.clients.argos.generation.question.profile-manifest=dossier/profil.yaml', 'heimdall.clients.jarvis.generation.question.profile-manifest=dossier/profil.yaml',
  ]) assert.ok(lines.includes(line), line);
  assert.equal(lines.some((line) => line.startsWith('heimdall.clients.minos.generation')), false);
  assert.ok(lines.filter((line) => line.includes('.token=')).every((line) => /=jeton-fictif-(\w+)-jeton-fictif-\1$/.test(line)));
  assert.equal(lines.some((line) => line.includes('equivalent-versions')), false);
});

test('le guide d’exploitation décrit les droits que le banc essaie', () => {
  const guide = readFileSync(join(repoDir, 'docs/etude/exploitation.md'), 'utf8');
  const section = guide.slice(guide.indexOf('### Clients du profil de référence'));
  for (const [client, operations] of Object.entries(CLIENTS)) assert.ok(section.includes(`heimdall.clients.${client}.operations=${operations.join(',')}\n`), client);
});

test('une demande ne nomme ni modèle ni profil', () => {
  for (const operation of ['summary', 'vectors', 'generation']) assert.equal(/model|profil/i.test(JSON.stringify(requestOf(operation).body)), false, operation);
});

test('le moteur simulé tient plusieurs modèles, chacun avec son condensé et son instruction', async () => {
  const { digest } = await requireModel(engine, PROFILE);
  assert.equal(digest, sha256(PROFILE));
  const describe = async (model) => (await (await fetch(`${engine}/api/show`, { method: 'POST', body: JSON.stringify({ model }) })).json()).system;
  assert.equal(await describe(PROFILE), 'Consigne.');
  assert.equal(await describe('resume:latest'), undefined);
  assert.deepEqual(await copiesOf(engine, { modele: PROFILE, condense: digest }), { exemplaires: [PROFILE], autres_versions: 0 });
  assert.deepEqual(await copiesOf(engine, { modele: PROFILE, condense: digest.slice(0, 12) }), { exemplaires: [PROFILE], autres_versions: 0 });
  for (const condense of ['', digest[0], digest.slice(0, 11), digest.slice(0, 12).toUpperCase(), 'xy'.repeat(6), 'f'.repeat(64)]) {
    assert.deepEqual(await copiesOf(engine, { modele: PROFILE, condense }), { exemplaires: [], autres_versions: 1 }, `« ${condense} »`);
  }
});

test('un modèle, un condensé ou un manifeste absent donne un résultat indéterminé, sans appel de téléchargement', async () => {
  const absent = await attempt(() => requireModel(engine, 'autre:latest'));
  assert.deepEqual([absent.resultat, absent.cause], ['indéterminé', 'modèle absent du moteur']);
  assert.equal((await attempt(() => requireModel(engine, PROFILE, 'f'.repeat(64)))).cause, 'autre condensé que celui du manifeste');
  assert.equal((await attempt(() => { throw new Error('Manifeste absent'); })).cause, 'manifeste absent');
  for (const script of ['h33.mjs', 'src/reference.mjs']) {
    const code = readFileSync(join(repoDir, 'benchmarks', script), 'utf8');
    assert.equal(/\/api\/pull|'pull'(?!, 'never')/.test(code.replaceAll("'--pull', 'never'", '')), false, script);
  }
});

test('un refus compte les inférences faites pendant les demandes', async () => {
  let calls = 0;
  const { demandes, inferences } = await askForbidden('http://127.0.0.1:1', () => { calls += 1; return calls; });
  assert.equal(demandes.length, 4);
  assert.equal(inferences, 1);
  assert.ok(demandes.every(({ statut, issue }) => statut === null && typeof issue === 'string'));
});

const served = (over) => ({ client: 'argos', operation: 'summary', issue: 'OK', statut: 200, attente_ms: 10, moteur_ms: 100, ms: 120, ...over });

test('une charge se résume par application, et une durée absente reste absente', () => {
  const { par_client: clients, par_operation: operations } = describeClients([
    served(), served({ attente_ms: 30 }), served({ issue: 'BUSY', statut: 429, attente_ms: null, moteur_ms: null, ms: 10_000 }),
    served({ client: 'minos', operation: 'vectors', issue: 'TIMEOUT', statut: 504, attente_ms: null, moteur_ms: null, ms: 30_000 }),
  ]);
  assert.deepEqual([clients.argos.demandes, clients.argos.servies, clients.argos.refus, clients.argos.attente_ms.max], [3, 2, { BUSY: 1 }, 30]);
  assert.deepEqual([clients.minos.servies, clients.minos.refus, clients.minos.attente_ms.p50, clients.minos.duree_des_refus_ms.max], [0, { TIMEOUT: 1 }, null, 30_000]);
  assert.deepEqual(Object.keys(operations), ['argos summary', 'minos vectors']);
  assert.equal(describeLoad([]).attente_ms.max, null);
});

test('la charge commune lance chaque boucle, même sans passerelle', async () => {
  const sources = loadSources({ article: 'a', batch: ['a', 'b'] });
  assert.deepEqual([...new Set(sources.map(({ client }) => client))].sort(), Object.keys(CLIENTS).sort());
  const results = await commonLoad('http://127.0.0.1:1', sources, { durationMs: 1, pauseMs: 0 });
  assert.deepEqual([...new Set(results.map(({ client }) => client))].sort(), Object.keys(CLIENTS).sort());
});

test('les compteurs se lisent entre deux relevés, sans ceux de l’exploitant', () => {
  assert.deepEqual(countsBetween({ 'argos summary OK': 2, 'vigie metrics OK': 1 }, { 'argos summary OK': 5, 'minos vectors BUSY': 1, 'vigie metrics OK': 2, 'jarvis vectors OK': 0 }), {
    'argos summary OK': 3, 'minos vectors BUSY': 1,
  });
});

test('le cycle passe une fois par chaque changement de modèle', () => {
  const pairs = CYCLE.slice(1).map((operation, index) => `${CYCLE[index]} ${operation}`);
  assert.equal(new Set(pairs).size, 6);
  assert.ok(CYCLE.slice(1).every((operation, index) => operation !== CYCLE[index]));
});

test('un changement de modèle donne la durée à froid, à chaud, la mémoire et l’échéance dépassée', async () => {
  const names = { summary: 'resume:latest', vectors: 'vecteurs:latest', generation: 'pas-charge:0' };
  const durations = [31_000, 20, 30, 25];
  const steps = await changeModels(async () => ({ issue: 'OK', ms: durations.shift() }), { engine, names, cycle: ['generation', 'vectors'], observe: async () => ({ sonde: 200 }) });
  assert.deepEqual(steps.map(({ de, vers, modele_deja_charge: held, echeance_depassee: over, sonde }) => ({ de, vers, held, over, sonde })), [
    { de: null, vers: 'generation', held: false, over: true, sonde: 200 }, { de: 'generation', vers: 'vectors', held: true, over: false, sonde: 200 },
  ]);
  assert.equal(steps[0].en_memoire[0].memoire_mio, null);
});

test('un appel direct donne la durée que le moteur déclare pour le chargement', async () => {
  for (const operation of ['summary', 'vectors', 'generation']) {
    const { issue, ms, chargement_ms: load } = await askEngine(engine, { model: PROFILE, operation, context: 8192 });
    assert.deepEqual([issue, load, ms >= 0], ['OK', 0, true]);
  }
  await assert.rejects(askEngine(`${engine}/inconnu`, { model: PROFILE, operation: 'summary' }), /statut 404/);
  assert.equal((await loadedModels(engine)).length, 3);
});

test('l’échéance est dépassée par la durée ou par le refus de la passerelle', () => {
  assert.deepEqual([{ issue: 'OK', ms: 30_000 }, { issue: 'OK', ms: 30_001 }, { issue: 'TIMEOUT', ms: 29_990 }].map(late), [false, true, true]);
});

test('le premier accès s’arrête à la première réponse, ou après le nombre d’essais', async () => {
  const issues = ['TIMEOUT', 'OK', 'OK'];
  const access = await firstAccess(async () => ({ issue: issues.shift(), ms: 1 }));
  assert.deepEqual([access.essais.length, access.servie, access.echeance_depassee], [2, true, true]);
  const never = await firstAccess(async () => ({ issue: 'TIMEOUT', ms: 1 }), { attempts: 3 });
  assert.deepEqual([never.essais.length, never.servie], [3, false]);
});

test('un accès depuis un conteneur est réussi, refusé ou indéterminé', () => {
  assert.equal(accessOutcome({ statut: 200, ms: 5 }).issue, 'réussie');
  assert.equal(accessOutcome({ statut: 401, ms: 5 }).issue, 'refusée');
  assert.equal(accessOutcome({ statut: null, erreur: 'ECONNREFUSED', ms: 5 }).issue, 'refusée');
  assert.equal(accessOutcome({ statut: null, erreur: 'TimeoutError', ms: 5 }).issue, 'indéterminée');
  assert.deepEqual(accessOutcome({ statut: null, erreur: 'docker: message avec un chemin' }), { issue: 'indéterminée', statut: null, cause: 'conteneur non exécuté' });
});

/** Stand-in for the gateway: it serves every request of a declared token, except the usage of an absent profile. */
async function withStandIn(run) {
  const seen = [];
  const server = createServer(async (request, response) => {
    const chunks = [];
    for await (const chunk of request) chunks.push(chunk);
    const { usage } = JSON.parse(Buffer.concat(chunks).toString('utf8'));
    seen.push(`${request.headers.authorization} ${request.url}`);
    const status = usage === 'absent' ? 503 : 200;
    response.writeHead(status, { 'content-type': 'application/json', ...(usage === 'question' ? { 'heimdall-profile': 'essai@0' } : {}), 'server-timing': 'queue;dur=2.4, engine;dur=30.2' });
    response.end(JSON.stringify(status === 200 ? { text: 'sortie à ne pas garder' } : { code: 'UNAVAILABLE' }));
  });
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  try {
    return await run(`http://127.0.0.1:${server.address().port}`, seen);
  } finally {
    await new Promise((resolve) => { server.close(resolve); server.closeAllConnections(); });
  }
}

test('une réponse gardée porte l’issue, le profil et les durées, jamais la sortie', () => withStandIn(async (url, seen) => {
  const { ms, ...kept } = await ask(url, { client: 'jarvis', operation: 'generation' });
  assert.deepEqual(kept, { client: 'jarvis', operation: 'generation', issue: 'OK', statut: 200, profil: 'essai@0', attente_ms: 2, moteur_ms: 30 });
  assert.ok(ms >= 0);
  assert.deepEqual(seen, ['Bearer jeton-fictif-jarvis-jeton-fictif-jarvis /v1/generations']);
}));

test('deux applications demandent le même profil, avant puis après son chargement', () => withStandIn(async (url, seen) => {
  let loadedAfter;
  const shared = await shareProfile(url, engine, { modele: PROFILE, condense: sha256(PROFILE) }, async () => { loadedAfter = seen.length; });
  assert.equal(loadedAfter, 2);
  assert.deepEqual(shared.ensemble.map(({ client, profil }) => [client, profil]), [['argos', 'essai@0'], ['jarvis', 'essai@0']]);
  assert.deepEqual([shared.absent.issue, shared.absent.statut, shared.liste.exemplaires.length], ['UNAVAILABLE', 503, 1]);
  assert.ok(shared.apres.every(({ issue }) => issue === 'OK'));
}));

const conforming = () => {
  const answer = (client, operation, over = {}) => served({ client, operation, profil: operation === 'generation' ? 'essai@0' : null, ...over });
  const load = { demandes: 2, servies: 1 };
  return {
    refus: { demandes: Object.keys(CLIENTS).map((client) => answer(client, 'summary', { issue: 'FORBIDDEN', statut: 403 })), inferences: 0 },
    permises: Object.entries(CLIENTS).flatMap(([client, operations]) => operations.map((operation) => answer(client, operation))),
    partage: {
      ensemble: [answer('argos', 'generation'), answer('jarvis', 'generation')], liste: { exemplaires: [PROFILE], autres_versions: 0 },
      absent: answer('jarvis', 'generation', { issue: 'UNAVAILABLE', statut: 503 }), apres: [answer('minos', 'vectors')],
    },
    charge: { par_client: { argos: load, minos: { ...load }, jarvis: load }, ecarts_avec_les_compteurs: [] },
  };
};

test('chaque écart du profil de référence est nommé', () => {
  const gaps = (change, options = {}) => {
    const result = conforming();
    change(result);
    return unexpectedReference(result, { profil: 'essai@0', modele: PROFILE, ...options });
  };
  assert.deepEqual(gaps(() => {}, { servis: true }), []);
  assert.deepEqual(gaps(({ refus }) => { refus.inferences = 1; }), ['refus_sans_inference']);
  assert.deepEqual(gaps(({ refus }) => { refus.demandes.pop(); }), ['refus_hors_droits']);
  assert.deepEqual(gaps(({ permises }) => { permises[0].issue = 'TIMEOUT'; }), ['operations_permises']);
  assert.deepEqual(gaps(({ partage }) => { partage.ensemble[1].profil = 'autre@0'; }), ['profil_partage']);
  assert.deepEqual(gaps(({ partage }) => { partage.liste.exemplaires.push('copie:0'); }), ['un_seul_exemplaire']);
  assert.deepEqual(gaps(({ partage }) => { partage.absent.statut = 200; }), ['profil_absent']);
  assert.deepEqual(gaps(({ partage }) => { partage.apres[0].issue = 'UNAVAILABLE'; }), ['autres_servis']);
  assert.deepEqual(gaps(({ charge }) => { charge.par_client.minos.servies = 0; }), []);
  assert.deepEqual(gaps(({ charge }) => { charge.par_client.minos.servies = 0; }, { servis: true }), ['charge_des_trois_clients']);
  assert.deepEqual(gaps(({ charge }) => { charge.ecarts_avec_les_compteurs.push({}); }), ['compteurs_de_la_passerelle']);
});

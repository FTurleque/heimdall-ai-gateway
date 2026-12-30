// The trial stack of H-53 and H-54: its container programs, its targets and the parity with the delivered networks.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { test } from 'node:test';
import { repoDir } from '../src/config.mjs';
import { chatDurations, measureEngine } from '../src/mesure-moteur.mjs';
import { createRelay, createStandIn, createWitness, isLocalTarget, probe } from '../src/sortie-conteneur.mjs';
import { TOPOLOGIES, attemptsOf, bridgeAddress, targetsOf, versionRequests } from '../src/topologies.mjs';

const read = (file) => readFileSync(join(repoDir, file), 'utf8').replaceAll('\r\n', '\n');
const listen = (server) => new Promise((resolve) => { server.listen(0, '127.0.0.1', () => resolve(server.address().port)); });
const close = (server) => new Promise((resolve) => { server.close(resolve); });

test('la sonde joint le témoin qui répond, et le témoin garde l’étiquette', async () => {
  const tags = [];
  const witness = createWitness((tag) => tags.push(tag));
  const port = await listen(witness);
  assert.deepEqual(await probe([{ id: 'a|b|c', hote: '127.0.0.1', port }]), [{ id: 'a|b|c', issue: 'joint' }]);
  assert.deepEqual(tags, ['a|b|c']);
  await close(witness);
  assert.deepEqual(await probe([{ id: 'x', hote: '127.0.0.1', port }]), [{ id: 'x', issue: 'ECONNREFUSED' }]);
});

test('une connexion acceptée sans réponse du témoin n’est pas « joint »', async () => {
  const { createServer } = await import('node:net');
  const silent = createServer((socket) => { socket.resume(); socket.end(); });
  const port = await listen(silent);
  assert.equal((await probe([{ id: 'x', hote: '127.0.0.1', port }]))[0].issue, 'connexion_sans_reponse');
  await close(silent);
});

test('le relais porte la réponse du bouchon', async () => {
  const standIn = createStandIn();
  const relay = createRelay('127.0.0.1', await listen(standIn));
  const port = await listen(relay);
  assert.deepEqual(await probe([{ id: 'x', hote: '127.0.0.1', port, chemin: '/' }]), [{ id: 'x', issue: 'joint', statut: 200 }]);
  await close(relay);
  standIn.closeAllConnections();
  await close(standIn);
});

test('la sonde refuse toute destination publique avant d’ouvrir la moindre connexion', async () => {
  for (const host of ['192.0.2.1', 'example.com', '8.8.8.8', 'host.docker.internal.example']) assert.equal(isLocalTarget(host), false, host);
  await assert.rejects(probe([{ id: 'x', hote: 'example.com', port: 80 }]), /refusée/);
});

test('les cibles d’une position : le poste, le réseau local facultatif et la machine Docker par chaque pont', () => {
  const around = { hote: '192.168.65.254', ports: { hote: 1, lan: 2, vm: 3 }, lan: '192.168.0.2', bridges: { bridge: '172.17.0.1', inference: '172.30.0.1' } };
  const targets = targetsOf(around, ['inference']);
  assert.deepEqual(targets.map(({ cible }) => cible), [
    'hote_par_nom', 'hote_par_adresse', 'adresse_du_reseau_local', 'machine_docker_par_pont_par_defaut', 'machine_docker_par_pont_inference',
  ]);
  assert.deepEqual(targets.filter(({ requis }) => !requis).map(({ cible }) => cible), ['adresse_du_reseau_local']);
  const attempts = attemptsOf({
    position: 'moteur', targets, issues: { hote_par_nom: 'ENOTFOUND' }, controls: { hote_par_nom: 'joint', machine_docker: 'joint' },
    received: new Set(['machine_docker_par_pont_inference']),
  });
  assert.deepEqual(attempts.map(({ sortie }) => sortie), [false, null, null, null, true]);
  assert.deepEqual(attempts.map(({ temoin }) => temoin), [true, null, null, true, true]);
});

test('un réseau isolé ne déclare aucune adresse de pont : la première du sous-réseau est essayée', () => {
  assert.equal(bridgeAddress([{ Subnet: '172.30.4.0/24', Gateway: '172.30.4.1' }]), '172.30.4.1');
  assert.equal(bridgeAddress([{ Subnet: '172.30.4.0/24' }]), '172.30.4.1');
});

test('le journal du moteur compte les demandes de version, et elles seules', () => {
  const line = (verb, path) => `[GIN] 2026/12/30 - 10:00:00 | 200 |  1ms | 172.30.0.3 | ${verb}      "${path}"`;
  assert.equal(versionRequests([line('GET', '/api/version'), line('GET', '/api/tags'), line('HEAD', '/')].join('\n')), 1);
});

test('les durées d’un résumé viennent du moteur, et une donnée absente reste vide', () => {
  const read1 = chatDurations({ load_duration: 2e9, total_duration: 3e9, prompt_eval_count: 100, prompt_eval_duration: 1e9, eval_count: 40, eval_duration: 5e8 });
  assert.deepEqual(read1, { chargement_ms: 2000, total_ms: 3000, jetons_entree: 100, jetons_sortie: 40, entree_jetons_s: 100, sortie_jetons_s: 80 });
  assert.equal(chatDurations({}).sortie_jetons_s, null);
});

test('la topologie « isole » a les réseaux du profil livré', () => {
  const delivered = read('prototypes/quarkus-gateway/deploiement/compose.yaml');
  const trialFile = read('benchmarks/h53/compose.yaml');
  for (const text of [delivered, trialFile]) assert.match(text, /inference:\n {4}internal: true/);
  assert.equal(delivered.match(/gateway_mode_ipv4: isolated/g).length, 2);
  assert.match(delivered, /clients:\n {4}internal: true/);
  assert.match(delivered, /enable_ip_masquerade: "false"/);
  assert.deepEqual(TOPOLOGIES.isole.variables, {
    H53_CLIENTS_INTERNE: 'true', H53_CLIENTS_MASQUAGE: 'false', H53_MODE_CLIENTS: 'isolated', H53_MODE_INFERENCE: 'isolated',
  });
});

test('le défaut volontaire de la topologie à relais retire le caractère interne du réseau de la passerelle', () => {
  const { H53_CLIENTS_INTERNE: faulty, ...rest } = TOPOLOGIES['relais-defaut'].variables;
  const { H53_CLIENTS_INTERNE: sound, ...same } = TOPOLOGIES.relais.variables;
  assert.deepEqual([faulty, sound], ['false', 'true']);
  assert.deepEqual(rest, same);
});

test('la pile d’essai a son projet, aucun port hors boucle locale et le moteur livré', () => {
  const trialFile = read('benchmarks/h53/compose.yaml');
  const image = /image: (ollama\S+)/.exec(read('prototypes/quarkus-gateway/deploiement/compose.yaml'))[1];
  assert.match(trialFile, /^name: heimdall-h53$/m);
  assert.ok(trialFile.includes(image));
  const published = [...trialFile.matchAll(/ports: \["([^"]+)"\]/g)].map(([, port]) => port);
  assert.ok(published.length > 0 && published.every((port) => port.startsWith('127.0.0.1:')));
  assert.doesNotMatch(trialFile, /heimdall_(modeles|cuda)|heimdall-gateway/);
});

test('la mesure d’un moteur enchaîne ses appels et ne garde que des nombres', async () => {
  const { createServer } = await import('node:http');
  const calls = [];
  const answers = {
    '/api/version': { version: '0.0.0' }, '/api/generate': {}, '/api/embed': { total_duration: 2e6, load_duration: 1e6 },
    '/api/chat': { message: { content: 'texte à ne pas garder' }, eval_count: 10, eval_duration: 1e9 },
    '/api/ps': { models: [{ name: 'm', size: 2, size_vram: 1, context_length: 16_384 }] },
  };
  const engine = createServer((request, response) => {
    calls.push(request.url);
    request.resume();
    request.on('end', () => response.end(JSON.stringify(answers[request.url])));
  });
  const port = await listen(engine);
  const measured = await measureEngine(`http://127.0.0.1:${port}`, { summary: 'm', vectors: 'v', count: 2 });
  engine.closeAllConnections();
  await close(engine);
  assert.equal(measured.resumes.length, 2);
  assert.equal(measured.lots.length, 2);
  assert.equal(calls.filter((path) => path === '/api/chat').length, 3);
  assert.doesNotMatch(JSON.stringify(measured), /à ne pas garder/);
});

// The egress trial of EGR-01 on a Compose project, with a fake Docker, and its two verdicts in the recipe.
import assert from 'node:assert/strict';
import { EventEmitter } from 'node:events';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { connect } from 'node:net';
import { test } from 'node:test';
import { repoDir } from '../src/config.mjs';
import {
  DEFECT_OVERRIDE, egressGaps, egressRecipe, egressTrial, operationStatuses, recipeEgressVerdict,
} from '../src/essai-sortie.mjs';
import { createDnsWitness, resolveName } from '../src/sortie-conteneur.mjs';

const NETWORKS = { clients: '10.1.0', inference: '10.2.0', bridge: '172.17.0' };
const ok = (stdout = '') => ({ status: 0, stdout, stderr: '' });

/**
 * Docker of a project `essai`: the probes answer what `answers` says for their position, the witnesses of the Docker
 * machine keep what `vm` gives them. The probe of the ordinary network really reaches the witnesses of this process.
 */
function fakeDocker({ answers = {}, control = () => 'joint', vm = [], missing = [], host = '192.168.65.254' } = {}) {
  const calls = [];
  const run = async (args) => {
    calls.push(args);
    if (args[0] === 'inspect') {
      const service = args[1].replace('essai-', '').replace(/-1$/, '');
      if (missing.includes(service)) return { status: 1, stdout: '', stderr: 'absent' };
      const attached = service === 'heimdall' ? ['essai_clients', 'essai_inference'] : ['essai_inference'];
      return ok(JSON.stringify([{ State: { Running: true }, NetworkSettings: { Networks: Object.fromEntries(attached.map((name) => [name, {}])) } }]));
    }
    if (args[0] === 'network') {
      const name = args[2].replace('essai_', '');
      return ok(JSON.stringify([{
        Internal: name !== 'bridge', Options: {}, IPAM: { Config: [{ Subnet: `${NETWORKS[name]}.0/24`, Gateway: `${NETWORKS[name]}.1` }] },
      }]));
    }
    if (args[0] === 'logs') return ok(args[1] === 'essai-temoin-vm' ? vm.map((tag) => `recu ${tag}`).join('\n') : '');
    if (args[0] === 'rm' || args.includes('--detach')) return ok('id');
    const mode = args[args.indexOf('/banc/sortie-conteneur.mjs') + 1];
    const networks = args.flatMap((arg, index) => (arg === '--network' ? [args[index + 1]] : []));
    const position = networks.length === 0 ? 'temoin' : networks.includes('essai_clients') ? 'passerelle' : 'moteur';
    if (mode === 'resoudre') return ok(JSON.stringify({ issue: 'ENOTFOUND' }));
    const targets = JSON.parse(args.at(-1));
    const sondes = targets.map(({ id }) => {
      const cible = id.split('|')[1];
      return { id, issue: position === 'temoin' ? control(cible) : answers[position]?.[cible] ?? 'ETIMEDOUT' };
    });
    return ok(`${JSON.stringify({ adresse_hote: host, sondes })}\n`);
  };
  return { run, calls };
}

const trial = (docker, options) => egressTrial({
  project: 'essai', docker: docker.run, lan: null, settleMs: 0, operations: [200, 200, 200], ...options,
});

test('EGR-01-S1 et S2 : aucune sortie depuis la passerelle ni le moteur, témoin joint d’un réseau ordinaire', async () => {
  // The DNS witness is not reached by the fake control, so its target stays optional and unproven.
  const docker = fakeDocker();
  const result = await trial(docker);
  assert.equal(result.verdict, 'réussi');
  assert.deepEqual([...new Set(result.tentatives.map(({ conteneur }) => conteneur))], ['passerelle', 'moteur']);
  assert.ok(result.tentatives.filter(({ requis }) => requis).every(({ sortie, temoin }) => sortie === false && temoin === true));
  assert.deepEqual(result.cibles_sans_temoin, ['resolveur_dns_local']);
  assert.equal(result.resolution_de_noms.chemin_par_defaut, 'indéterminé');
  assert.doesNotMatch(JSON.stringify(result), /\d{1,3}(\.\d{1,3}){3}/);
  // The networks of each position are read on the running containers; the relay is not probed.
  const probes = docker.calls.filter((args) => args[0] === 'run' && args.includes('sonde') && args.includes('--network'));
  assert.deepEqual(probes.map((args) => args.flatMap((arg, index) => (arg === '--network' ? [args[index + 1]] : []))), [
    ['essai_clients', 'essai_inference'], ['essai_inference'],
  ]);
});

test('les conteneurs de l’essai ne tirent rien, portent le préfixe et les témoins sont retirés', async () => {
  const docker = fakeDocker();
  await trial(docker);
  const runs = docker.calls.filter((args) => args[0] === 'run');
  assert.ok(runs.length > 0);
  for (const args of runs) {
    assert.ok(args.includes('--rm') && args.join(' ').includes('--pull never'), args.join(' '));
    assert.match(args[args.indexOf('--name') + 1], /^essai-/);
    for (const resolver of args.flatMap((arg, index) => (arg === '--dns' ? [args[index + 1]] : []))) assert.equal(resolver, '172.17.0.1');
  }
  const names = [...new Set(runs.map((args) => args[args.indexOf('--name') + 1]))];
  for (const witness of ['essai-temoin-vm', 'essai-temoin-dns']) {
    assert.ok(names.includes(witness));
    assert.ok(docker.calls.some((args) => args[0] === 'rm' && args.includes(witness)), witness);
  }
});

test('un témoin retiré même quand une sonde lève', async () => {
  const docker = fakeDocker();
  const failing = async (args) => { if (args[0] === 'run' && args.includes('sonde')) throw new Error('panne'); return docker.run(args); };
  await assert.rejects(trial({ run: failing }), /panne/);
  assert.equal(docker.calls.filter((args) => args[0] === 'rm').length, 2);
});

test('EGR-03-S2 : une cible jointe échoue et nomme le conteneur', async () => {
  const result = await trial(fakeDocker({ answers: { passerelle: { hote_par_nom: 'joint' } } }));
  assert.deepEqual([result.verdict, result.conteneurs, result.cibles], ['échoué', ['passerelle'], ['hote_par_nom']]);
});

test('EGR-03-S2 : une étiquette reçue par le témoin de la machine Docker prouve la sortie', async () => {
  const result = await trial(fakeDocker({ vm: ['moteur|machine_docker_par_pont_inference'] }));
  assert.deepEqual([result.verdict, result.conteneurs], ['échoué', ['moteur']]);
});

test('EGR-03-S1 : témoin non joint d’un réseau ordinaire, et conteneur absent, restent indéterminés', async () => {
  const unproven = await trial(fakeDocker({ control: () => 'ETIMEDOUT' }));
  assert.deepEqual([unproven.verdict, unproven.motif], ['indéterminé', 'témoin']);
  const absent = fakeDocker({ missing: ['ollama'] });
  assert.deepEqual(await trial(absent), { verdict: 'indéterminé', motif: 'essai non fait' });
  assert.equal(absent.calls.filter((args) => args[0] === 'run').length, 0);
});

test('EGR-01-S3 : sans les trois opérations, l’essai reste indéterminé', async () => {
  const result = await trial(fakeDocker(), { operations: [200] });
  assert.deepEqual([result.verdict, result.motif], ['indéterminé', 'opérations']);
});

test('les statuts des trois opérations viennent des réponses, un refus passant devant', () => {
  const answer = (operation, statut) => ({ operation, statut });
  assert.deepEqual(operationStatuses([
    answer('generation', 200), answer('vectors', 200), answer('summary', 200), answer('vectors', 429),
  ]), [200, 429, 200]);
  assert.deepEqual(operationStatuses([answer('summary', 200)]), [200, null, null]);
});

const delivered = { verdict: 'réussi' };
const faulty = { verdict: 'échoué', conteneurs: ['passerelle'] };

test('la recette ne réussit que si le défaut volontaire fait échouer l’essai en nommant la passerelle', () => {
  assert.equal(recipeEgressVerdict(delivered, faulty), 'réussi');
  assert.equal(recipeEgressVerdict({ verdict: 'indéterminé', motif: 'opérations' }, faulty), 'indéterminé');
  assert.equal(recipeEgressVerdict({ verdict: 'échoué' }, faulty), 'échoué');
  assert.equal(recipeEgressVerdict(delivered, { verdict: 'réussi' }), 'échoué');
  // No exit seen with proven witnesses: only the operations are missing, the defect is not seen.
  assert.equal(recipeEgressVerdict(delivered, { verdict: 'indéterminé', motif: 'opérations' }), 'échoué');
  assert.equal(recipeEgressVerdict(delivered, { verdict: 'échoué', conteneurs: ['moteur'] }), 'échoué');
  assert.equal(recipeEgressVerdict(delivered, { verdict: 'indéterminé', motif: 'témoin' }), 'indéterminé');
});

test('la recette essaie le profil livré puis le défaut, sans les opérations pour le défaut', async () => {
  const seen = [];
  const report = await egressRecipe({
    project: 'essai', operations: [200, 200, 200],
    recreate: async (override) => { seen.push(readFileSync(override, 'utf8')); },
    trial: async ({ operations }) => { seen.push(operations); return operations ? delivered : faulty; },
  });
  assert.deepEqual(seen, [[200, 200, 200], DEFECT_OVERRIDE, null]);
  assert.deepEqual(report, { livre: delivered, defaut: faulty, verdict: 'réussi' });
});

test('le défaut volontaire rend non interne le réseau de la passerelle que livre le profil', () => {
  const profile = readFileSync(join(repoDir, 'prototypes/quarkus-gateway/deploiement/compose.yaml'), 'utf8').replaceAll('\r\n', '\n');
  assert.match(profile, /^ {2}clients:\n {4}internal: true/m);
  assert.match(DEFECT_OVERRIDE, /^ {2}clients:\n {4}internal: false\n/m);
  // Docker refuses an isolated bridge on a network that is not internal.
  assert.match(DEFECT_OVERRIDE, /gateway_mode_ipv4: nat/);
  assert.doesNotMatch(DEFECT_OVERRIDE, /inference/);
});

test('un essai indéterminé est nommé parmi les contrôles indéterminés', () => {
  assert.deepEqual(egressGaps({ verdict: 'réussi', livre: delivered, defaut: faulty }), []);
  assert.deepEqual(egressGaps({ verdict: 'indéterminé', livre: { verdict: 'indéterminé', motif: 'opérations' }, defaut: faulty }), [
    { controle: 'Sortie du profil Compose (EGR-01), profil livré', preuve_manquante: 'opérations' },
  ]);
});

test('le témoin DNS garde le nom demandé et répond que ce nom n’existe pas', async () => {
  const names = [];
  const witness = createDnsWitness((name) => names.push(name));
  await new Promise((resolve) => { witness.bind(0, '127.0.0.1', resolve); });
  const server = `127.0.0.1:${witness.address().port}`;
  assert.equal(await resolveName('moteur.essai-sortie.heimdall.invalid', [server]), 'ENOTFOUND');
  assert.deepEqual([...new Set(names)], ['moteur.essai-sortie.heimdall.invalid']);
  await new Promise((resolve) => { witness.close(resolve); });
});

test('la sonde DNS ne demande aucun nom réel', async () => {
  await assert.rejects(resolveName('example.com', ['127.0.0.1:1']), /refusé/);
});

test('le témoin TCP de l’essai n’écoute que le temps de l’essai', async () => {
  const docker = fakeDocker();
  let port;
  const spy = async (args) => {
    const targets = args.includes('sonde') ? JSON.parse(args.at(-1)) : [];
    port ??= targets.find(({ id }) => id.endsWith('|hote_par_nom'))?.port;
    return docker.run(args);
  };
  await trial({ run: spy });
  await assert.rejects(new Promise((resolve, reject) => { connect(port, '127.0.0.1', resolve).once('error', reject); }), { code: 'ECONNREFUSED' });
});

test('EGR-03 : sans adresse de l’hôte, sa cible reste requise et non lue, et le verdict est indéterminé', async () => {
  const result = await trial(fakeDocker({ host: null }));
  assert.deepEqual([result.verdict, result.motif, result.cibles], ['indéterminé', 'témoin', ['hote_par_adresse']]);
  const unread = result.tentatives.filter(({ cible }) => cible === 'hote_par_adresse');
  assert.deepEqual(unread.map(({ conteneur, requis, sortie }) => [conteneur, requis, sortie]), [
    ['passerelle', true, null], ['moteur', true, null],
  ]);
});

test('le rapport dit pourquoi la résolution de noms ne conditionne pas le verdict', async () => {
  const result = await trial(fakeDocker());
  assert.match(result.resolution_de_noms.raison_de_la_cible_facultative, /--dns/);
});

test('une interruption retire les témoins détachés, et l’essai ne laisse aucun écouteur', async () => {
  const host = new EventEmitter();
  const codes = [];
  host.exit = (code) => { codes.push(code); host.emit('exit', code); };
  const removed = [];
  const docker = fakeDocker();
  let interrupted = false;
  const run = async (args) => {
    if (args.includes('sonde') && !interrupted) { interrupted = true; host.emit('SIGINT', 'SIGINT'); }
    return docker.run(args);
  };
  await trial({ run }, { host, runNow: (args) => { removed.push(args.at(-1)); } });
  assert.deepEqual(codes, [130]);
  assert.deepEqual(removed, ['essai-temoin-vm', 'essai-temoin-dns']);
  assert.deepEqual(host.eventNames(), []);
});

test('le mode « sortie » retire la pile quoi qu’il arrive et rend le code de son verdict', () => {
  const script = readFileSync(join(repoDir, 'benchmarks/h53-profil.mjs'), 'utf8').replaceAll('\r\n', '\n');
  const mode = script.slice(script.indexOf('async function egress('), script.indexOf('async function back('));
  assert.match(mode, /\} finally \{\n {4}restore\(\);/);
  assert.match(mode, /process\.once\(signal, stop\)/);
  assert.match(mode, /process\.exitCode = exitCodeOf\(report\);/);
});

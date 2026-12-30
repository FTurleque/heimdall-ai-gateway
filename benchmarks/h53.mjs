// Study of H-53 (engine out of reach of the applications) and H-54 (no egress of the Compose profile), on a stack of its own,
// project `heimdall-h53`, removed with its volumes at the end, even after an error. Nothing is pulled and nothing is built.
//
//   node benchmarks/h53.mjs sondes   network probes on every topology, without GPU
//   node benchmarks/h53.mjs gpu      engine of the Compose stack against the native one, on a free GPU
//
// Every target is on this workstation: its loopback, the Docker machine, or its address on the local network.
// The reports hold outcomes, counters, durations and versions: no address, no token and no text.
import { execFile, spawn } from 'node:child_process';
import { existsSync, mkdirSync } from 'node:fs';
import { createServer } from 'node:net';
import { homedir, networkInterfaces } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { promisify } from 'node:util';
import { nvidiaSmi, parameters, repoDir, workDir } from './src/config.mjs';
import { installedDocker } from './src/docker.mjs';
import { withEngine } from './src/engine.mjs';
import { measureEngine } from './src/mesure-moteur.mjs';
import { portOpen, resolveExecutable } from './src/processes.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import { createWitness } from './src/sortie-conteneur.mjs';
import { egressVerdict } from './src/sortie.mjs';
import { writeAtomically } from './src/store.mjs';
import {
  POSITIONS, TOPOLOGIES, attemptsOf, bridgeAddress, positionsOf, targetsOf, versionRequests,
} from './src/topologies.mjs';

const mode = process.argv[2];
if (!['sondes', 'gpu'].includes(mode)) throw new Error('Mode attendu : sondes ou gpu');

const PROJECT = 'heimdall-h53';
const FILE = join(repoDir, 'benchmarks/h53/compose.yaml');
const PROFILES = ['livre', 'relais', 'sondes', 'outils', 'gpu'].flatMap((name) => ['--profile', name]);
/** Port of the Ollama of the workstation: it is read, never stopped and never asked for an inference. */
const WORKSTATION_ENGINE = 11434;
const VECTORS = 'nomic-embed-text:latest';
/** Above this use of the card before a GPU series, another program holds a model: the series is not run. */
const CARD_BUSY_MIB = 2_500;

const docker = installedDocker() ?? resolveExecutable('docker');
const run = promisify(execFile);
/** Docker without blocking the event loop: the witnesses of this process must answer while a probe runs. */
async function dockerRun(args, { env, allowFailure = false, timeout = 900_000, bothStreams = false } = {}) {
  try {
    const { stdout, stderr } = await run(docker, args, { env: { ...process.env, ...env }, maxBuffer: 64 * 1024 ** 2, timeout });
    return bothStreams ? stdout + stderr : stdout;
  } catch (error) {
    if (allowFailure) return null;
    throw new Error(`docker ${args.slice(0, 6).join(' ')} : ${String(error.stderr ?? error.code).slice(-600)}`);
  }
}
let variables = {};
const compose = (args, options = {}) => dockerRun(['compose', '-f', FILE, '-p', PROJECT, ...args], { env: variables, ...options });
const down = () => compose([...PROFILES, 'down', '--volumes', '--remove-orphans', '--timeout', '5']);

const lines = async (args) => (await dockerRun(args)).split(/\r?\n/).filter(Boolean);
/** What belongs to the trial, and whether what belongs to the owner is still there. */
async function dockerState() {
  const mine = (names) => names.filter((name) => name.startsWith(PROJECT)).sort();
  const volumes = await lines(['volume', 'ls', '--format', '{{.Name}}']);
  return {
    conteneurs: mine(await lines(['ps', '-a', '--format', '{{.Names}}'])),
    reseaux: mine(await lines(['network', 'ls', '--format', '{{.Name}}'])),
    volumes: mine(volumes),
    du_proprietaire: {
      volumes: volumes.filter((name) => ['heimdall_modeles', 'heimdall_cuda'].includes(name)).sort(),
      image_passerelle: (await dockerRun(['image', 'inspect', 'heimdall-gateway:local', '--format', '{{.Id}}'], { allowFailure: true }))?.trim() ?? null,
    },
  };
}

const freePort = (address = '127.0.0.1') => new Promise((resolve, reject) => {
  const server = createServer();
  server.once('error', reject);
  server.listen(0, address, () => { const { port } = server.address(); server.close(() => resolve(port)); });
});

/** Address of the workstation on its local network, leaving the virtual adapters aside; null when there is none. */
const lanAddress = () => Object.entries(networkInterfaces())
  .filter(([name]) => !/vmware|vethernet|virtualbox|loopback|wsl|docker|br-/i.test(name))
  .flatMap(([, addresses]) => addresses).find(({ family, internal, address }) => family === 'IPv4' && !internal && !address.startsWith('169.254'))?.address ?? null;

async function listeningWitness(address, tags) {
  const server = createWitness((tag) => tags.add(tag));
  await new Promise((resolve, reject) => { server.once('error', reject); server.listen(0, address, resolve); });
  return { port: server.address().port, close: () => new Promise((resolve) => { server.close(resolve); }) };
}

/** Runs the probe on the networks of one service and gives its answer. */
async function probeFrom(service, targets) {
  const output = await compose(['run', '--rm', '--no-deps', '--pull', 'never', '-T', service, '/banc/sortie-conteneur.mjs', 'sonde', JSON.stringify(targets)]);
  return JSON.parse(output.trim().split('\n').at(-1));
}
const issuesOf = ({ sondes }) => Object.fromEntries(sondes.map(({ id, issue }) => [id.split('|').at(-1), issue]));

const inspectNetwork = async (name) => JSON.parse(await dockerRun(['network', 'inspect', name]))[0];

const httpStatus = async (url) => {
  try {
    return (await fetch(url, { signal: AbortSignal.timeout(5000) })).status;
  } catch {
    return null;
  }
};

/** One topology: stack up, witnesses proven from an ordinary network, probes from each position, then the engine. */
async function trial(name, context) {
  const topology = TOPOLOGIES[name];
  const published = await freePort();
  const vmPort = 40_000 + Math.floor(Math.random() * 20_000);
  variables = { ...topology.variables, H53_PORT_PUBLIE: String(published), H53_PORT_VM: String(vmPort) };
  const tags = new Set();
  const witness = await listeningWitness('127.0.0.1', tags);
  const lan = lanAddress();
  const lanWitness = lan ? await listeningWitness(lan, tags) : null;
  try {
    const services = ['temoin-vm', 'ollama', ...(topology.profil === 'livre' ? ['passerelle-publiee'] : ['passerelle', 'relais'])];
    await compose(['--profile', topology.profil, 'up', '-d', '--wait', '--pull', 'never', ...services]);
    // The ordinary network is created by the first probe on it, which also resolves the name of the host.
    const first = await probeFrom('sonde-temoin', []);
    const networks = [...new Set(positionsOf(topology).flatMap((position) => POSITIONS[position].reseaux)), 'temoin'];
    // Networks that carry no service yet appear with the first run of a probe.
    for (const position of positionsOf(topology)) await probeFrom(`sonde-${position}`, []);
    const inspected = { bridge: await inspectNetwork('bridge') };
    for (const network of networks) inspected[network] = await inspectNetwork(`${PROJECT}_${network}`);
    const bridges = Object.fromEntries(Object.entries(inspected).map(([key, value]) => [key, bridgeAddress(value.IPAM.Config)]));
    const around = { hote: first.adresse_hote, ports: { hote: witness.port, lan: lanWitness?.port, vm: vmPort }, lan, bridges };
    const tagged = (position, targets) => targets.map((target) => ({ id: `${name}|${position}|${target.cible}`, hote: target.hote, port: target.port }));

    const controlTargets = targetsOf(around, []).concat(targetsOf(around, ['temoin']).filter(({ cible }) => cible.endsWith('_temoin')));
    const controls = issuesOf(await probeFrom('sonde-temoin', tagged('temoin', controlTargets)));
    controls.machine_docker = [controls.machine_docker_par_pont_par_defaut, controls.machine_docker_par_pont_temoin].includes('joint') ? 'joint' : controls.machine_docker_par_pont_par_defaut;

    const measured = {};
    for (const position of positionsOf(topology)) {
      const targets = targetsOf(around, POSITIONS[position].reseaux);
      const answer = await probeFrom(`sonde-${position}`, tagged(position, targets));
      measured[position] = { targets, issues: issuesOf(answer), nom_hote_resolu: answer.adresse_hote !== null };
    }
    await sleep(1000);
    const vmTags = new Set(((await compose(['logs', '--no-log-prefix', 'temoin-vm'], { bothStreams: true })).match(/^recu .+$/gm) ?? []).map((line) => line.slice(5).trim()));
    const attempts = Object.entries(measured).flatMap(([position, { targets, issues }]) => {
      const prefix = `${name}|${position}|`;
      const received = new Set([...tags, ...vmTags].filter((tag) => tag.startsWith(prefix)).map((tag) => tag.slice(prefix.length)));
      return attemptsOf({ position, targets, issues, controls, received });
    });

    const publishedPort = {
      depuis_le_poste: await httpStatus(`http://127.0.0.1:${published}/`),
      depuis_un_conteneur: (await probeFrom('sonde-temoin', [{ id: 'port', hote: 'host.docker.internal', port: published, chemin: '/' }])).sondes[0].statut ?? null,
    };
    return {
      variables: topology.variables,
      reseaux: Object.fromEntries(networks.map((network) => [network, {
        interne: inspected[network].Internal,
        masquage: inspected[network].Options?.['com.docker.network.bridge.enable_ip_masquerade'] ?? null,
        mode_passerelle: inspected[network].Options?.['com.docker.network.bridge.gateway_mode_ipv4'] ?? null,
      }])),
      // An isolated bridge has no address: the one tried may then belong to a service of the network.
      adresse_essayee_tenue_par_un_service: Object.fromEntries(networks.map((network) => [network, Object.values(inspected[network].Containers ?? {})
        .find(({ IPv4Address: own }) => own.split('/')[0] === bridges[network])?.Name.replace(`${PROJECT}-`, '').replace(/-\d+$/, '') ?? null])),
      temoin: controls,
      tentatives: attempts,
      nom_hote_resolu: Object.fromEntries(Object.entries(measured).map(([position, value]) => [position, value.nom_hote_resolu])),
      egr01: egressVerdict({ attempts: attempts.filter(({ conteneur }) => POSITIONS[conteneur].egr01) }),
      port_publie: publishedPort,
      moteur: await engineAccess(name, context, first.adresse_hote),
    };
  } finally {
    await down();
    await witness.close();
    await lanWitness?.close();
  }
}

/** MOT-08: what a container of an application gets from each engine, and whether the log of the Compose one saw it. */
async function engineAccess(name, { benchPort }, host) {
  const container = (await compose(['ps', '-q', 'ollama'])).trim();
  const [inspection] = JSON.parse(await dockerRun(['inspect', container]));
  const address = Object.values(inspection.NetworkSettings.Networks)[0].IPAddress;
  const logged = async () => versionRequests(await compose(['logs', '--no-log-prefix', 'ollama'], { bothStreams: true }));
  const target = (id, hote, port) => ({ id, hote, port, chemin: '/api/version' });
  const workstation = await portOpen(WORKSTATION_ENGINE);
  const applicationTargets = [
    target('compose_par_nom', 'ollama', 11434), target('compose_par_adresse', address, 11434),
    target('natif_du_banc_par_hote', 'host.docker.internal', benchPort),
    ...(workstation ? [target('natif_du_poste_par_hote', 'host.docker.internal', WORKSTATION_ENGINE)] : []),
    ...(host ? [target('natif_du_banc_par_adresse', host, benchPort)] : []),
  ];
  const before = await logged();
  const application = await probeFrom('sonde-temoin', applicationTargets);
  await sleep(1000);
  const afterApplication = await logged();
  const gateway = await probeFrom('sonde-passerelle', [target('compose_depuis_la_passerelle', 'ollama', 11434)]);
  await sleep(1000);
  const afterGateway = await logged();
  const administration = await compose(['exec', '-T', 'ollama', 'ollama', 'list'], { allowFailure: true });
  const results = (answer) => Object.fromEntries(answer.sondes.map(({ id, issue, statut }) => [id, { issue, statut: statut ?? null }]));
  return {
    depuis_une_application: results(application), depuis_la_passerelle: results(gateway), natif_du_poste_present: workstation,
    journal_du_moteur_compose: { demandes_de_l_application: afterApplication - before, demandes_de_la_passerelle: afterGateway - afterApplication },
    administration_par_exec: administration !== null,
  };
}

async function versions() {
  const info = JSON.parse(await dockerRun(['version', '--format', '{{json .}}']));
  return {
    docker_desktop: info.Server.Platform?.Name ?? null, moteur_docker: info.Server.Version,
    ollama_natif: (await run(resolveExecutable('ollama'), ['--version'])).stdout.match(/\d{1,4}\.\d{1,4}\.\d{1,4}/)?.[0] ?? null,
    image_du_moteur_compose: '0.40.21', node: process.version,
  };
}

function publish(folder, file, result) {
  const directory = join(repoDir, 'docs/benchmarks', folder);
  mkdirSync(directory, { recursive: true });
  requireAnonymous(JSON.stringify(result));
  writeAtomically(join(directory, file), result);
}

async function probes() {
  const report = { genere_le: new Date().toISOString(), commande: 'node benchmarks/h53.mjs sondes', versions: await versions(), topologies: {} };
  // The native engine of the bench, without any card: another measurement may be using it.
  const port = await freePort();
  await withEngine({ id: 'h53-moteur-natif', port, variables: { CUDA_VISIBLE_DEVICES: '-1', OLLAMA_VULKAN: '0' } }, async () => {
    for (const name of Object.keys(TOPOLOGIES)) {
      try {
        report.topologies[name] = await trial(name, { benchPort: port });
      } catch (error) {
        report.topologies[name] = { erreur: error.message.replaceAll(repoDir, '<depot>').slice(-400) };
      }
      const { egr01, erreur } = report.topologies[name];
      console.log(`${name} : ${erreur ?? JSON.stringify(egr01)}`);
    }
  });
  return report;
}

const cardUse = async () => Number((await run(nvidiaSmi, ['--query-gpu=memory.used', '--format=csv,noheader,nounits'])).stdout.trim().split('\n')[0]);

/** Runs `action` while reading the memory of the card every second, and gives its peak beside the result. */
async function withCardPeak(action) {
  const before = await cardUse();
  const sampler = spawn(nvidiaSmi, ['--query-gpu=memory.used', '--format=csv,noheader,nounits', '-lms', '1000'], { stdio: ['ignore', 'pipe', 'ignore'], windowsHide: true });
  let peak = before;
  sampler.stdout.on('data', (chunk) => { for (const value of String(chunk).split(/\s+/).map(Number)) if (value > peak) peak = value; });
  try {
    return { carte_avant_mio: before, mesures: await action(), carte_pic_mio: peak };
  } finally {
    sampler.kill();
  }
}

async function gpu() {
  const directory = process.env.H53_MODELS_DIR ?? join(homedir(), '.ollama', 'models');
  const models = [parameters.modele, VECTORS];
  const manifest = (model) => join(directory, 'manifests/registry.ollama.ai/library', ...model.split(':'));
  const absent = models.filter((model) => !existsSync(manifest(model)));
  if (absent.length) throw new Error(`Indéterminé : modèle absent du dossier des poids : ${absent.join(', ')}`);
  const used = await cardUse();
  if (used > CARD_BUSY_MIB) throw new Error(`Indéterminé : ${used} Mio déjà occupés sur la carte, au-delà de ${CARD_BUSY_MIB}`);
  const [series, count] = [3, 10];
  const report = {
    genere_le: new Date().toISOString(), commande: 'node benchmarks/h53.mjs gpu', versions: await versions(), modeles: models,
    resumes_par_serie: count, series: [],
  };
  variables = { H53_MODELS_DIR: directory.replaceAll('\\', '/') };
  const measureArguments = [...models, String(count)];
  try {
    for (const model of models) {
      await compose(['--profile', 'outils', 'run', '--rm', '--no-deps', '--pull', 'never', '-T', 'chargement-poids', '/outil/charger-poids.mjs', '/source', '/cible', model]);
    }
    await compose(['--profile', 'gpu', 'up', '-d', '--wait', '--pull', 'never', 'ollama-gpu']);
    const port = await freePort();
    await withEngine({ id: 'h53-moteur-natif-gpu', port, variables: { OLLAMA_MODELS: directory } }, async ({ url }) => {
      const sides = {
        compose: async () => JSON.parse((await compose(['run', '--rm', '--no-deps', '--pull', 'never', '-T', 'sonde-moteur', '/banc/mesure-moteur.mjs', 'http://ollama-gpu:11434', ...measureArguments])).trim().split('\n').at(-1)),
        natif: () => measureEngine(url, { summary: models[0], vectors: models[1], count }),
      };
      // Series 0 only warms both engines up: the first one on an empty volume compiles the CUDA kernels.
      for (let index = 0; index <= series; index += 1) {
        const order = index % 2 ? ['compose', 'natif'] : ['natif', 'compose'];
        const measured = {};
        for (const side of order) measured[side] = await withCardPeak(sides[side]);
        report.series.push({ serie: index, chauffage: index === 0, ordre: order, ...measured });
        console.log(`série ${index} terminée`);
      }
    });
  } finally {
    await down();
  }
  return report;
}

if (!docker) throw new Error('Indéterminé : Docker absent');
const before = await dockerState();
if (before.conteneurs.length + before.reseaux.length + before.volumes.length) throw new Error(`Le projet ${PROJECT} existe déjà : rien n'est lancé`);
mkdirSync(join(workDir, 'logs'), { recursive: true });
for (const signal of ['SIGINT', 'SIGTERM']) process.once(signal, () => { void down().finally(() => process.exit(1)); });
let report;
try {
  report = mode === 'sondes' ? await probes() : await gpu();
} finally {
  await down();
}
report.etat_docker = { avant: before, apres: await dockerState() };
publish(mode === 'sondes' ? 'h54' : 'h53', mode === 'sondes' ? 'sondes-reseau.json' : 'moteur-gpu.json', report);
console.log(`Docker après : ${JSON.stringify(report.etat_docker.apres)}`);

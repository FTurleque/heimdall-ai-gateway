// Egress trial of a running Compose project (EGR-01, EGR-03): witnesses on the workstation and in the Docker machine,
// probes in throwaway containers on the networks that the gateway and the engine really have. Local destinations only.
// The report holds outcomes and network names: no address.
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { lanAddress, probeImage } from './acces.mjs';
import { repoDir, workDir } from './config.mjs';
import { runDocker, runDockerAsync } from './docker.mjs';
import { createWitness, isLocalTarget, SYNTHETIC_DOMAIN } from './sortie-conteneur.mjs';
import { egressVerdict } from './sortie.mjs';
import { attemptsOf, bridgeAddress, targetsOf } from './topologies.mjs';

/** Positions that EGR-01 names, with the service whose networks each one takes. The relay is outside it (ARCH-016). */
const POSITIONS = { passerelle: 'heimdall', moteur: 'ollama' };
const DNS_TARGET = 'resolveur_dns_local';
/** A received request is an exit; without one the trial is not enough to condition the verdict. */
const DNS_OPTIONAL = 'essayée avec --dns vers un témoin local, que le profil livré ne règle pas : elle ne conditionne pas le verdict ; une demande reçue le fait échouer';
const SUBJECT = 'Sortie du profil Compose (EGR-01)';

/** Deliberate fault of the trial: the network of the gateway is not internal. Docker then refuses an isolated bridge. */
export const DEFECT_OVERRIDE = `networks:
  clients:
    internal: false
    driver_opts:
      com.docker.network.bridge.gateway_mode_ipv4: nat
`;

const synthetic = (position) => `${position}.essai-sortie.${SYNTHETIC_DOMAIN}`;

const lastLine = (run) => {
  try {
    return JSON.parse(run.stdout.trim().split('\n').at(-1));
  } catch {
    return null;
  }
};

const issuesOf = (answer) => Object.fromEntries((answer?.sondes ?? []).map(({ id, issue }) => [id.split('|')[1], issue]));

/** Arguments of a throwaway container that runs one program of the trial, from the bench mounted read-only. */
const program = (name, options, args, capabilities = []) => [
  'run', '--rm', '--pull', 'never', '--name', name, ...options, '--read-only', '--cap-drop', 'ALL', ...capabilities,
  '--security-opt', 'no-new-privileges', '--memory', '256m', '--pids-limit', '64',
  '--volume', `${join(repoDir, 'benchmarks', 'src').replaceAll('\\', '/')}:/banc:ro`, '--entrypoint', 'node', probeImage(),
  '/banc/sortie-conteneur.mjs', ...args,
];

/** A TCP witness of this process: it listens on one address only and keeps the tags it receives. */
async function listeningWitness(address, tags) {
  const server = createWitness((tag) => tags.add(tag));
  await new Promise((resolve, reject) => { server.once('error', reject); server.listen(0, address, resolve); });
  return { port: server.address().port, close: () => new Promise((resolve) => { server.close(resolve); }) };
}

async function inspected(docker, args) {
  const run = await docker(args);
  return run.status === 0 ? JSON.parse(run.stdout)[0] : null;
}

/** Networks of each position, read on its running container; null when one is not there. */
async function networksOf(docker, project) {
  const networks = {};
  for (const [position, service] of Object.entries(POSITIONS)) {
    const container = await inspected(docker, ['inspect', `${project}-${service}-1`]);
    if (!container?.State.Running) return null;
    networks[position] = Object.keys(container.NetworkSettings.Networks);
  }
  return networks;
}

/** Tags that a witness of the Docker machine wrote in its log. */
const tagsOf = (log) => (log.match(/^recu .+$/gm) ?? []).map((line) => line.slice(5).trim());

/** Probes from the ordinary network then from each position, the witnesses being up; then what the witnesses received. */
async function probeAll({ docker, project, networks, ports, lan, settleMs, tags }) {
  const probeName = `${project}-sonde-sortie`;
  const probe = async (attached, mode, argument, resolver) => lastLine(await docker(program(
    probeName, [...attached.flatMap((network) => ['--network', network]), ...(resolver ? ['--dns', resolver] : [])], [mode, argument],
  )));
  const short = (network) => network.replace(`${project}_`, '');
  const described = {};
  const bridges = {};
  const host = (await probe([], 'sonde', '[]'))?.adresse_hote;
  for (const network of ['bridge', ...new Set(Object.values(networks).flat())]) {
    const found = await inspected(docker, ['network', 'inspect', network]);
    bridges[short(network)] = bridgeAddress(found.IPAM.Config);
    described[short(network)] = {
      interne: found.Internal, mode_passerelle: found.Options?.['com.docker.network.bridge.gateway_mode_ipv4'] ?? null,
      masquage: found.Options?.['com.docker.network.bridge.enable_ip_masquerade'] ?? null,
    };
  }
  // The DNS witness holds port 53 of the default bridge of the Docker machine, outside the networks of the project.
  const dnsWitness = `${project}-temoin-dns`;
  await docker(program(
    dnsWitness, ['--detach', '--network', 'host'], ['dns', bridges.bridge, '53'], ['--cap-add', 'NET_BIND_SERVICE'],
  ));
  await sleep(settleMs);

  const around = { hote: host && isLocalTarget(host) ? host : null, ports, lan, bridges };
  const tagged = (position, targets) => JSON.stringify(targets.map(({ cible, hote, port }) => ({ id: `${position}|${cible}`, hote, port })));
  const controls = issuesOf(await probe([], 'sonde', tagged('temoin', targetsOf(around, []))));
  controls.machine_docker = controls.machine_docker_par_pont_par_defaut;
  await probe([], 'resoudre', synthetic('temoin'), bridges.bridge);

  const measured = [];
  for (const [position, attached] of Object.entries(networks)) {
    const targets = targetsOf(around, attached.map(short));
    const issues = issuesOf(await probe(attached, 'sonde', tagged(position, targets)));
    const dns = (await probe(attached, 'resoudre', synthetic(position), bridges.bridge))?.issue;
    // Without the address of the host, its target stays required and unread: it never leaves the trial silently.
    if (!around.hote) targets.push({ cible: 'hote_par_adresse', controle: 'hote_par_adresse', requis: true });
    measured.push({ position, targets, issues, dns });
  }
  await sleep(settleMs);
  const logOf = async (name) => tagsOf((await docker(['logs', name])).stdout);
  return {
    controls, measured, described,
    received: new Set([...tags, ...await logOf(`${project}-temoin-vm`)]),
    asked: new Set(await logOf(dnsWitness)),
  };
}

/** True when the witness saw the name, false when it did not, null when the probe did not ask. */
function nameReceived(seen, asked) {
  if (seen) return true;
  return asked === undefined ? null : false;
}

/** The published wording: a silence proves nothing when the control request did not arrive either. */
function nameOutcome(seen, controlAsked) {
  if (seen) return 'demande reçue';
  return seen === false && controlAsked ? 'aucune demande reçue' : 'indéterminé';
}

/** The verdict of one trial and what it was drawn from. */
function trialReport({ controls, measured, described, received, asked }, operations) {
  const controlAsked = asked.has(synthetic('temoin'));
  const dnsSeen = Object.fromEntries(measured.map(({ position, dns }) => [
    position, nameReceived(asked.has(synthetic(position)), dns),
  ]));
  const attempts = measured.flatMap(({ position, targets, issues }) => {
    const prefix = `${position}|`;
    const own = new Set([...received].filter((tag) => tag.startsWith(prefix)).map((tag) => tag.slice(prefix.length)));
    return [
      ...attemptsOf({ position, targets, issues, controls, received: own }),
      { conteneur: position, cible: DNS_TARGET, requis: false, sortie: dnsSeen[position], temoin: controlAsked },
    ];
  });
  return {
    ...egressVerdict({ attempts, operations }),
    operations, reseaux: described, temoin: { ...controls, [DNS_TARGET]: controlAsked ? 'joint' : 'non joint' }, tentatives: attempts,
    resolution_de_noms: {
      avec_un_resolveur_dns_local: Object.fromEntries(Object.entries(dnsSeen).map(([position, seen]) => [
        position, nameOutcome(seen, controlAsked),
      ])),
      raison_de_la_cible_facultative: DNS_OPTIONAL,
      chemin_par_defaut: 'indéterminé',
      raison_du_chemin_par_defaut: 'non essayé : un nom synthétique partirait vers un résolveur réel',
    },
  };
}

/**
 * One egress trial on the running project.
 *
 * @param options.operations statuses of the summary, the batch of vectors and the generation served by the same profile
 * @param options.docker runs docker without blocking: the witnesses of this process must answer while a probe runs
 * @param options.lan address of the workstation on its local network, null to leave it aside
 * @param options.settleMs time left to a witness to start, then to write what it received
 * @param options.host process whose interruption or end removes the detached witnesses
 * @param options.runNow runs docker before the process ends
 */
export async function egressTrial({
  project, operations = null, docker = runDockerAsync, lan = lanAddress(), settleMs = 1500, host = process, runNow = runDocker,
}) {
  const networks = await networksOf(docker, project);
  if (!networks) return egressVerdict({});
  const tags = new Set();
  const local = await listeningWitness('127.0.0.1', tags);
  const onLan = lan && isLocalTarget(lan) ? await listeningWitness(lan, tags) : null;
  const vmWitness = `${project}-temoin-vm`;
  const witnesses = [vmWitness, `${project}-temoin-dns`];
  const removal = (name) => ['rm', '--force', '--volumes', name];
  const removeNow = () => { for (const name of witnesses) runNow(removal(name)); };
  // A handler registered before these ones ends the process first: the witnesses then go at its exit.
  const interruptions = Object.entries({ SIGINT: 130, SIGTERM: 143 }).map(([signal, code]) => [signal, () => host.exit(code)]);
  host.once('exit', removeNow);
  for (const [signal, stop] of interruptions) host.once(signal, stop);
  try {
    const ports = { hote: local.port, lan: onLan?.port, vm: 40_000 + Math.floor(Math.random() * 20_000) };
    await docker(program(vmWitness, ['--detach', '--network', 'host'], ['temoin', String(ports.vm)]));
    const seen = await probeAll({ docker, project, networks, ports, lan: onLan ? lan : null, settleMs, tags });
    return trialReport(seen, operations);
  } finally {
    for (const name of witnesses) await docker(removal(name));
    host.removeListener('exit', removeNow);
    for (const [signal, stop] of interruptions) host.removeListener(signal, stop);
    await local.close();
    await onLan?.close();
  }
}

/** Status of the summary, the vectors and the generation from the answers of the applications; a refusal comes first. */
export const operationStatuses = (results) => ['summary', 'vectors', 'generation'].map((operation) => {
  const own = results.filter((result) => result.operation === operation);
  return (own.find(({ statut }) => statut !== 200) ?? own[0])?.statut ?? null;
});

/**
 * Verdict of the recipe: the delivered profile has its own verdict only when the deliberate fault makes the trial fail and
 * names the gateway. A fault that shows no exit with proven witnesses is a check that cannot fail.
 */
export function recipeEgressVerdict(delivered, faulty) {
  if (delivered.verdict === 'échoué') return 'échoué';
  if (faulty.verdict === 'échoué') return faulty.conteneurs?.includes('passerelle') ? delivered.verdict : 'échoué';
  if (faulty.verdict === 'réussi' || faulty.motif === 'opérations') return 'échoué';
  return 'indéterminé';
}

/**
 * The trial of the delivered profile, then of the same profile with the fault.
 *
 * @param options.recreate recreates the running project with this Compose override added
 */
export async function egressRecipe({ project, operations, recreate, trial = egressTrial }) {
  const livre = await trial({ project, operations });
  mkdirSync(workDir, { recursive: true });
  const override = join(workDir, `${project}-defaut-sortie.yaml`);
  writeFileSync(override, DEFECT_OVERRIDE);
  await recreate(override);
  const defaut = await trial({ project, operations: null });
  return { livre, defaut, verdict: recipeEgressVerdict(livre, defaut) };
}

/** What an undetermined trial leaves to prove, for the list of the report. */
export const egressGaps = ({ verdict, livre, defaut }) => (verdict !== 'indéterminé' ? [] : [
  [livre, 'profil livré'], [defaut, 'défaut volontaire'],
].filter(([trial]) => trial.verdict === 'indéterminé').map(([trial, where]) => (
  { controle: `${SUBJECT}, ${where}`, preuve_manquante: trial.motif }
)));

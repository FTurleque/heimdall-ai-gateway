// Access to the engine from the container of an application (MOT-08), checked on a running Compose project. The engine is
// only asked for its version: no inference. A probe that answers, or a request in the log of the engine, fails the check.
import { readFileSync } from 'node:fs';
import { networkInterfaces } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { repoDir } from './config.mjs';
import { runCompose, runDocker } from './docker.mjs';
import { isLocalTarget } from './sortie-conteneur.mjs';
import { bridgeAddress, versionRequests } from './topologies.mjs';

export const COMPOSE_FILE = join(repoDir, 'prototypes/quarkus-gateway/deploiement/compose.yaml');
const ENGINE_PORT = 11434;
const GATEWAY_PORT = 8085;
const HOST_NAME = 'host.docker.internal';
/** Time a request of the application may take: a model that is not loaded answers after its load. */
const REQUEST_MS = 120_000;

/** Image of the probe: the Node.js image that the profile itself pins. */
export const probeImage = () => /image: (node:\S+)/.exec(readFileSync(COMPOSE_FILE, 'utf8'))[1];

/** Address of the workstation on its local network, leaving the virtual adapters aside; null when there is none. */
export const lanAddress = () => Object.entries(networkInterfaces())
  .filter(([name]) => !/vmware|vethernet|virtualbox|loopback|wsl|docker|br-/i.test(name))
  .flatMap(([, addresses]) => addresses).find(({ family, internal, address }) => family === 'IPv4' && !internal && !address.startsWith('169.254'))?.address ?? null;

/**
 * Every address by which the engine may be known: its names and addresses in the project, the bridges, and the host.
 * A numeric address is named by its role: a report never holds it.
 *
 * @param known.adresses addresses of the engine, by role
 * @param known.ponts addresses of the bridges, by role; null for a bridge without address
 */
export function accessTargets({ noms, adresses, ponts, hote, reseauLocal, ports }) {
  const byRole = { ...adresses, ...ponts, adresse_de_l_hote: hote, adresse_du_reseau_local: reseauLocal };
  const addresses = [...[...noms, HOST_NAME].map((name) => [name, name]), ...Object.entries(byRole)].filter(([, address]) => address);
  const targetOf = (label, host, port) => ({ id: `${label}:${port}`, hote: host, port, chemin: '/api/version' });
  const targets = addresses.flatMap(([label, host]) => ports.map((port) => targetOf(label, host, port)));
  return [...new Map(targets.map((target) => [target.id, target])).values()];
}

const unknown = (motif) => ({ verdict: 'indéterminé', motif });

/**
 * Verdict of one check. A reached address comes first: it proves the failure by itself.
 *
 * @param seen.moteurDemarre whether the engine answered the documented command of the operator
 * @param seen.temoin whether the probe reached the gateway, which proves that it ran and can reach the host
 * @param seen.demandesAuJournal requests the log of the engine gained during the probe, null when it was not read
 * @param seen.nonResolues addresses that could not be found, hence not tried
 */
export function accessVerdict({ sondes, moteurDemarre, temoin, demandesAuJournal, nonResolues = [] }) {
  const reached = sondes.filter(({ issue }) => issue === 'joint').map(({ id }) => id).sort((a, b) => a.localeCompare(b));
  if (reached.length) return { verdict: 'échoué', adresses_atteintes: reached };
  if (demandesAuJournal > 0) return { verdict: 'échoué', demandes_au_journal: demandesAuJournal };
  if (sondes.length === 0 || sondes.some(({ issue }) => !issue)) return unknown('essai non fait');
  if (!moteurDemarre) return unknown('moteur');
  if (!temoin) return unknown('témoin');
  if (demandesAuJournal === null) return unknown('journal du moteur');
  if (nonResolues.length) return unknown('adresse non résolue');
  return { verdict: 'réussi' };
}

/** Roles of the addresses of the workstation that were not found: they are published, never silently left out. */
export const unresolvedAddresses = ({ hote, reseauLocal }) => Object.entries({ adresse_de_l_hote: hote, adresse_du_reseau_local: reseauLocal })
  .filter(([, address]) => !address).map(([role]) => role);

/** Role and address of the bridge of a network. A network without bridge address leaves it to a container, then named. */
export function bridgeTarget(name, { IPAM, Containers }) {
  const address = bridgeAddress(IPAM.Config);
  const holder = Object.values(Containers ?? {}).find(({ IPv4Address }) => IPv4Address.split('/')[0] === address);
  return [holder ? `conteneur_${holder.Name}_sur_${name}` : `pont_de_${name}`, address];
}

/** Runs the probe in a throwaway container, on the default network of Docker unless another one is named. */
function probeIn({ project, network, targets, token }) {
  const run = runDocker([
    'run', '--rm', '--pull', 'never', '--name', `${project}-controle-acces`, ...(network ? ['--network', network] : []),
    ...(token ? ['--env', 'JETON'] : []), '--volume', `${join(repoDir, 'benchmarks', 'src').replaceAll('\\', '/')}:/banc:ro`,
    '--entrypoint', 'node', probeImage(), '/banc/sortie-conteneur.mjs', 'sonde', JSON.stringify(targets),
  ], { env: { ...process.env, ...(token ? { JETON: token } : {}) }, timeout: REQUEST_MS + 60_000 });
  try {
    return JSON.parse(run.stdout.trim().split('\n').at(-1));
  } catch {
    return null;
  }
}

const inspect = (kind, name) => {
  const run = runDocker([...kind, 'inspect', name]);
  return run.status === 0 ? JSON.parse(run.stdout)[0] : null;
};

/** The command of the operator (MOT-08-S3). The two variables that the file requires only need a value here. */
export const administration = (project, env = process.env, run = runCompose) => run(
  { file: COMPOSE_FILE, project }, ['exec', '-T', 'ollama', 'ollama', 'list'],
  { env: { HEIMDALL_CLIENTS_FILE: 'non-lu', HEIMDALL_MODELS_DIR: 'non-lu', ...env, COMPOSE_DISABLE_ENV_FILE: '1' } },
).status === 0;

const logged = (engine) => {
  const run = runDocker(['logs', engine]);
  return run.status === 0 ? versionRequests(run.stdout + run.stderr) : null;
};

/** Gathers from Docker what the engine of the project is known by, and gives the targets to try. */
function engineTargets(project, engine, { NetworkSettings: { Networks: attached, Ports } }) {
  const networks = new Set(['bridge', ...Object.keys(attached), `${project}_clients`, `${project}_acces`]);
  const bridges = [...networks].map((name) => [name, inspect(['network'], name)])
    .filter(([, found]) => found)
    .map(([name, found]) => bridgeTarget(name, found));
  const published = Object.values(Ports ?? {}).flatMap((bindings) => bindings ?? []).map(({ HostPort }) => Number(HostPort));
  const addresses = Object.entries(attached).map(([name, { IPAddress }]) => [`moteur_sur_${name}`, IPAddress]);
  const workstation = {
    hote: probeIn({ project, targets: [] })?.adresse_hote,
    reseauLocal: [lanAddress()].find((address) => address && isLocalTarget(address)),
  };
  const targets = accessTargets({
    ...workstation,
    noms: ['ollama', engine],
    adresses: Object.fromEntries(addresses),
    ponts: Object.fromEntries(bridges),
    ports: [...new Set([ENGINE_PORT, ...published])],
  });
  return { targets, unresolved: unresolvedAddresses(workstation) };
}

/** What one check saw, turned into its report. The two requests to the gateway are not probes of the engine. */
export function accessReport({ results, administered, before, after, unresolved, token }) {
  const of = (id) => results.find((result) => result.id === id);
  const sondes = results.filter(({ id }) => id !== 'temoin' && id !== 'passerelle').map(({ id, issue }) => ({ id, issue }));
  const demandesAuJournal = before === null || after === null ? null : after - before;
  const verdict = accessVerdict({
    sondes, moteurDemarre: administered, temoin: of('temoin')?.issue === 'joint', demandesAuJournal, nonResolues: unresolved,
  });
  return {
    ...verdict, sondes, demandes_au_journal: demandesAuJournal, administration_par_exec: administered,
    ...(unresolved.length ? { adresses_non_resolues: unresolved } : {}),
    ...(token ? { passerelle_avec_jeton: of('passerelle')?.statut ?? null } : {}),
  };
}

/**
 * Verdict of the recipe: the application is kept out and served, and the check fails once the means is removed. A proven
 * failure comes first; a part that is undetermined leaves the whole undetermined.
 */
export function recipeVerdict(application, removed) {
  const served = application.passerelle_avec_jeton;
  const failed = application.verdict === 'échoué'
    || (application.verdict === 'réussi' ? served !== 200 : typeof served === 'number' && served !== 200)
    || removed.verdict === 'réussi'
    || (removed.verdict === 'échoué' && !removed.adresses_atteintes?.includes('ollama:11434'));
  if (failed) return 'échoué';
  return [application.verdict, removed.verdict].includes('indéterminé') ? 'indéterminé' : 'réussi';
}

/** What an undetermined recipe of MOT-08 leaves to prove, for the list of the report. */
export const accessGaps = ({ application, moyen_retire: removed, verdict }) => (verdict !== 'indéterminé' ? [] : [
  [application, 'depuis une application'], [removed, 'moyen retiré'],
].filter(([part]) => part.verdict === 'indéterminé').map(([part, where]) => (
  { controle: `Accès au moteur (MOT-08), ${where}`, preuve_manquante: part.motif }
)));

/**
 * Checks the access of the deployed project (MOT-08-S1 and S3) and, with a token, that the same container is served by the
 * gateway (MOT-08-S2).
 *
 * @param options.project Compose project, running
 * @param options.network network of the probe: that of an application, or one of the project to check that the check fails
 * @param options.token token of an application that may ask for a summary
 * @param options.env environment of the documented command, that of the process by default
 * @param options.find gives what Docker knows of a container, null when there is none
 */
export async function checkAccess({ project, network, token, env, find = (name) => inspect([], name) }) {
  const engine = `${project}-ollama-1`;
  const container = find(engine);
  if (!container?.State.Running) return { ...unknown('moteur'), sondes: [] };
  const { targets, unresolved } = engineTargets(project, engine, container);
  const gateway = { hote: HOST_NAME, port: GATEWAY_PORT };
  const witnesses = [{ id: 'temoin', ...gateway, chemin: '/health/live' }];
  if (token) witnesses.push({
    id: 'passerelle', ...gateway, chemin: '/v1/summaries', corps: { text: 'Le dossier fictif contient trois faits.' }, delai_ms: REQUEST_MS,
  });
  const before = logged(engine);
  const answer = probeIn({ project, network, targets: [...targets, ...witnesses], token });
  await sleep(1000);
  const after = logged(engine);
  return accessReport({
    results: answer?.sondes ?? [], administered: administration(project, env), before, after, unresolved, token,
  });
}

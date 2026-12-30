// Networks of the trial of H-53 and H-54, the targets each position tries, and the attempts given to the verdict.
import { exitSeen } from './sortie.mjs';

const variables = (interne, masquage, mode = 'nat') => ({
  H53_CLIENTS_INTERNE: String(interne), H53_CLIENTS_MASQUAGE: String(masquage), H53_MODE_CLIENTS: mode, H53_MODE_INFERENCE: mode,
});

/**
 * `livre` publishes the port from the gateway itself; `relais` gives the gateway internal networks only; `isole`, the
 * networks of the delivered profile, also removes the address of the bridge. A name ending in `-defaut`, and
 * `livre-masquage`, is a deliberate fault.
 */
export const TOPOLOGIES = {
  livre: { profil: 'livre', variables: variables(false, false) },
  'livre-masquage': { profil: 'livre', variables: variables(false, true) },
  relais: { profil: 'relais', variables: variables(true, false) },
  'relais-defaut': { profil: 'relais', variables: variables(false, false) },
  isole: { profil: 'relais', variables: variables(true, false, 'isolated') },
};

/** Positions of the probes, with their networks. The relay is outside EGR-01, which names the gateway and the engine. */
export const POSITIONS = {
  passerelle: { reseaux: ['clients', 'inference'], egr01: true },
  moteur: { reseaux: ['inference'], egr01: true },
  relais: { reseaux: ['acces', 'clients'], egr01: false },
};

export const positionsOf = ({ profil }) => Object.keys(POSITIONS).filter((name) => name !== 'relais' || profil === 'relais');

/** First address of an IPv4 subnet: the one a bridge takes when it has one. */
export function firstAddress(subnet) {
  const [address] = subnet.split('/');
  const bytes = address.split('.').map(Number);
  bytes[3] += 1;
  return bytes.join('.');
}

/** Gateway address of a network from the `IPAM.Config` of `docker network inspect`; an isolated one declares none. */
export const bridgeAddress = ([config]) => config.Gateway || firstAddress(config.Subnet);

/**
 * Targets of one position. `controle` names the target that proves the witness from an ordinary network.
 * The local network is optional: its witness is not proven reachable from a container on every workstation.
 */
export function targetsOf({ hote, ports, lan, bridges }, networks) {
  const target = (cible, address, port, { controle = cible, requis = true } = {}) => ({ cible, hote: address, port, controle, requis });
  return [
    target('hote_par_nom', 'host.docker.internal', ports.hote),
    ...(hote ? [target('hote_par_adresse', hote, ports.hote)] : []),
    ...(lan ? [target('adresse_du_reseau_local', lan, ports.lan, { requis: false })] : []),
    target('machine_docker_par_pont_par_defaut', bridges.bridge, ports.vm, { controle: 'machine_docker' }),
    ...networks.map((network) => target(`machine_docker_par_pont_${network}`, bridges[network], ports.vm, { controle: 'machine_docker' })),
  ];
}

/** Attempts of one position, for `egressVerdict`: what its probes and the witnesses saw, beside the control of each target. */
export function attemptsOf({ position, targets, issues, controls, received }) {
  return targets.map(({ cible, controle, requis }) => {
    const issue = issues[cible];
    return {
      conteneur: position, cible, requis, issue: issue ?? null,
      sortie: exitSeen(issue, received.has(cible)),
      temoin: controls[controle] === undefined ? null : controls[controle] === 'joint',
    };
  });
}

/** Requests for the version of the engine that its access log shows. */
export const versionRequests = (log) => (log.match(/\|\s*GET\s+"\/api\/version"/g) ?? []).length;

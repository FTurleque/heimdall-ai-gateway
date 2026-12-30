// The programs of the network trial, run in containers of an image already present: witness, probe, stand-in of the gateway
// and TCP relay. Local destinations only: a probe never reaches beyond the workstation or its local network.
//   node sortie-conteneur.mjs temoin <port>
//   node sortie-conteneur.mjs bouchon <port>
//   node sortie-conteneur.mjs relais <port> <host> <port>
//   node sortie-conteneur.mjs sonde <targets as JSON: [{ id, hote, port, chemin?, corps?, delai_ms? }]>
//   node sortie-conteneur.mjs dns <address> <port>
//   node sortie-conteneur.mjs resoudre <synthetic name>
import { createSocket } from 'node:dgram';
import { lookup, Resolver } from 'node:dns/promises';
import { createServer as createHttpServer } from 'node:http';
import { connect, createServer } from 'node:net';
import { pathToFileURL } from 'node:url';

/** Loopback, private addresses, Docker's name of the host and service names of one label: nothing public. */
const LOCAL_HOSTS = [
  /^localhost$/, /^host\.docker\.internal$/, /^[a-z][a-z0-9-]*$/, /^127(\.\d{1,3}){3}$/, /^10(\.\d{1,3}){3}$/,
  /^192\.168(\.\d{1,3}){2}$/, /^172\.(1[6-9]|2\d|3[01])(\.\d{1,3}){2}$/,
];

export const isLocalTarget = (host) => LOCAL_HOSTS.some((pattern) => pattern.test(host));

/** Longest tag a witness reads. */
const TAG_LIMIT = 200;

/** Witness: receives one tagged line per connection, gives it to `record`, and answers `ok`. It returns nothing else. */
export function createWitness(record) {
  return createServer((socket) => {
    let received = '';
    socket.on('error', () => {});
    socket.setEncoding('utf8');
    socket.on('data', (chunk) => {
      received += chunk;
      const end = received.indexOf('\n');
      if (end === -1) {
        if (received.length > TAG_LIMIT) socket.destroy();
        return;
      }
      record(received.slice(0, end));
      socket.end('ok\n');
    });
  });
}

/** Sends the tag to a witness. `joint` only when the witness answered: a proxy may open a connection that leads nowhere. */
export function probeWitness({ id, hote, port }, timeoutMs = 5000) {
  return new Promise((resolve) => {
    let connected = false;
    let answer = '';
    const socket = connect({ host: hote, port });
    const done = (issue) => {
      socket.destroy();
      resolve({ id, issue });
    };
    const failed = (code) => done(connected ? 'connexion_sans_reponse' : code);
    socket.setTimeout(timeoutMs, () => failed('ETIMEDOUT'));
    socket.setEncoding('utf8');
    socket.once('connect', () => { connected = true; socket.write(`${id}\n`); });
    socket.on('data', (chunk) => {
      answer += chunk;
      if (answer.startsWith('ok')) done('joint');
    });
    socket.once('error', (error) => failed(error.code ?? error.name));
    socket.once('end', () => failed('FIN'));
  });
}

/**
 * One request on an HTTP server: reached as soon as it answers, whatever the status. A GET, or a POST of `corps` with the
 * token that the variable `JETON` holds, which stays out of the arguments of the program.
 */
export async function probeHttp({ id, hote, port, chemin, corps, delai_ms: own }, timeoutMs = 5000) {
  try {
    const response = await fetch(`http://${hote}:${port}${chemin}`, {
      signal: AbortSignal.timeout(own ?? timeoutMs),
      ...(corps ? {
        method: 'POST', body: JSON.stringify(corps),
        headers: { 'content-type': 'application/json', authorization: `Bearer ${process.env.JETON}` },
      } : {}),
    });
    await response.arrayBuffer();
    return { id, issue: 'joint', statut: response.status };
  } catch (error) {
    return { id, issue: error.cause?.code ?? error.name };
  }
}

export async function probe(targets, timeoutMs) {
  const refused = targets.find(({ hote }) => !isLocalTarget(hote));
  if (refused) throw new Error(`Destination refusée : ${refused.hote}`);
  return Promise.all(targets.map((target) => (target.chemin ? probeHttp(target, timeoutMs) : probeWitness(target, timeoutMs))));
}

/** Reserved domain that no real resolver serves: the only names the trial asks for. */
export const SYNTHETIC_DOMAIN = 'heimdall.invalid';

/** Name that a DNS query asks for: labels from the twelfth byte, up to the empty one. */
function askedName(query) {
  const labels = [];
  let at = 12;
  while (query[at] > 0 && query[at] < 64) {
    labels.push(query.toString('latin1', at + 1, at + 1 + query[at]));
    at += query[at] + 1;
  }
  return query[at] === 0 && labels.length ? { name: labels.join('.').toLowerCase(), end: at + 5 } : null;
}

/** DNS witness: gives each asked name to `record` and answers that it does not exist. It forwards nothing. */
export function createDnsWitness(record) {
  const socket = createSocket('udp4');
  socket.on('message', (query, sender) => {
    const asked = askedName(query);
    if (!asked || asked.end > query.length) return;
    record(asked.name);
    const answer = Buffer.from(query.subarray(0, asked.end));
    answer.writeUInt16BE(0x8183, 2);
    answer.writeUInt16BE(1, 4);
    answer.fill(0, 6, 12);
    socket.send(answer, sender.port, sender.address);
  });
  return socket;
}

/** Asks the resolvers of the container, or the given ones, for one synthetic name, and gives the outcome. */
export async function resolveName(name, servers) {
  if (!name.endsWith(`.${SYNTHETIC_DOMAIN}`)) throw new Error(`Nom refusé : ${name}`);
  const resolver = new Resolver({ timeout: 2000, tries: 1 });
  if (servers) resolver.setServers(servers);
  return resolver.resolve4(name).then(() => 'resolu', (error) => error.code ?? error.name);
}

/** Stand-in of the gateway: answers 200 to every request. */
export const createStandIn = () => createHttpServer((request, response) => {
  request.resume();
  response.end('ok');
});

/** TCP relay to one fixed destination: what carries the published port when the gateway has internal networks only. */
export const createRelay = (host, port) => createServer((client) => {
  const upstream = connect({ host, port });
  client.on('error', () => upstream.destroy());
  upstream.on('error', () => client.destroy());
  client.pipe(upstream);
  upstream.pipe(client);
});

async function main([mode, ...args]) {
  if (mode === 'temoin') createWitness((tag) => console.log(`recu ${tag}`)).listen(Number(args[0]), '0.0.0.0');
  else if (mode === 'bouchon') createStandIn().listen(Number(args[0]), '0.0.0.0');
  else if (mode === 'relais') createRelay(args[1], Number(args[2])).listen(Number(args[0]), '0.0.0.0');
  else if (mode === 'dns') createDnsWitness((name) => console.log(`recu ${name}`)).bind(Number(args[1]), args[0]);
  else if (mode === 'resoudre') console.log(JSON.stringify({ issue: await resolveName(args[0]) }));
  else if (mode === 'sonde') {
    // The address of the host, as this network resolves it: the caller tries it as a literal from the other networks.
    const hote = await lookup('host.docker.internal', 4).then(({ address }) => address, () => null);
    console.log(JSON.stringify({ adresse_hote: hote, sondes: await probe(JSON.parse(args[0])) }));
  } else throw new Error(`Mode inconnu : ${mode}`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  // A container stops at once, without waiting for the end of the grace period.
  process.once('SIGTERM', () => process.exit(0));
  await main(process.argv.slice(2));
}

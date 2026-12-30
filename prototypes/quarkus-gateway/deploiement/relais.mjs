// TCP relay of the Compose profile (ARCH-016): it publishes the port of a gateway that has internal networks only.
//   node relais.mjs <listening port> <host> <port> [<listening port> <host> <port> ...]
// The destinations are fixed by the arguments: nothing in a request chooses them. The relay keeps and writes nothing of
// what it carries, requests and tokens included.
import { connect, createServer } from 'node:net';
import { pathToFileURL } from 'node:url';

const USAGE = 'Usage : node relais.mjs <port d’écoute> <hôte> <port> [...]';
const isPort = (text) => /^\d{1,5}$/.test(text) && Number(text) >= 1 && Number(text) <= 65_535;

export function routesOf(args) {
  if (args.length === 0 || args.length % 3) throw new Error(USAGE);
  return Array.from({ length: args.length / 3 }, (_, index) => {
    const [listening, host, port] = args.slice(3 * index, 3 * index + 3);
    if (!isPort(listening) || !isPort(port) || !/^[a-zA-Z0-9.-]+$/.test(host)) throw new Error(USAGE);
    return { ecoute: Number(listening), hote: host, port: Number(port) };
  });
}

/** One connection to the fixed destination for each client. Fragments are sent as they come, without waiting for more. */
export const createRelay = (host, port) => createServer({ noDelay: true }, (client) => {
  const upstream = connect({ host, port, noDelay: true });
  client.on('error', () => upstream.destroy());
  // A client that leaves cancels its request: the destination must see its connection close.
  client.on('close', () => upstream.destroy());
  upstream.on('error', () => client.destroy());
  client.pipe(upstream);
  upstream.pipe(client);
});

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  // A container stops at once, without waiting for the end of the grace period.
  process.once('SIGTERM', () => process.exit(0));
  for (const { ecoute, hote, port } of routesOf(process.argv.slice(2))) createRelay(hote, port).listen(ecoute, '0.0.0.0');
}

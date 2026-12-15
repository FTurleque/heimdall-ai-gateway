// One HTTP exchange from wherever it runs, for the container profile: a client on the host network or in a container.
//   node sonde.mjs <url> [delai_ms]   (the request body, if any, comes from the standard input)
// It prints one JSON line: status, the first characters of the body and the elapsed time. Loopback and private
// addresses only: a probe never reaches beyond the local network.
import { readFileSync } from 'node:fs';

const [url, delay = '60000'] = process.argv.slice(2);
const { hostname } = new URL(url);
const LOCAL_HOSTS = [
  /^localhost$/,
  /^host\.docker\.internal$/,
  /^[a-z][a-z0-9-]*$/,
  /^127(\.\d{1,3}){3}$/,
  /^10(\.\d{1,3}){3}$/,
  /^192\.168(\.\d{1,3}){2}$/,
  /^172\.(1[6-9]|2\d|3[01])(\.\d{1,3}){2}$/,
];
if (!LOCAL_HOSTS.some((pattern) => pattern.test(hostname))) throw new Error(`Destination refusée : ${hostname}`);
const body = process.stdin.isTTY ? '' : readFileSync(0, 'utf8');
const startedAt = performance.now();
try {
  const response = await fetch(url, {
    method: body ? 'POST' : 'GET', body: body || undefined, headers: body ? { 'content-type': 'application/json' } : {},
    signal: AbortSignal.timeout(Number(delay)),
  });
  const text = await response.text();
  console.log(JSON.stringify({ statut: response.status, texte: text.slice(0, 4000), ms: Math.round(performance.now() - startedAt) }));
} catch (error) {
  console.log(JSON.stringify({ statut: null, erreur: error.cause?.code ?? error.name, ms: Math.round(performance.now() - startedAt) }));
}

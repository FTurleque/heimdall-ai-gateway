// Gateway in front of the simulated engine, for an application that tries its adapter without GPU, model nor Docker.
//
//   mvn -f prototypes/quarkus-gateway/pom.xml package
//   node benchmarks/essai-application.mjs
//
// Serves on loopback until Ctrl+C, or until benchmarks/work/ARRET exists. Tokens are fictitious. The answers are those of
// the simulator: they prove how an adapter behaves, never what a model writes. Procedure: docs/benchmarks/essai-application.md.
import { existsSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parameters, workDir } from './src/config.mjs';
import { startGateway, untilReady } from './src/gateway.mjs';
import { createSimulator } from './src/simulator.mjs';

const ID = 'essai-application';
const PORT = 18_098;
const ENGINE_PORT = 18_099;
const ENGINE_MS = 200;
const STOP = join(workDir, 'ARRET');
const MODEL = parameters.modele_simule;

/** Applications of the trial: one with every operation, one whose hourly share is a single request, one without a right. */
const SETTINGS = [
  'heimdall.clients.essai.token=jeton-fictif-essai-jeton-fictif-essai',
  'heimdall.clients.essai.operations=summary,vectors,generation,metrics',
  `heimdall.clients.essai.generation.fiche.model=${MODEL}`,
  `heimdall.clients.essai.generation.courte.model=${MODEL}`,
  'heimdall.clients.essai.generation.courte.max-total=2S',
  'heimdall.clients.quota.token=jeton-fictif-quota-jeton-fictif-quota',
  'heimdall.clients.quota.operations=summary',
  'heimdall.clients.quota.hourly-quota=1',
  'heimdall.clients.restreinte.token=jeton-fictif-restreinte-jeton-fictif-restreinte',
  'heimdall.clients.restreinte.operations=metrics',
  `heimdall.vectors.model=${MODEL}`,
  'heimdall.vectors.reference-version=0.32.0',
];

async function main() {
  const interrupted = new AbortController();
  for (const signal of ['SIGINT', 'SIGTERM']) process.once(signal, () => interrupted.abort());
  // A former request to stop does not concern this run.
  rmSync(STOP, { force: true });
  // Read from the start-up folder of the gateway.
  const folder = join(workDir, 'cwd', ID);
  mkdirSync(folder, { recursive: true });
  writeFileSync(join(folder, 'clients.properties'), `${SETTINGS.join('\n')}\n`);
  const simulator = createSimulator({ delayMs: ENGINE_MS, model: MODEL });
  const engine = await simulator.listen(ENGINE_PORT);
  let gateway;
  try {
    gateway = await startGateway({ id: ID, port: PORT, engine, model: MODEL, env: { QUARKUS_CONFIG_LOCATIONS: 'clients.properties' } });
    await untilReady(gateway.url, { timeoutMs: 60_000, pollMs: 50 });
    console.log(`Passerelle : ${gateway.url}\nMoteur simulé : ${engine}\nArrêt : Ctrl+C, ou créer benchmarks/work/ARRET`);
    while (!interrupted.signal.aborted && !existsSync(STOP)) await sleep(500);
  } finally {
    await gateway?.stop();
    await simulator.close();
  }
  console.log('Passerelle et moteur simulé arrêtés.');
}

await main();

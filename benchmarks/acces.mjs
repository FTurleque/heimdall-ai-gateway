// Check of the access to the engine (MOT-08), to replay after an update of Docker Desktop, of Ollama or of the profile.
//   node benchmarks/acces.mjs                       the project `heimdall`, from the default network of Docker
//   node benchmarks/acces.mjs <project> <network>   another project, or a probe placed on a network of your choice
// The profile must run. Exit code: 0 passed, 1 failed with the addresses reached, 2 undetermined.
import { pathToFileURL } from 'node:url';
import { checkAccess } from './src/acces.mjs';

export const exitCodeOf = ({ verdict }) => ({ réussi: 0, échoué: 1 })[verdict] ?? 2;

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [project = 'heimdall', network] = process.argv.slice(2);
  const { sondes, ...result } = await checkAccess({ project, network });
  console.log(JSON.stringify({ ...result, adresses_essayees: sondes.map(({ id }) => id) }, null, 1));
  process.exitCode = exitCodeOf(result);
}

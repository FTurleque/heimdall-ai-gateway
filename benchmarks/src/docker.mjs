// Docker as the campaigns call it: one place for the executable, the output limit and the reading of a probe.
// Nothing is pulled here: each caller passes `--pull never` or uses images that are already present.
import { execFile, spawnSync } from 'node:child_process';
import { existsSync } from 'node:fs';
import { windows } from './config.mjs';
import { resolveExecutable } from './processes.mjs';
import { errorTail } from './qualification.mjs';

const MAX_OUTPUT_BYTES = 256 * 1024 ** 2;

/** Docker at its usual installation path, never looked up through PATH; undefined when it is not there. */
export const installedDocker = () => (windows
  ? [String.raw`C:\Program Files\Docker\Docker\resources\bin\docker.exe`]
  : ['/usr/bin/docker', '/usr/local/bin/docker']).find((file) => existsSync(file));

/** Runs docker and gives its status and outputs, whatever they are. */
export const runDocker = (args, { executable = resolveExecutable('docker'), ...options } = {}) => spawnSync(executable, args, {
  encoding: 'utf8', maxBuffer: MAX_OUTPUT_BYTES, ...options,
});

/** 0 on success, the exit code on a failed run, null when no code came back (timeout, spawn failure). */
function exitStatus(error) {
  if (!error) return 0;
  return typeof error.code === 'number' ? error.code : null;
}

/** The same without blocking the event loop, for a process that must answer while a container runs. */
export const runDockerAsync = (args, { executable = resolveExecutable('docker'), timeout = 600_000, ...options } = {}) => new Promise((resolve) => {
  execFile(executable, args, { encoding: 'utf8', maxBuffer: MAX_OUTPUT_BYTES, timeout, ...options }, (error, stdout, stderr) => {
    resolve({ status: exitStatus(error), stdout, stderr });
  });
});

/** Runs docker and gives its standard output; a failure throws, unless it is allowed. */
export function docker(args, { allowFailure = false, ...options } = {}) {
  const run = runDocker(args, options);
  if (run.status !== 0 && !allowFailure) throw new Error(
    `docker ${args.slice(0, 3).join(' ')} : ${(run.stderr || run.error?.code || '').slice(-600)}`,
  );
  return run.stdout ?? '';
}

// `file` is one Compose file, or several when an override is added.
const composeArguments = ({ file, project }, args) => ['compose', ...[file].flat().flatMap((own) => ['-f', own]), '-p', project, ...args];

/** The same two forms on a Compose stack, `{ file, project }`. */
export const runCompose = (stack, args, options) => runDocker(composeArguments(stack, args), options);
export const compose = (stack, args, options) => docker(composeArguments(stack, args), options);

/**
 * Answer of `sonde.mjs` run in a container: its last line of output. Without a readable one, a null status and the cause:
 * the end of the error output without the given secrets, or the code of the failed start of docker.
 */
export function readProbe(run, secrets) {
  try {
    return JSON.parse(run.stdout.trim().split('\n').at(-1));
  } catch {
    return { statut: null, erreur: errorTail(run.stderr ?? '', secrets) || run.error?.code || 'sortie illisible' };
  }
}

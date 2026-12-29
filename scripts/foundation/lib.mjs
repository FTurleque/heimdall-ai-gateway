// Shared helpers of the foundation scripts.
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

export const REPO = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
export const TOOLS = path.join(REPO, 'tools/foundation');
export const MODULES = path.join(TOOLS, 'node_modules');
export const CACHE = path.join(REPO, '.cache');
export const VERSIONS = JSON.parse(fs.readFileSync(path.join(TOOLS, 'versions.json'), 'utf8'));

const QUIET = { OPENSPEC_TELEMETRY: '0', DO_NOT_TRACK: '1', NO_COLOR: '1' };
const isWindows = process.platform === 'win32';

export const sha256 = (data) => createHash('sha256').update(data).digest('hex');
export const importTool = (specifier) => import(pathToFileURL(path.join(MODULES, specifier)));

/**
 * Tells whether a Node.js version meets the range of tools/foundation/package.json.
 * npm is not installed at that point: only the two forms used there are read, `^a.b.c` and `>=a.b.c`.
 */
export function nodeSupported(version) {
  const range = JSON.parse(fs.readFileSync(path.join(TOOLS, 'package.json'), 'utf8')).engines.node;
  const numbers = (text) => text.split('.').map((part) => Number.parseInt(part, 10));
  const actual = numbers(version);
  return range.split('||').some((part) => {
    const match = /^(\^|>=)(\d+\.\d+\.\d+)$/.exec(part.trim());
    if (!match) throw new Error(`tools/foundation/package.json : intervalle ${part.trim()} non lu`);
    const minimum = numbers(match[2]);
    const different = minimum.findIndex((number, index) => number !== actual[index]);
    return (different === -1 || actual[different] > minimum[different]) && (match[1] === '>=' || actual[0] === minimum[0]);
  });
}

export function run(command, args, { cwd = REPO, env = {} } = {}) {
  const result = spawnSync(command, args, { cwd, env: { ...process.env, ...QUIET, ...env }, encoding: 'utf8', maxBuffer: 64 << 20 });
  return { code: result.status ?? -1, out: result.stdout ?? '', err: (result.stderr ?? '') + (result.error ? String(result.error.message) : '') };
}

export const openspec = (args, options) =>
  run(process.execPath, [path.join(MODULES, '@fission-ai/openspec/bin/openspec.js'), ...args], options);

export function archgateCommand() {
  if (process.env.ARCHGATE_BIN) return process.env.ARCHGATE_BIN;
  const local = path.join(CACHE, 'bin', isWindows ? 'archgate.exe' : 'archgate');
  return fs.existsSync(local) ? local : 'archgate';
}

export function archgateVersion() {
  const { code, out } = run(archgateCommand(), ['--version']);
  return code === 0 ? out.trim() : null;
}

/** Files below a directory, as sorted POSIX paths relative to `root`. */
export function walk(root, directory = '.') {
  const base = path.join(root, directory);
  if (!fs.existsSync(base)) return [];
  return fs.readdirSync(base, { recursive: true, withFileTypes: true })
    .filter((entry) => entry.isFile())
    .map((entry) => path.relative(root, path.join(entry.parentPath, entry.name)).split(path.sep).join('/'))
    .sort();
}

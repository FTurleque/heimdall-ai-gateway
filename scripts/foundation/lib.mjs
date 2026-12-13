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
export const WORKFLOWS = ['explore', 'propose', 'new-change', 'continue-change', 'ff-change', 'apply-change',
  'update-change', 'verify-change', 'sync-specs', 'archive-change', 'bulk-archive-change', 'onboard'];
export const SKILLS = '.claude/skills';

const QUIET = { OPENSPEC_TELEMETRY: '0', DO_NOT_TRACK: '1', NO_COLOR: '1' };
const isWindows = process.platform === 'win32';

export const sha256 = (data) => createHash('sha256').update(data).digest('hex');
export const importTool = (specifier) => import(pathToFileURL(path.join(MODULES, specifier)));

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

/**
 * Generates the OpenSpec skills of Claude Code with the pinned CLI and passes their directory to `use`.
 * The CLI also writes a shared `.agents` copy: it runs in a temporary directory so that the repository only receives SKILLS.
 */
export function withGeneratedSkills(use) {
  // XDG_CONFIG_HOME redirects the global OpenSpec configuration on every platform.
  const home = path.join(CACHE, 'openspec-home');
  fs.mkdirSync(path.join(home, 'openspec'), { recursive: true });
  const workflows = WORKFLOWS.map((name) => name.replace(/-(change|specs)$/, ''));
  fs.writeFileSync(path.join(home, 'openspec/config.json'), JSON.stringify({ featureFlags: {}, profile: 'custom', workflows }, null, 2));
  const directory = fs.mkdtempSync(path.join(CACHE, 'skills-'));
  try {
    const { code, err } = openspec(['init', '--tools', 'claude', '--scope', 'project', '--no-animation', '.'], { cwd: directory, env: { XDG_CONFIG_HOME: home } });
    if (code !== 0) throw new Error(`openspec init : ${err}`);
    return use(directory);
  } finally {
    fs.rmSync(directory, { recursive: true, force: true });
  }
}

/** OpenSpec skill files below a root. Other skills of the same folder are left alone. */
export const skillFiles = (root) => walk(root, SKILLS).filter((file) => file.startsWith(`${SKILLS}/openspec`));

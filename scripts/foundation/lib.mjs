// Shared helpers of the foundation scripts. No write happens here except through explicit callers.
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
export const MATRIX = 'docs/developer/openspec-integrations.md';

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

/** Integrations known to the pinned CLI, with the project folder each one reads. */
export async function integrations() {
  const core = await importTool('@fission-ai/openspec/dist/core/config.js');
  return core.AI_TOOLS.filter((tool) => tool.value && tool.available !== false).map((tool) => ({
    id: tool.value,
    name: tool.name,
    folder: core.installerAgent(tool.value).projectSkillsDir.split(path.sep).join('/'),
    note: tool.setupNote ? 'action requise' : '',
  }));
}

const PRESENT = { claude: 'Claude Code 2.x, skills visibles en session', codex: '', cursor: '', junie: '' };

export async function renderMatrix() {
  const tools = await integrations();
  const folders = new Set(tools.map((tool) => tool.folder));
  const rows = tools.map((tool) =>
    `| ${tool.name} | \`${tool.id}\` | ${WORKFLOWS.length} | skill | \`${tool.folder}/\` | générée${tool.note ? `, ${tool.note}` : ''} | ${PRESENT[tool.id] || 'non testée'} |`);
  return `# Matrice des intégrations OpenSpec

Fichier produit par \`scripts/foundation/setup\` à partir de la CLI OpenSpec ${VERSIONS.openspecSchemaBase.openspecVersion}. Ne pas le modifier à la main.

- ${tools.length} intégrations, ${folders.size} dossiers distincts : plusieurs outils lisent le même dossier.
- ${WORKFLOWS.length} workflows partout : ${WORKFLOWS.map((name) => `\`${name}\``).join(', ')}. Le skill d'entrée \`openspec\` s'y ajoute.
- Format unique : OpenSpec 2.x n'installe que des skills. Aucune commande \`/opsx:*\` n'est générée, pour aucun outil.
- « Générée » signifie que les fichiers existent et sont identiques à ceux de la CLI. « Non testée » signifie qu'aucun essai n'a eu lieu dans l'outil.
- « Action requise » : l'outil demande un réglage décrit par la sortie de \`openspec init\`.

| Outil | Identifiant | Workflows | Format | Chemin | Génération | Exécution |
| --- | --- | --- | --- | --- | --- | --- |
${rows.join('\n')}
`;
}

// Diagnoses and initialises the pinned governance tools.
//   setup            installs project-local tools and regenerates the OpenSpec integrations
//   setup --check    reports only; writes nothing
// Global OpenSpec, Git and assistant settings are never read for decisions nor modified.
import fs from 'node:fs';
import path from 'node:path';
import { CACHE, MATRIX, MODULES, REPO, TOOLS, VERSIONS, WORKFLOWS, archgateCommand, archgateVersion, openspec, renderMatrix, run, sha256, walk } from './lib.mjs';

const check = process.argv.includes('--check');
const isWindows = process.platform === 'win32';
let problems = 0;
const say = (state, label, detail = '') => {
  if (state === 'ÉCART') problems++;
  console.log(`${state.padEnd(6)} ${label}${detail ? ` : ${detail}` : ''}`);
};

function locate(name) {
  const { out } = isWindows ? run('where.exe', [name]) : run('which', ['-a', name]);
  return out.split(/\r?\n/).filter(Boolean);
}

function diagnose() {
  const probes = [['git', ['--version']], ['java', ['-version']], ['mvn', ['-v']], ['node', ['--version']], ['npm', ['--version']],
    ['python', ['--version']], ['uv', ['--version']], ['docker', ['--version']], ['ollama', ['--version']], ['openspec', ['--version']], ['archgate', ['--version']]];
  for (const [name, args] of probes) {
    const paths = locate(name);
    if (paths.length === 0) { say('ABSENT', name); continue; }
    const shell = isWindows && !paths[0].endsWith('.exe');
    const result = shell ? run('cmd.exe', ['/d', '/c', name, ...args]) : run(name, args);
    const version = (result.out || result.err).split(/\r?\n/).find((line) => line.trim()) ?? 'version illisible';
    const folders = new Set(paths.map((file) => path.dirname(file).toLowerCase()));
    say('INFO', name, `${version.trim()}${folders.size > 1 ? ` (${folders.size} emplacements dans PATH, le premier gagne)` : ''}`);
  }
}

const generatedFolders = () => {
  const roots = new Set();
  for (const file of run('git', ['ls-files', '-co', '--exclude-standard']).out.split('\n')) {
    const match = /^(.+\/skills|skills)\/openspec/.exec(file);
    if (match) roots.add(match[1]);
  }
  return [...roots].sort();
};
const fingerprint = () => sha256(generatedFolders().flatMap((folder) => walk(REPO, folder))
  .map((file) => `${file} ${sha256(fs.readFileSync(path.join(REPO, file)))}`).join('\n'));

function checkNodeTools() {
  const lock = JSON.parse(fs.readFileSync(path.join(TOOLS, 'package-lock.json'), 'utf8'));
  const wanted = JSON.parse(fs.readFileSync(path.join(TOOLS, 'package.json'), 'utf8')).dependencies;
  return Object.entries(wanted).filter(([name]) => {
    const manifest = path.join(MODULES, name, 'package.json');
    return !fs.existsSync(manifest) || JSON.parse(fs.readFileSync(manifest, 'utf8')).version !== lock.packages[`node_modules/${name}`].version;
  }).map(([name, version]) => `${name}@${version}`);
}

async function installArchgate() {
  const { version, source, assets } = VERSIONS.archgate;
  const asset = assets[`${process.platform}-${process.arch}`];
  if (!asset) { say('ÉCART', 'archgate', `aucune archive épinglée pour ${process.platform}-${process.arch}`); return; }
  const response = await fetch(source + asset.file);
  if (!response.ok) { say('ÉCART', 'archgate', `téléchargement refusé (${response.status})`); return; }
  const archive = Buffer.from(await response.arrayBuffer());
  if (sha256(archive) !== asset.sha256) { say('ÉCART', 'archgate', 'empreinte différente, archive rejetée'); return; }
  const target = path.join(CACHE, 'bin');
  fs.mkdirSync(target, { recursive: true });
  const file = path.join(target, asset.file);
  fs.writeFileSync(file, archive);
  // bsdtar, shipped with Windows, also reads zip archives.
  const tar = isWindows ? path.join(process.env.SystemRoot ?? 'C:/Windows', 'System32/tar.exe') : 'tar';
  const result = run(tar, ['-xf', file, '-C', target]);
  fs.rmSync(file);
  say(result.code === 0 ? 'OK' : 'ÉCART', 'archgate', `${version} dans .cache/bin, SHA-256 vérifié`);
}

diagnose();
if (Number(process.versions.node.split('.')[0]) < 22) say('ÉCART', 'node', 'version 22.22.2 ou ultérieure requise');

let missing = checkNodeTools();
if (missing.length && !check) {
  const npm = isWindows ? ['cmd.exe', ['/d', '/c', 'npm']] : ['npm', []];
  const result = run(npm[0], [...npm[1], 'ci', '--ignore-scripts', '--no-fund'], { cwd: TOOLS });
  if (result.code !== 0) console.error(result.err);
  missing = checkNodeTools();
}
say(missing.length ? 'ÉCART' : 'OK', 'outils Node épinglés', missing.join(', '));

if (archgateVersion() !== VERSIONS.archgate.version && !check) await installArchgate();
const found = archgateVersion();
say(found === VERSIONS.archgate.version ? 'OK' : 'ÉCART', 'archgate', `${found ?? 'absent'} (attendu ${VERSIONS.archgate.version})`);
if (found) {
  const list = run(archgateCommand(), ['adr', 'list']);
  say(list.code === 0 ? 'OK' : 'ÉCART', 'registre Archgate', list.code === 0 ? `${JSON.parse(list.out).length} décisions` : list.err);
}

if (missing.length === 0) {
  const matrixPath = path.join(REPO, MATRIX);
  if (!check) {
    // An isolated profile: XDG_CONFIG_HOME redirects the global OpenSpec configuration on every platform.
    const home = path.join(CACHE, 'openspec-home');
    fs.mkdirSync(path.join(home, 'openspec'), { recursive: true });
    const workflows = WORKFLOWS.map((name) => name.replace(/-(change|specs)$/, ''));
    fs.writeFileSync(path.join(home, 'openspec/config.json'), JSON.stringify({ featureFlags: {}, profile: 'custom', workflows }, null, 2));
    const before = fingerprint();
    const result = openspec(['init', '--tools', 'all', '--scope', 'project', '--no-animation', '--no-copilot-cloud', '.'], { env: { XDG_CONFIG_HOME: home } });
    say(result.code === 0 ? 'OK' : 'ÉCART', 'openspec init --tools all', result.code === 0 ? (before === fingerprint() ? 'aucune dérive' : 'fichiers mis à jour, relire le diff') : result.err);
    fs.mkdirSync(path.dirname(matrixPath), { recursive: true });
    fs.writeFileSync(matrixPath, await renderMatrix());
  }
  const upToDate = fs.existsSync(matrixPath) && fs.readFileSync(matrixPath, 'utf8') === await renderMatrix();
  say(upToDate ? 'OK' : 'ÉCART', 'matrice des intégrations', upToDate ? `${generatedFolders().length} dossiers` : 'à régénérer');
}

console.log(problems ? `\n${problems} écart(s).` : '\nEnvironnement conforme.');
process.exit(problems ? 1 : 0);

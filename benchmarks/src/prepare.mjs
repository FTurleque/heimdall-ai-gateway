import { spawnSync } from 'node:child_process';
import { existsSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { candidates, repoDir, tokenizerCache, windows } from './config.mjs';
import { findJava } from './processes.mjs';

function run(command, args, options = {}) {
  console.log(`> ${command} ${args.join(' ')}`);
  // npm and mvn are command scripts on Windows; every argument below is a constant of this repository.
  const result = spawnSync(command, args, { cwd: repoDir, stdio: 'inherit', shell: windows, ...options });
  if (result.status !== 0) throw new Error(`Échec de ${command} (${result.error?.message ?? result.status})`);
}

/** Installs the pinned candidates in ignored directories. Needs the network, uv, npm, Maven and Java 21. */
export function prepareCandidates() {
  const python = windows ? '.cache/litellm/Scripts/python.exe' : '.cache/litellm/bin/python';
  if (!existsSync(join(repoDir, python))) run('uv', ['venv', '--python', '3.13', '.cache/litellm']);
  run('uv', ['pip', 'install', '--python', python, '--require-hashes', '-r', 'benchmarks/candidates/litellm/requirements.txt']);
  if (!existsSync(join(repoDir, tokenizerCache))) run('uv', ['pip', 'install', '--python', python, '--no-deps', '--reinstall-package', 'litellm', '--require-hashes', '-r', 'benchmarks/candidates/litellm/requirements.txt']);
  run(join(repoDir, python), ['benchmarks/candidates/litellm/prepare_tokenizer.py', tokenizerCache], { shell: false });
  run('npm', ['ci', '--ignore-scripts', '--no-audit', '--no-fund'], { cwd: join(repoDir, 'benchmarks', 'candidates', 'portkey') });
  run('mvn', ['-B', '-ntp', '-q', '-f', 'prototypes/quarkus-gateway/pom.xml', 'package', '-DskipTests'], { env: { ...process.env, JAVA_HOME: dirname(dirname(findJava())) } });
  const missing = candidates.flatMap((candidate) => candidate.files).filter((file) => !existsSync(join(repoDir, file)));
  if (missing.length) throw new Error(`Fichiers absents après préparation : ${missing.join(', ')}`);
}

import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import fs from 'node:fs';
import { syncBuiltinESMExports } from 'node:module';
import { afterEach, beforeEach, mock, test } from 'node:test';
import { candidates } from '../src/config.mjs';
import { prepareCandidates } from '../src/prepare.mjs';

const files = candidates.flatMap((candidate) => candidate.files);
const isCandidateFile = (path) => files.some((file) => String(path).replaceAll('\\', '/').endsWith(file));
let commands;
let present;
let failing;

/** No command runs: each one is recorded and answers with a status, so nothing is downloaded. */
beforeEach(() => {
  commands = [];
  present = true;
  failing = null;
  mock.method(console, 'log', () => {});
  mock.method(childProcess, 'spawnSync', (command, args) => {
    if (args[0] === '-version') return { status: 0, stderr: 'openjdk version "21.0.1"' };
    commands.push([command, ...args].join(' '));
    return { status: command === failing ? 1 : 0 };
  });
  mock.method(fs, 'existsSync', (path) => (isCandidateFile(path) ? present : true));
  syncBuiltinESMExports();
});
afterEach(() => { mock.restoreAll(); syncBuiltinESMExports(); });

test('un fichier absent après la préparation est nommé', () => {
  present = false;
  assert.throws(() => prepareCandidates(), (error) => {
    assert.match(error.message, /Fichiers absents après préparation/);
    for (const file of files) assert.ok(error.message.includes(file), file);
    return true;
  });
});

test('la préparation installe des versions épinglées et réussit quand tous les fichiers existent', () => {
  prepareCandidates();
  assert.ok(commands.some((line) => line.startsWith('uv pip install') && line.includes('--require-hashes')));
  assert.ok(commands.some((line) => line.startsWith('npm ci --ignore-scripts')));
  assert.ok(commands.some((line) => line.startsWith('mvn ')));
});

test('une commande en échec arrête la préparation', () => {
  failing = 'npm';
  assert.throws(() => prepareCandidates(), /Échec de npm/);
  assert.equal(commands.some((line) => line.startsWith('mvn ')), false);
});

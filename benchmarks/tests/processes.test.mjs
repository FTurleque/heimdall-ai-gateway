import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import { syncBuiltinESMExports } from 'node:module';
import { createServer } from 'node:net';
import { mock, test } from 'node:test';
import { endOf, startProcess } from '../src/processes.mjs';

const freePort = () => new Promise((resolve) => {
  const server = createServer().listen(0, '127.0.0.1', () => {
    const { port } = server.address();
    server.close(() => resolve(port));
  });
});

const run = async (mark) => {
  const port = await freePort();
  const script = `console.log('${mark}'); require('node:http').createServer((q, r) => r.end()).listen(${port}, '127.0.0.1');`;
  const started = await startProcess({ id: 'essai-journal', file: process.execPath, args: ['-e', script], port, ready: '/' });
  await started.stop();
  return started;
};

test('la sortie d’un processus ne contient que celle de son lancement, le journal les garde toutes', async () => {
  const first = await run(`premier-${process.pid}-${Date.now()}`);
  const before = first.output().trim();
  const second = await run(`second-${process.pid}-${Date.now()}`);
  assert.match(before, /^premier-/);
  assert.match(second.output().trim(), /^second-[\d-]+$/);
});

test('la fin d’un processus nomme son signal ou son code ; un processus vivant n’en a pas', () => {
  assert.equal(endOf({ exitCode: null, signalCode: null }), null);
  assert.equal(endOf({ exitCode: null, signalCode: 'SIGKILL' }), 'signal SIGKILL');
  assert.equal(endOf({ exitCode: 0, signalCode: null }), 'code 0');
  assert.equal(endOf({ exitCode: 3, signalCode: null }), 'code 3');
});

test('un processus tué par un signal pendant son démarrage échoue avant le délai, avec sa cause', async () => {
  const { spawn } = childProcess;
  // Killed by its parent: Windows and Linux then both report a signal, not an exit code.
  mock.method(childProcess, 'spawn', (...args) => {
    const child = spawn(...args);
    child.once('spawn', () => child.kill('SIGKILL'));
    return child;
  });
  syncBuiltinESMExports();
  try {
    const startedAt = performance.now();
    await assert.rejects(startProcess({
      id: 'essai-signal', file: process.execPath, args: ['-e', 'setInterval(() => {}, 1000)'], port: await freePort(), ready: '/', timeoutMs: 8_000,
    }), /essai-signal ne démarre pas \(signal SIGKILL\)/);
    assert.ok(performance.now() - startedAt < 7_000);
  } finally {
    mock.restoreAll();
    syncBuiltinESMExports();
  }
});

test('un processus jamais prêt est arrêté au délai, avec sa durée', async () => {
  const port = await freePort();
  await assert.rejects(startProcess({
    id: 'essai-delai', file: process.execPath, args: ['-e', 'setInterval(() => {}, 1000)'], port, ready: '/', timeoutMs: 300,
  }), /essai-delai n'est pas prêt après 300 ms/);
});

test('un arrêt réussi ne laisse courir aucun minuteur', async () => {
  const timers = () => process.getActiveResourcesInfo().filter((name) => name === 'Timeout').length;
  const before = timers();
  await run('minuteur');
  assert.ok(timers() <= before, 'le minuteur de l’arrêt retient Node.js');
});

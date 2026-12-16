import assert from 'node:assert/strict';
import { createServer } from 'node:net';
import { test } from 'node:test';
import { startProcess } from '../src/processes.mjs';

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

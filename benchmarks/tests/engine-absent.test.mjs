import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import { syncBuiltinESMExports } from 'node:module';
import { mock, test } from 'node:test';
import { startEngine } from '../src/engine.mjs';

// Alone in its file: the path of an executable is looked up once per process.
test('un exécutable introuvable est signalé, sans rien démarrer', async () => {
  const spawned = mock.method(childProcess, 'spawn', () => { throw new Error('aucun processus attendu'); });
  mock.method(childProcess, 'spawnSync', () => ({ status: 1, stdout: '' }));
  syncBuiltinESMExports();
  try {
    await assert.rejects(startEngine(), /Ollama est introuvable/);
    assert.equal(spawned.mock.callCount(), 0);
  } finally {
    mock.restoreAll();
    syncBuiltinESMExports();
  }
});

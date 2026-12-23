import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { afterEach, beforeEach, test } from 'node:test';
import { workDir } from '../src/config.mjs';
import { readRaw, writeAtomically } from '../src/store.mjs';

let dir;
beforeEach(() => {
  mkdirSync(workDir, { recursive: true });
  dir = mkdtempSync(join(workDir, 'test-'));
});
afterEach(() => rmSync(dir, { recursive: true, force: true }));

test('un fichier partiel ne compte pas comme une série', () => {
  writeFileSync(join(dir, 'simule-chaud-s1-x-c1.json.partiel'), '{');
  assert.deepEqual(readRaw(dir), []);
});

test('les séries terminées se relisent dans l’ordre, sans les autres fichiers du dossier', () => {
  writeAtomically(join(dir, 'simule-chaud-s2-x-c1.json'), { serie: 2 });
  writeAtomically(join(dir, 'reel-chaud-s1-x-c1.json'), { serie: 1 });
  writeAtomically(join(dir, 'gel.json'), { corpus: 'x' });
  assert.deepEqual(readRaw(dir), [{ serie: 1 }, { serie: 2 }]);
  assert.equal(readdirSync(dir).some((name) => name.endsWith('.partiel')), false);
});

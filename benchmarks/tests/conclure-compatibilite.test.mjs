import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import path from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const SCRIPT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../docs/benchmarks/m2/conclure-compatibilite.mjs');

function run(threshold) {
  const args = [SCRIPT, '--in=absent-input.json', '--out=absent-output.json'];
  if (threshold !== undefined) args.push(`--threshold=${threshold}`);
  return spawnSync(process.execPath, args, { encoding: 'utf8' });
}

test('a threshold that is not a number in ]0, 1] stops the conclusion', () => {
  for (const threshold of ['abc', '', '0', '-0.5', '1.5', 'Infinity']) {
    const result = run(threshold);
    assert.notEqual(result.status, 0, `threshold "${threshold}" must be refused`);
    assert.match(result.stderr, /--threshold must be a number/, `threshold "${threshold}"`);
  }
});

test('the default threshold and a valid one reach the input file', () => {
  for (const threshold of [undefined, '0.999', '1']) {
    const result = run(threshold);
    assert.notEqual(result.status, 0);
    assert.doesNotMatch(result.stderr, /--threshold must be a number/, `threshold "${threshold}"`);
    assert.match(result.stderr, /ENOENT/, `threshold "${threshold}"`);
  }
});

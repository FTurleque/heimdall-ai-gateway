import assert from 'node:assert/strict';
import { test } from 'node:test';
import { portOpen } from '../src/processes.mjs';
import { reserveBlock, reservedPort } from './ports.mjs';

test('deux demandes du même bloc de ports en reçoivent deux', async () => {
  const [one, two] = await Promise.all([reserveBlock(7), reserveBlock(7)]);
  assert.notEqual(one, two);
  assert.equal(await portOpen(one), true);
  assert.equal(await portOpen(two), true);
});

test('un port réservé est fermé, hors des ports éphémères, et n’est donné qu’une fois', async () => {
  const ports = await Promise.all([reservedPort(), reservedPort(), reservedPort()]);
  assert.equal(new Set(ports).size, 3);
  for (const port of ports) {
    assert.ok(port > 20_000 && port < 32_768, String(port));
    assert.equal(await portOpen(port), false);
  }
});

import assert from 'node:assert/strict';
import { test } from 'node:test';
import { serverTimings } from '../src/timing.mjs';

test("les durées de l'en-tête Server-Timing se lisent par nom", () => {
  assert.deepEqual(serverTimings('queue;dur=12.6, engine;dur=3'), { queue: 12.6, engine: 3 });
});

test('un en-tête absent ou sans durée ne donne aucune valeur', () => {
  assert.deepEqual(serverTimings(null), {});
  assert.deepEqual(serverTimings('cache, queue;dur='), {});
});

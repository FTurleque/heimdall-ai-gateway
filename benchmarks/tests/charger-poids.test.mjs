// The copy of one model from the model directory of the host to the volume of the engine, under both manifest layouts.
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { after, test } from 'node:test';
import { repoDir, workDir } from '../src/config.mjs';

const SCRIPT = join(repoDir, 'prototypes/quarkus-gateway/deploiement/charger-poids.mjs');
const root = join(workDir, `test-charger-poids-${process.pid}`);
after(() => rmSync(root, { recursive: true, force: true }));

const write = (file, content) => {
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, content);
};
const manifestOf = (digest) => JSON.stringify({ config: { digest: `sha256:${digest}c` }, layers: [{ digest: `sha256:${digest}l` }] });

/** A model directory that holds `model` under one layout, with its two blobs. */
function store(name, layout, model, digest) {
  const directory = join(root, name);
  write(join(directory, layout, 'library', ...model.split(':')), manifestOf(digest));
  for (const suffix of ['c', 'l']) write(join(directory, 'blobs', `sha256-${digest}${suffix}`), `${digest}${suffix}`);
  return directory;
}
const load = (source, target, model) => spawnSync(process.execPath, [SCRIPT, source, target, model], { encoding: 'utf8' });
const manifestIn = (target, model) => join(target, 'manifests/registry.ollama.ai/library', ...model.split(':'));

for (const [layout, label] of [['manifests/registry.ollama.ai', 'ancienne'], ['manifests-v2/ollama.com', 'nouvelle']]) {
  test(`la disposition ${label} du dossier de modèles est copiée là où le moteur de l’image la lit`, () => {
    const source = store(`source-${label}`, layout, 'modele:1', label.slice(0, 3));
    const target = join(root, `cible-${label}`);
    const run = load(source, target, 'modele:1');
    assert.equal(run.status, 0, run.stderr);
    assert.equal(readFileSync(manifestIn(target, 'modele:1'), 'utf8'), manifestOf(label.slice(0, 3)));
    assert.equal(readFileSync(join(target, 'blobs', `sha256-${label.slice(0, 3)}l`), 'utf8'), `${label.slice(0, 3)}l`);
  });
}

test('sous les deux dispositions, la nouvelle est retenue', () => {
  const source = store('source-double', 'manifests/registry.ollama.ai', 'modele:1', 'vieux');
  store('source-double', 'manifests-v2/ollama.com', 'modele:1', 'neuf');
  const target = join(root, 'cible-double');
  assert.equal(load(source, target, 'modele:1').status, 0);
  assert.equal(readFileSync(manifestIn(target, 'modele:1'), 'utf8'), manifestOf('neuf'));
});

test('un modèle absent arrête la copie en le nommant, sans rien écrire', () => {
  const source = store('source-absent', 'manifests/registry.ollama.ai', 'autre:1', 'aaa');
  const target = join(root, 'cible-absente');
  const run = load(source, target, 'modele:1');
  assert.notEqual(run.status, 0);
  assert.match(run.stderr, /modele:1 absent/);
  assert.equal(existsSync(target), false);
});

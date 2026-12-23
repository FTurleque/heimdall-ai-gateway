import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { basename, dirname, join, relative, resolve } from 'node:path';
import { test } from 'node:test';
import { pathToFileURL } from 'node:url';
import { benchDir } from '../src/corpus.mjs';

const sourceDir = join(benchDir, 'src');
const studyDir = join(benchDir, '../docs/benchmarks/m2');
const scriptsOf = (dir, options) => readdirSync(dir, options).filter((name) => name.endsWith('.mjs')).map((name) => join(dir, name));
const modules = scriptsOf(sourceDir, { recursive: true });
const entries = [...scriptsOf(benchDir), ...scriptsOf(studyDir)];

/** Relative static imports of a script: the file and the names it asks for. */
const importsOf = (file) => [...readFileSync(file, 'utf8').matchAll(/^import\s+(?:\{([^}]*)\}\s+from\s+)?'(\.[^']+)';/gm)]
  .map(([, names = '', path]) => ({
    file: resolve(dirname(file), path), names: names.split(',').map((name) => name.trim().split(' as ')[0]).filter(Boolean),
  }));

// An entry script starts a campaign when it is imported: its imports are resolved one by one, without running it.
test('chaque script trouve dans src/ les noms qu’il importe', async () => {
  assert.ok(entries.length >= 8);
  for (const entry of [...entries, ...modules]) {
    for (const { file, names } of importsOf(entry)) {
      const available = await import(pathToFileURL(file));
      for (const name of names) assert.ok(name in available, `${basename(entry)} : ${name} absent de ${basename(file)}`);
    }
  }
});

test('un module de src/ n’importe aucun script d’entrée', () => {
  for (const module of modules) {
    for (const { file } of importsOf(module)) assert.equal(
      relative(sourceDir, file).startsWith('..'), false, `${basename(module)} importe ${file}`,
    );
  }
});

test('le chemin du jar de la passerelle a une seule définition', () => {
  const holders = [...entries, ...modules].filter((file) => readFileSync(file, 'utf8').includes('prototypes/quarkus-gateway/target'));
  assert.deepEqual(holders.map((file) => basename(file)), ['config.mjs']);
});

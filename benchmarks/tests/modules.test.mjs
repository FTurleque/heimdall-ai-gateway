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

/** Shared helpers of the bench, with the only module that defines each. */
const SHARED = {
  withEngine: 'engine.mjs', engineState: 'engine.mjs', startEngineProcess: 'engine.mjs', requireModel: 'engine.mjs', attempt: 'bornes.mjs',
  requireEngineState: 'engine.mjs', withGateways: 'reglages.mjs', seriesOfSettings: 'reglages.mjs', formsOf: 'reglages.mjs', alternate: 'bornes.mjs',
  jarDigest: 'gateway.mjs', applicationDigest: 'gateway.mjs', endOf: 'processes.mjs',
};
/** Scripts whose engine does not live as `withEngine` runs it: kept across commands, restarted, or stopped by a signal. */
const OWN_CYCLE = ['delegation.mjs', 'essai-system.mjs', 'h10.mjs', 'recette-argos.mjs'];

/** Names declared at the top level of a source. */
const declared = (source) => [...source.matchAll(/^(?:export\s+)?(?:async\s+)?(?:function\*?|const|let|class)\s+(\w+)/gm)].map(([, name]) => name);
const sources = [...entries, ...modules].map((file) => ({ name: basename(file), source: readFileSync(file, 'utf8') }));
const holdersOf = (helper, files) => files.filter(({ source }) => declared(source).includes(helper)).map(({ name }) => name);
const startersIn = (files) => files.filter(({ source }) => /\bstartEngineProcess\b/.test(source)).map(({ name }) => name).sort();

test('chaque utilitaire commun a une seule définition ; une copie se voit', () => {
  for (const [helper, module] of Object.entries(SHARED)) {
    assert.deepEqual(holdersOf(helper, sources), [module], helper);
    for (const copy of [`async function ${helper}(url) {}`, `const ${helper} = async () => {};`, `export const ${helper} = 1;`]) {
      assert.deepEqual(holdersOf(helper, [...sources, { name: 'copie.mjs', source: copy }]), [module, 'copie.mjs'], copy);
    }
  }
});

test('seuls les scripts au cycle différent démarrent un moteur sans withEngine', () => {
  const allowed = [...OWN_CYCLE, 'engine.mjs'].sort();
  assert.deepEqual(startersIn(sources), allowed);
  const copy = { name: 'h99.mjs', source: "import { startEngineProcess } from './src/engine.mjs';" };
  assert.deepEqual(startersIn([...sources, copy]), [...allowed, 'h99.mjs'].sort());
});

test('les deux réglages de H-39 passent par l’assemblage commun', () => {
  const { source } = sources.find(({ name }) => name === 'h39.mjs');
  assert.match(source, /seriesOfSettings\(/);
  assert.match(source, /realSeries\(\{[^}]*settings: settingsOf\(REAL_BOUNDS\)/);
  assert.match(source, /withGateways\(settingsOf\(SIMULATED_BOUNDS\)/);
  assert.match(source, /measureSettings\(gateways, Object\.entries\(CASES\)/);
});

test('un script qui publie un résultat ne garde pas ses propres attentes', () => {
  for (const { name, source } of sources.filter(({ name: file }) => ['h25.mjs', 'h40.mjs'].includes(file))) {
    assert.ok(!declared(source).includes('unexpected'), name);
  }
});

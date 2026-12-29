import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { test } from 'node:test';
import { repoDir } from '../src/config.mjs';

const composeFile = readFileSync(join(repoDir, 'prototypes/quarkus-gateway/deploiement/compose.yaml'), 'utf8').replaceAll('\r\n', '\n');
const recipe = readFileSync(join(repoDir, 'benchmarks/h10.mjs'), 'utf8').replaceAll('\r\n', '\n');

/** Blocks that start at one indentation: their name, their anchor and their lines. The bench has no YAML parser. */
function blocksAt(text, indentation) {
  const heading = new RegExp(`^ {${indentation}}([\\w-]+):(?: &([\\w-]+))?\\s*$`);
  const blocks = [];
  for (const line of text.split('\n').filter((own) => own.trim() && !own.trim().startsWith('#'))) {
    const [, name, anchor] = heading.exec(line) ?? [];
    if (name) blocks.push({ name, anchor, lines: [] });
    else if (line.search(/\S/) <= indentation) blocks.push({ name: null, lines: [] });
    else blocks.at(-1)?.lines.push(line);
  }
  return blocks.filter(({ name }) => name);
}

const LOGGING = /^( +)logging:\n\1 {2}driver: json-file\n\1 {2}options:\n\1 {4}max-size: "10m"\n\1 {4}max-file: "3"$/m;

/** Services whose log is not bounded at 10 MiB and three files (DPL-04), by themselves or by an anchor they merge. */
function unbounded(text) {
  const top = blocksAt(text, 0);
  const anchors = new Map(top.filter(({ anchor }) => anchor).map((block) => [block.anchor, block]));
  const bounded = ({ lines }) => {
    if (lines.some((line) => /^\s+logging:/.test(line))) return LOGGING.test(lines.join('\n'));
    const merged = lines.filter((line) => line.trim().startsWith('<<:')).flatMap((line) => [...line.matchAll(/\*([\w-]+)/g)].map(([, name]) => name));
    return merged.some((name) => anchors.has(name) && bounded(anchors.get(name)));
  };
  const services = blocksAt(top.find(({ name }) => name === 'services').lines.join('\n'), 2);
  return { services: services.map(({ name }) => name), missing: services.filter((service) => !bounded(service)).map(({ name }) => name) };
}

test('DPL-04-S1 : chaque service du Compose borne ses journaux à trois fichiers de 10 Mio', () => {
  const { services, missing } = unbounded(composeFile);
  assert.deepEqual(services.toSorted(), [
    'chargement-poids', 'heimdall', 'heimdall-cloud-actif', 'heimdall-sans-client', 'heimdall-sim', 'ollama', 'ollama-cloud-actif', 'simulateur',
  ]);
  assert.deepEqual(missing, []);
});

test('DPL-04-S1 : une borne retirée, relâchée ou non héritée se voit', () => {
  const every = unbounded(composeFile).services;
  const changed = (from, to) => {
    const text = composeFile.replace(from, to);
    assert.notEqual(text, composeFile, String(from));
    return unbounded(text).missing;
  };
  assert.deepEqual(changed(/ {2}logging:\n(?: {4}.*\n)+/, ''), every);
  assert.deepEqual(changed('max-size: "10m"', 'max-size: "100m"'), every);
  assert.deepEqual(changed(/ {6}max-file: "3"\n/, ''), every);
  assert.deepEqual(changed('  simulateur:\n    <<: *durcissement\n', '  simulateur:\n'), ['simulateur']);
  assert.deepEqual(changed('  ollama:\n', '  ollama:\n    logging:\n      driver: none\n'), ['ollama']);
});

test('la recette cherche une fuite après le retour à la version précédente', () => {
  const at = (text) => { const found = recipe.indexOf(text); assert.notEqual(found, -1, text); return found; };
  assert.ok(at('await previousVersion(p') < at('= leakScan('));
  assert.equal(recipe.slice(at('= leakScan(')).search(/await (?:summarize|call)\(/), -1);
});

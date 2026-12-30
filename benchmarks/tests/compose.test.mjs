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
    'chargement-poids', 'heimdall', 'heimdall-cloud-actif', 'heimdall-sans-client', 'heimdall-sim', 'ollama', 'ollama-cloud-actif', 'relais',
    'relais-negatif', 'relais-sim', 'simulateur',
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

// --- Topology of the profile (ARCH-016) ---------------------------------------------------------------------------

const top = blocksAt(composeFile, 0);
const section = (name) => blocksAt(top.find((block) => block.name === name).lines.join('\n'), 2);
const services = new Map(section('services').map((block) => [block.name, block.lines.join('\n')]));
const networks = new Map(section('networks').map((block) => [block.name, block.lines.join('\n')]));
const RELAYS = ['relais', 'relais-sim', 'relais-negatif'];
const listOf = (text, key) => new RegExp(`^ {4}${key}: \\[(.*)\\]$`, 'm').exec(text)?.[1].split(', ').map((item) => item.replaceAll('"', '')) ?? [];

test('MOT-08 : le moteur n’est que sur le réseau d’inférence, sans port publié', () => {
  for (const name of ['ollama', 'ollama-cloud-actif']) {
    assert.deepEqual(listOf(services.get(name), 'networks'), ['inference'], name);
    assert.doesNotMatch(services.get(name), /^ {4}(ports|network_mode):/m, name);
  }
});

test('ARCH-016 : les réseaux de la passerelle et du moteur sont internes, à pont sans adresse', () => {
  for (const name of ['clients', 'inference']) {
    assert.match(networks.get(name), /^ {4}internal: true$/m, name);
    assert.match(networks.get(name), /gateway_mode_ipv4: isolated$/m, name);
  }
  assert.doesNotMatch(networks.get('acces'), /internal/);
  assert.match(networks.get('acces'), /enable_ip_masquerade: "false"/);
});

test('ARCH-016 : seuls les relais quittent les réseaux internes et publient, sur la boucle locale', () => {
  for (const [name, text] of services) {
    const relay = RELAYS.includes(name);
    assert.equal(listOf(text, 'networks').includes('acces'), relay, name);
    const published = listOf(text, 'ports');
    assert.equal(published.length > 0, relay, name);
    assert.ok(published.every((port) => port.startsWith('127.0.0.1:')), name);
  }
});

test('ARCH-016 : le relais livré a une destination unique et fixe, et le port de la passerelle', () => {
  const relay = services.get('relais');
  assert.deepEqual(listOf(relay, 'command'), ['node', '/outil/relais.mjs', '8085', 'heimdall', '8085']);
  assert.deepEqual(listOf(relay, 'ports'), ['127.0.0.1:8085:8085']);
  assert.deepEqual(listOf(relay, 'networks'), ['acces', 'clients']);
  assert.doesNotMatch(relay, /profiles:|environment:|secrets:/);
  // Starting the gateway alone, as the operator does it, starts the relay with it.
  assert.match(services.get('heimdall'), /relais:\n {8}condition: service_started/);
});

test('ARCH-016 : les relais de la recette ont aussi des destinations fixes, sur la boucle locale', () => {
  const expected = {
    'relais-sim': {
      profile: 'simulateur', command: ['node', '/outil/relais.mjs', '8086', 'heimdall-sim', '8085', '11600', 'simulateur', '11600'],
      ports: ['127.0.0.1:8086:8086', '127.0.0.1:11600:11600'],
    },
    'relais-negatif': {
      profile: 'negatif', command: ['node', '/outil/relais.mjs', '18087', 'heimdall-sans-client', '8085', '18088', 'heimdall-cloud-actif', '8085'],
      ports: ['127.0.0.1:18087:18087', '127.0.0.1:18088:18088'],
    },
  };
  for (const [name, { profile, command, ports }] of Object.entries(expected)) {
    const relay = services.get(name);
    assert.deepEqual(listOf(relay, 'profiles'), [profile], name);
    assert.deepEqual(listOf(relay, 'command'), command, name);
    assert.deepEqual(listOf(relay, 'ports'), ports, name);
    assert.deepEqual(listOf(relay, 'networks'), ['acces', 'clients'], name);
  }
});

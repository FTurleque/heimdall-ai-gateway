// Proves that the foundation checks detect a defect. Each case changes an isolated copy of the working tree.
import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { after, before, test } from 'node:test';
import { evaluateEdit } from '../../../.claude/hooks/rules-paths.mjs';
import { REPO, nodeSupported } from '../lib.mjs';

const COPY = path.join(REPO, '.cache', 'negative-copy');
const git = (args, cwd = COPY) => execFileSync('git', args, { cwd, encoding: 'utf8', maxBuffer: 2 ** 26 });

function verify(check, env = {}) {
  const result = spawnSync(process.execPath, [path.join(REPO, 'scripts/foundation/verify.mjs'), `--root=${COPY}`, `--only=${check}`], { encoding: 'utf8', env: { ...process.env, ...env } });
  return { code: result.status, output: result.stdout + result.stderr };
}

before(() => {
  fs.rmSync(COPY, { recursive: true, force: true });
  for (const file of git(['ls-files', '-z', '--cached', '--others', '--exclude-standard'], REPO).split('\0').filter(Boolean)) {
    if (!fs.existsSync(path.join(REPO, file))) continue;
    fs.mkdirSync(path.dirname(path.join(COPY, file)), { recursive: true });
    fs.copyFileSync(path.join(REPO, file), path.join(COPY, file));
  }
  git(['init', '-q', '-b', 'copy']);
  git(['add', '-A']);
  git(['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false', 'commit', '-q', '--no-verify', '-m', 'copy']);
  git(['update-ref', 'refs/remotes/origin/main', 'HEAD']);
});
after(() => fs.rmSync(COPY, { recursive: true, force: true }));

const CHECKS = ['schema', 'changes', 'registry', 'rules', 'mermaid', 'links', 'traceability', 'openapi', 'configuration', 'versions', 'images', 'privacy', 'eol'];

test('la copie intacte passe', () => {
  const { code, output } = verify(CHECKS.join(','));
  assert.equal(code, 0, output);
});

test('versions nomme la version lue', () => {
  const { code, output } = verify('versions');
  assert.equal(code, 0, output);
  const [, version] = /^ {2}version: (\S+)$/m.exec(fs.readFileSync(path.join(COPY, CONTRACT), 'utf8'));
  assert.match(output, new RegExp(`OK\\s+versions : ${version.replaceAll('.', String.raw`\.`)}, `));
});

test('traceability compte les tests nommés de la matrice', () => {
  const { code, output } = verify('traceability');
  assert.equal(code, 0, output);
  assert.match(output, /OK\s+traceability : [1-9]\d* exigences, [1-9]\d* tests nommés/);
});

for (const [version, supported] of [['24.14.9', false], ['24.15.0', true], ['24.24.0', true], ['25.0.0', false], ['25.9.1', false], ['26.0.0', true], ['27.1.0', true]]) {
  test(`Node.js ${version} : ${supported ? 'accepté' : 'refusé'}`, () => assert.equal(nodeSupported(version), supported));
}

const ADR1 = 'docs/architecture/adr/ARCH-003-reprise-jusqu-a-m1.md';
const replace = (from, to) => (text) => {
  assert.ok(typeof from === 'string' ? text.includes(from) : from.test(text), `motif introuvable : ${from}`);
  return text.replace(from, to);
};

const DOCKERFILE = 'prototypes/quarkus-gateway/Dockerfile';
const COMPOSE = 'prototypes/quarkus-gateway/deploiement/compose.yaml';
const PROPERTIES = 'prototypes/quarkus-gateway/src/main/resources/application.properties';
const OPERATIONS = 'docs/etude/exploitation.md';
const CONTRACT = 'docs/api/heimdall.yaml';
const SERVICE_POM = 'prototypes/quarkus-gateway/pom.xml';
/** Version of the project itself: two spaces of indentation, unlike those of a parent, a plugin or a dependency. */
const PROJECT_VERSION = /^ {2}<version>[^<]+<\/version>$/m;
const CLIENT_POM = 'prototypes/java-client/pom.xml';
const MATRIX = 'docs/project/TRACEABILITY.md';
const CONTROLS = '.github/workflows/controles.yml';
const PLANNED = '.github/workflows/planifie.yml';
const PINNED = 'tools/foundation/versions.json';
const JDK = /java-version: "[^"]+"/;
/** Same as a declared difference of JDK, between the version of the workflows and another one. */
const withJdkGap = (workflows) => (text) => JSON.stringify({ ...JSON.parse(text), jdkGap: { workflows, image: '21.0.99+1', reason: 'Essai' } });
const MAX_WAIT_MISSING = /- HEIMDALL_MAX_WAIT \(heimdall\.admission\.max-wait\) : absente de la section/;

/**
 * [name, check, file, change, message]: the change receives the text and returns the defective one; null deletes the file.
 * The optional message is what the output must name.
 */
const CASES = [
  ['gabarit du schéma introuvable', 'schema', 'openspec/schemas/detailed-uml/schema.yaml', replace('template: proposal.md', 'template: absent.md')],
  ['exigence sans SHALL', 'changes', 'openspec/specs/gateway-evaluation/spec.md', (text) => text.replace(/SHALL NOT|SHALL/g, 'peut')],
  ['statut différent de l’index', 'rules', ADR1, replace('Statut : Accepté', 'Statut : Proposé')],
  ['décision hors du registre', 'rules', 'docs/adr/ADR-0099-doublon.md', () => '# ADR-0099 — Doublon\n'],
  ['référence vers une décision absente', 'rules', ADR1, (text) => `${text}\nVoir ARCH-099.\n`],
  ['référence à l’ancienne numérotation', 'rules', ADR1, (text) => `${text}\nVoir ADR-0001.\n`],
  ['document étranger au registre', 'rules', 'docs/architecture/adr/README.md', () => '# Index\n'],
  ['règles supprimées', 'rules', 'docs/architecture/adr/GEN-002-registre-unique-et-gabarits.rules.ts', () => 'export default { rules: {} } satisfies RuleSet;\n'],
  ['diagramme Mermaid invalide', 'mermaid', 'docs/architecture/arc42/05-vue-blocs.md', replace('```mermaid\n', '```mermaid\nflowchart LR\n  A[[[ --> \n')],
  ['lien relatif rompu', 'links', 'README.md', (text) => `${text}\n[absent](docs/absent.md)\n`],
  ['exigence absente de la matrice', 'traceability', 'docs/project/TRACEABILITY.md', replace(/^\| `gateway-evaluation`.*EVAL-01.*\n/m, '')],
  ['statut prouvé sans preuve', 'traceability', 'docs/project/TRACEABILITY.md', replace(/^(\| `gateway-evaluation`.*EVAL-01.*\| )[^|]+(\| prouvé \|)$/m, '$1— $2')],
  ['classe de test inexistante', 'traceability', MATRIX, replace('| `BodyLimitTest`, ', '| `BodyLimitAbsentTest`, '), /ENT-01 .* : test BodyLimitAbsentTest introuvable/],
  ['fichier de test inexistant', 'traceability', MATRIX, replace('| `benchmarks/h10.mjs` (DPL-01)', '| `benchmarks/h99.mjs` (DPL-01)'), /DPL-01 .* : test benchmarks\/h99\.mjs introuvable/],
  ['contrôle inconnu de verify', 'traceability', MATRIX, replace('`verify --only=images`', '`verify --only=imagse`'), /DPL-02 .* : test verify --only=imagse de forme inconnue/],
  ['contrôle nommé comme une propriété héritée', 'traceability', MATRIX, replace('`verify --only=images`', '`verify --only=constructor`'), /DPL-02 .* : test verify --only=constructor de forme inconnue/],
  ['commande inconnue', 'traceability', MATRIX, replace('| `run controles` |', '| `run controle` |'), /EVAL-08 .* : test run controle de forme inconnue/],
  ['colonne « Test » en texte libre', 'traceability', MATRIX, replace('| `run controles` |', '| essai manuel |'), /EVAL-08 .* : colonne « Test » illisible/],
  ['test d’un dépôt inconnu', 'traceability', MATRIX, replace('`FournisseurModeleParTacheTest` (ARGOS)', '`FournisseurModeleParTacheTest` (AUTRE)'), /Réversibilité : test FournisseurModeleParTacheTest introuvable/],
  ['statut prouvé sans test nommé', 'traceability', MATRIX, replace('| `run controles` |', '| — |'), /EVAL-08 .* : statut prouvé sans test nommé/],
  ['scénario absent de sa ligne', 'traceability', MATRIX, replace('EVAL-01-S1', 'EVAL-01-S9'), /gateway-evaluation › EVAL-01 .* : scénario EVAL-01-S1 absent/],
  ['statut inconnu', 'traceability', MATRIX, replace(/^(\| `gateway-evaluation`.*EVAL-01.*\| )prouvé( \|)$/m, '$1fini$2'), /EVAL-01 .* : statut inconnu fini/],
  ['ligne incomplète', 'traceability', MATRIX, (text) => `${text}\n| \`fictive\` | x | courte |\n`, /lignes pour \d+ exigences[\s\S]*`fictive` courte : dix colonnes renseignées attendues/],
  ['tâche absente du backlog', 'traceability', MATRIX, replace(/^(\| `gateway-evaluation`.*EVAL-01.*)H-\d{2}/m, '$1H-99'), /EVAL-01 .* : H-99 absent du backlog/],
  ['capacité absente du contexte', 'traceability', 'openspec/config.yaml', (text) => text.replaceAll('token-rotation', 'rotation'), /capacité token-rotation absente de la carte des parties/],
  ['exemple OpenAPI contraire au contrat', 'openapi', 'docs/api/heimdall.yaml', replace('additionalProperties: false', 'additionalProperties: true')],
  ['empreinte retirée du Dockerfile', 'images', DOCKERFILE, replace(/@sha256:[0-9a-f]{64}/, ''), /quarkus-gateway\/Dockerfile : image eclipse-temurin:/],
  ['étiquette flottante du Dockerfile', 'images', DOCKERFILE, replace(/eclipse-temurin:[^@]+/, 'eclipse-temurin:21-jre'), /quarkus-gateway\/Dockerfile : image eclipse-temurin:21-jre@/],
  ['empreinte retirée du Compose', 'images', COMPOSE, replace(/(ollama\/ollama:[\d.]+)@sha256:[0-9a-f]{64}/, '$1'), /deploiement\/compose\.yaml : image ollama\/ollama:/],
  ['version du moteur laissée à une variable', 'images', COMPOSE, replace(/ollama\/ollama:[\d.]+/, 'ollama/ollama:${HEIMDALL_OLLAMA_VERSION:-0.40.21}'), /deploiement\/compose\.yaml : image ollama\/ollama:/],
  ['image sous un commentaire continué', 'images', DOCKERFILE, (text) => `${text}# note \\\nFROM alpine:latest\n`, /image alpine:latest/],
  ['images de deux montages de construction', 'images', DOCKERFILE, (text) => `${text}RUN --mount=type=bind,from=alpine:3 --mount=from=busybox,target=/b true\n`, /image alpine:3 [\s\S]*image busybox /],
  ['directive de syntaxe flottante', 'images', DOCKERFILE, (text) => `# syntax = docker/dockerfile:1\n${text}`, /image docker\/dockerfile:1 /],
  ['Dockerfile en ligne', 'images', COMPOSE, replace('    dockerfile: Dockerfile\n', '    dockerfile_inline: "FROM alpine:latest"\n'), /Dockerfile en ligne non contrôlé/],
  ['autre fichier Compose', 'images', 'deploiement/docker-compose-prod.yml', () => 'services:\n  essai:\n    image: alpine:latest\n', /docker-compose-prod\.yml : image alpine:latest/],
  ['variable retirée de la page', 'configuration', OPERATIONS, replace(/^\| `HEIMDALL_MAX_WAIT`.*\n/m, ''), MAX_WAIT_MISSING],
  ['variable en commentaire HTML', 'configuration', OPERATIONS, replace(/^(\| `HEIMDALL_MAX_WAIT`.*)$/m, '<!--\n$1\n-->'), MAX_WAIT_MISSING],
  ['variable dans un bloc de code', 'configuration', OPERATIONS, replace(/^(\| `HEIMDALL_MAX_WAIT`.*)$/m, '```text\n$1\n```'), MAX_WAIT_MISSING],
  ['clé fausse', 'configuration', OPERATIONS, replace('| `HEIMDALL_MAX_WAIT` | `heimdall.admission.max-wait` |', '| `HEIMDALL_MAX_WAIT` | `heimdall.admission.max-total` |'), MAX_WAIT_MISSING],
  ['variable de la page inconnue du fichier', 'configuration', OPERATIONS, replace(/^(\| `HEIMDALL_PORT`.*\n)/m, '$1| `HEIMDALL_FICTIVE` | `heimdall.fictive` | — | — |\n'), /- HEIMDALL_FICTIVE \(heimdall\.fictive\) : inconnue de /],
  ['variable seulement dans une ligne commentée du fichier', 'configuration', PROPERTIES, replace(/^heimdall\.admission\.max-wait=/m, '# $&'), /- HEIMDALL_MAX_WAIT \(heimdall\.admission\.max-wait\) : inconnue de /],
  ['aucune variable relevée', 'configuration', PROPERTIES, (text) => text.replaceAll('${HEIMDALL_', '${AUTRE_'), /- aucune variable HEIMDALL_\* relevée dans /],
  ['version du service différente', 'versions', SERVICE_POM, replace(PROJECT_VERSION, '  <version>99.0.0</version>'), /- prototypes\/quarkus-gateway\/pom\.xml : version 99\.0\.0, différente de \d+\.\d+\.\d+ dans docs\/api\/heimdall\.yaml/],
  ['version du client différente', 'versions', 'prototypes/java-client/pom.xml', replace(PROJECT_VERSION, '  <version>99.0.0</version>'), /prototypes\/java-client\/pom\.xml : version 99\.0\.0, différente de \d+\.\d+\.\d+ dans docs\/api\/heimdall\.yaml/],
  ['version du contrat différente', 'versions', CONTRACT, replace(/^ {2}version: .+$/m, '  version: 99.0.0'), /prototypes\/quarkus-gateway\/pom\.xml : version \d+\.\d+\.\d+, différente de 99\.0\.0 dans docs\/api\/heimdall\.yaml/],
  ['service sans version propre', 'versions', SERVICE_POM, replace(PROJECT_VERSION, ''), /quarkus-gateway\/pom\.xml : aucune version lisible/],
  ['version héritée d’un parent', 'versions', SERVICE_POM, (text) => {
    const [version] = PROJECT_VERSION.exec(text);
    return text.replace(version, `  <parent><groupId>g</groupId><artifactId>a</artifactId>${version.trim()}</parent>`);
  }, /quarkus-gateway\/pom\.xml : aucune version lisible/],
  ['version du service en commentaire', 'versions', SERVICE_POM, replace(PROJECT_VERSION, '<!--$&-->'), /quarkus-gateway\/pom\.xml : aucune version lisible/],
  ['version du service laissée à une variable', 'versions', SERVICE_POM, replace(PROJECT_VERSION, '  <version>${revision}</version>'), /quarkus-gateway\/pom\.xml : aucune version lisible/],
  ['pom.xml illisible', 'versions', SERVICE_POM, replace('</project>', ''), /quarkus-gateway\/pom\.xml : aucune version lisible/],
  ['contrat sans version', 'versions', CONTRACT, replace(/^ {2}version: .+$/m, ''), /heimdall\.yaml : aucune version lisible/],
  ['version du contrat lue comme un nombre', 'versions', CONTRACT, replace(/^ {2}version: .+$/m, '  version: 0.9'), /heimdall\.yaml : aucune version lisible/],
  ['JDK d’un workflow différent de celui de l’image', 'versions', CONTROLS, replace(JDK, 'java-version: "21.0.99+1"'), /controles\.yml : JDK 21\.0\.99\+1, différent de [\d.+]+ dans prototypes\/quarkus-gateway\/Dockerfile, sans justification/],
  ['JDK de l’image différent de celui des workflows', 'versions', DOCKERFILE, replace(/eclipse-temurin:[\d.]+_\d+/, 'eclipse-temurin:21.0.99_1'), /publication\.yml : JDK [\d.+]+, différent de 21\.0\.99\+1 /],
  ['JDK d’un workflow sans numéro de construction', 'versions', CONTROLS, replace(JDK, 'java-version: "21"'), /controles\.yml : version du JDK illisible/],
  ['JDK de l’image illisible', 'versions', DOCKERFILE, replace(/eclipse-temurin:[\d.]+_\d+/, 'eclipse-temurin:21'), /quarkus-gateway\/Dockerfile : version du JDK illisible/],
  ['justification d’un écart de JDK qui n’existe pas', 'versions', PINNED, withJdkGap('21.0.98+1'), /versions\.json : justification d'un écart de JDK absent/],
  ['version de Dependency-Check différente', 'versions', CLIENT_POM, replace(/(<dependency-check\.version>)[^<]+/, '$199.0.0'), /java-client\/pom\.xml : Dependency-Check 99\.0\.0, différent de [\d.]+ dans prototypes\/quarkus-gateway\/pom\.xml/],
  ['Dependency-Check absent d’un module', 'versions', CLIENT_POM, replace('<artifactId>dependency-check-maven</artifactId>', '<artifactId>autre</artifactId>'), /java-client\/pom\.xml : aucune version de Dependency-Check lisible/],
  ['version de Dependency-Check dans un workflow', 'versions', PLANNED, replace('org.owasp:dependency-check-maven', 'org.owasp:dependency-check-maven:13.1.0'), /planifie\.yml : version de Dependency-Check écrite hors des pom\.xml/],
  ['profil de Dependency-Check renommé', 'versions', CLIENT_POM, replace('<id>dependency-check</id>', '<id>autre</id>'), /java-client\/pom\.xml : aucune version de Dependency-Check lisible/],
  ['version de Dependency-Check forcée par un workflow', 'versions', PLANNED, replace('-Pdependency-check ', '-Pdependency-check -Ddependency-check.version=12.2.2 '), /planifie\.yml : version de Dependency-Check écrite hors des pom\.xml/],
  ['chemin personnel publié', 'privacy', 'docs/project/STATUS.md', (text) => `${text}\n${['C:', 'Users', 'prenom', 'projet'].join('\\')}\n`],
  ['chemin personnel dans un skill', 'privacy', '.claude/skills/heimdall-verification/SKILL.md', (text) => `${text}\n${['C:', 'Users', 'prenom', 'projet'].join('\\')}\n`],
];

test('versions accepte un écart de JDK justifié', () => {
  const originals = [DOCKERFILE, PINNED].map((file) => [path.join(COPY, file), fs.readFileSync(path.join(COPY, file), 'utf8')]);
  const [, workflows] = /java-version: "([^"]+)"/.exec(fs.readFileSync(path.join(COPY, CONTROLS), 'utf8'));
  const changes = [replace(/eclipse-temurin:[\d.]+_\d+/, 'eclipse-temurin:21.0.99_1'), withJdkGap(workflows)];
  originals.forEach(([target, text], index) => fs.writeFileSync(target, changes[index](text)));
  try {
    const { code, output } = verify('versions');
    assert.equal(code, 0, output);
    assert.match(output, /! avertissement JDK [\d.+]+ des workflows, 21\.0\.99\+1 de l'image : Essai/);
  } finally {
    for (const [target, text] of originals) fs.writeFileSync(target, text);
  }
});

test('types : le fichier rules.d.ts manquant est régénéré par la CLI', () => {
  const declarations = path.join(COPY, 'docs/architecture/rules.d.ts');
  fs.rmSync(declarations, { force: true });
  const { code, output } = verify('types');
  assert.equal(code, 0, output);
  assert.ok(fs.existsSync(declarations), 'rules.d.ts régénéré');
});

test('défaut détecté par types : rules.d.ts absent et non régénérable', () => {
  const declarations = path.join(COPY, 'docs/architecture/rules.d.ts');
  const config = path.join(COPY, '.archgate/config.json');
  const original = fs.readFileSync(config, 'utf8');
  fs.rmSync(declarations, { force: true });
  fs.rmSync(config);
  try {
    const { code, output } = verify('types');
    assert.equal(code, 1, output);
    assert.match(output, /rules\.d\.ts absent/);
  } finally {
    fs.writeFileSync(config, original);
  }
});

for (const [name, check, file, change, message = /^/] of CASES) {
  test(`défaut détecté par ${check} : ${name}`, () => {
    const target = path.join(COPY, file);
    const original = fs.existsSync(target) ? fs.readFileSync(target, 'utf8') : null;
    if (change === null) fs.rmSync(target);
    else {
      const changed = change(original ?? '');
      assert.notEqual(changed, original, 'la modification est sans effet');
      fs.mkdirSync(path.dirname(target), { recursive: true });
      fs.writeFileSync(target, changed);
    }
    try {
      const { code, output } = verify(check);
      assert.equal(code, 1, output);
      assert.match(output, new RegExp(`ÉCHEC\\s+${check}`));
      assert.match(output, message);
    } finally {
      if (original === null) fs.rmSync(target);
      else fs.writeFileSync(target, original);
    }
  });
}

for (const [name, check, file, content, message, code] of [
  ['lien relatif rompu', 'links', '.claude/essai.md', '[absent](../docs/absent.md)\n', /\.claude\/essai\.md : lien cassé \.\.\/docs\/absent\.md/, 1],
  ['lien relatif rompu dans un sous-dossier', 'links', '.claude/rules/essai.md', '[absent](../../docs/absent.md)\n', /\.claude\/rules\/essai\.md : lien cassé \.\.\/\.\.\/docs\/absent\.md/, 1],
  ['même lien corrigé', 'links', '.claude/essai.md', '[état](../docs/project/STATUS.md)\n', /OK\s+links/, 0],
  ['diagramme Mermaid invalide', 'mermaid', '.claude/essai.md', '```mermaid\nflowchart LR\n  A[[[ --> \n```\n', /\.claude\/essai\.md : /, 1],
  ['lien rompu dans une copie de travail, hors périmètre', 'links', '.claude/worktrees/essai/README.md', '[absent](docs/absent.md)\n', /OK\s+links/, 0],
]) {
  test(`${check} et les documents des assistants : ${name}`, () => {
    const target = path.join(COPY, file);
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.writeFileSync(target, content);
    try {
      const result = verify(check);
      assert.equal(result.code, code, result.output);
      assert.match(result.output, message);
    } finally {
      fs.rmSync(target);
    }
  });
}

// The blob goes to the index as is: `git add` would normalise it. The working file is unchanged, as after a checkout.
for (const [name, file, content, kind] of [
  ['fins de ligne CRLF', 'docs/essai-fins-de-ligne.md', 'a\r\nb\r\n', 'crlf'],
  ['fins de ligne mixtes', 'docs/essai-fins-de-ligne.md', 'a\r\nb\n', 'mixed'],
  ['CRLF dans un fichier que Git extrait en CRLF', 'prototypes/quarkus-gateway/mvnw.cmd', '@echo off\r\n', 'crlf'],
]) {
  test(`défaut détecté par eol : ${name}`, () => {
    const blob = execFileSync('git', ['hash-object', '-w', '--stdin'], { cwd: COPY, input: content, encoding: 'utf8' }).trim();
    git(['update-index', '--add', '--cacheinfo', `100644,${blob},${file}`]);
    try {
      const { code, output } = verify('eol');
      assert.equal(code, 1, output);
      assert.match(output, /ÉCHEC\s+eol/);
      assert.ok(output.includes(`${file} : `) && output.includes(`(${kind})`), output);
    } finally {
      git(['reset', '-q', '--', file]);
    }
  });
}

/** [name, file, change, message]: the blocking rule of an accepted decision rejects the change and names it. */
const DECISION_RULES = [
  ['choix de modèle offert au client', 'docs/api/heimdall.yaml', replace(/^( +)text:\n/m, '$1model:\n$1  type: string\n$1text:\n'), /contract-exposes-no-routing-choice.*"model"/],
  ['moteur par défaut hors de la boucle locale', 'prototypes/quarkus-gateway/src/main/resources/application.properties', replace('127.0.0.1:11434', 'moteur.example.invalid:11434'), /engine-defaults-to-loopback.*not loopback/],
];

for (const [name, file, change, message] of DECISION_RULES) {
  test(`règle bloquante : ${name}`, () => {
    const target = path.join(COPY, file);
    const original = fs.readFileSync(target, 'utf8');
    fs.writeFileSync(target, change(original));
    try {
      const { code, output } = verify('rules');
      assert.equal(code, 1, output);
      assert.match(output, message);
    } finally {
      fs.writeFileSync(target, original);
    }
  });
}

// Session names are assembled here: written in full, they would be found in this very file.
for (const [name, session, text, refused] of [
  ['nom exact', ['jean', 'dupont'].join('.'), ['jean', 'dupont'].join('.'), true],
  ['point pris à la lettre', ['jean', 'dupont'].join('.'), ['jean', 'dupont'].join('x'), false],
  ['caractère spécial', ['nom', 'x'].join('('), ['nom', 'x'].join('('), true],
]) {
  test(`privacy et le nom de session : ${name}`, () => {
    const target = path.join(COPY, 'docs/essai-session.md');
    fs.writeFileSync(target, `Auteur ${text} fictif\n`);
    try {
      const { code, output } = verify('privacy', { USERNAME: session });
      assert.equal(code, refused ? 1 : 0, output);
      assert.equal(/essai-session\.md : nom de session/.test(output), refused, output);
    } finally {
      fs.rmSync(target);
    }
  });
}

/** Fictitious values, assembled here so that no scanner takes this file for a leak: [name, value, refused]. */
const PRIVATE_VALUES = [
  ...['ghp', 'gho', 'ghu', 'ghs', 'ghr'].map((prefix) => [`${prefix}_`, `${prefix}_${'a1'.repeat(18)}`, true]),
  ['github_pat_', `github_pat_${'a1'.repeat(24)}`, true],
  ['sk-', `sk-${'a1'.repeat(15)}`, true],
  ['AKIA', `AKIA${'A1'.repeat(8)}`, true],
  ...['b', 'a', 'p', 'r', 's'].map((kind) => [`xox${kind}-`, `xox${kind}-${'1a'.repeat(12)}`, true]),
  ['clé privée', `-----BEGIN ${'PRIVATE'} KEY-----`, true],
  ['chemin Windows', ['C:', 'Users', 'prenom', 'projet'].join('\\'), true],
  ['chemin Linux', ['', 'home', 'prenom', 'projet'].join('/'), true],
  ['jeton trop court', `github_pat_${'a1'.repeat(4)}`, false],
  ['valeur fictive déclarée', '<jeton>', false],
];

for (const [name, value, refused] of PRIVATE_VALUES) {
  test(`privacy et le hook d’édition rendent le même verdict : ${name}`, () => {
    const file = 'docs/essai-parite.md';
    const target = path.join(COPY, file);
    fs.writeFileSync(target, `${value}\n`);
    try {
      const { code, output } = verify('privacy');
      assert.equal(code, refused ? 1 : 0, output);
      const verdict = evaluateEdit({ tool_name: 'Write', tool_input: { file_path: target, content: `${value}\n` } }, { environment: {}, root: COPY });
      assert.equal(verdict?.decision === 'deny', refused, JSON.stringify(verdict));
    } finally {
      fs.rmSync(target);
    }
  });
}

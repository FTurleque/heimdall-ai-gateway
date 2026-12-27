// Licence inventory: what a source does not state stays undetermined.
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { importTool } from '../../foundation/lib.mjs';
import { UNKNOWN, debianLicences, embeddedLibraries, imageContent, javaLicence, pomReader } from '../licences.mjs';

const { JSDOM } = await importTool('jsdom/lib/api.js');
const pom = (body) => `<project xmlns="http://maven.apache.org/POM/4.0.0">${body}</project>`;
const parent = '<parent><groupId>org.exemple</groupId><artifactId>parent</artifactId><version>1</version></parent>';
const at = (artifact, version = '1') => ({ group: 'org.exemple', artifact, version });
const reader = (poms) => pomReader(JSDOM, ({ artifact, version }) => poms[`${artifact}:${version}`] ?? null);

test('licence d’une bibliothèque : la sienne, sinon celle du parent le plus proche', () => {
  const poms = reader({
    'parent:1': pom('<licenses><license><name>Licence du parent</name></license></licenses>'),
    'heritiere:1': pom(parent),
    'propre:1': pom(`${parent}<licenses><license><name>A</name></license><license><url>https://exemple.invalid/b</url></license></licenses>`),
    'muette:1': pom('<licenses/>'),
    'orpheline:1': pom(parent.replace('parent</artifactId>', 'perdu</artifactId>')),
  });
  assert.equal(poms.licences(at('heritiere')), 'Licence du parent');
  assert.equal(poms.licences(at('propre')), 'A ; https://exemple.invalid/b');
  for (const artifact of ['muette', 'orpheline', 'absente']) assert.equal(poms.licences(at(artifact)), UNKNOWN);
});

const dependency = (artifact, version, extra = '') => `<dependency><groupId>org.exemple</groupId><artifactId>${artifact}</artifactId><version>${version}</version>${extra}</dependency>`;

test('dépendances d’exécution : transitives, versions des parents résolues, tests et facultatives écartés', () => {
  const poms = reader({
    'parent:1': pom('<properties><v.coeur>${v.base}.5</v.coeur><v.base>2</v.base></properties>'),
    'client:1': pom(`<dependencies>${dependency('liaison', '1')}${dependency('essai', '1', '<scope>test</scope>')}</dependencies>`),
    'liaison:1': pom(`${parent}<dependencies>${dependency('coeur', '${v.coeur}')}${dependency('option', '1', '<optional>true</optional>')}</dependencies>`),
    'coeur:2.5': pom(''),
    'inconnue:1': pom(`<dependencies>${dependency('coeur', '${absente}')}</dependencies>`),
  });
  assert.deepEqual(poms.runtimeDependencies(at('client')), [at('liaison'), at('coeur', '2.5')]);
  assert.throws(() => poms.runtimeDependencies(at('inconnue')), /version de org\.exemple:coeur non résolue/);
  assert.throws(() => poms.runtimeDependencies(at('absente')), /absent du dépôt Maven local/);
});

test('bibliothèques embarquées : nom du jar, classifieur compris', () => {
  const [plain, native] = embeddedLibraries('org.exemple:coeur::jar:2.5\norg.exemple:natif:linux:jar:1\n');
  assert.equal(plain.file, 'org.exemple.coeur-2.5.jar');
  assert.equal(native.file, 'org.exemple.natif-1-linux.jar');
  assert.throws(() => embeddedLibraries('org.exemple:coeur'), /illisible/);
});

const COPYRIGHT = `Format: https://www.debian.org/doc/packaging-manuals/copyright-format/1.0/
License: ensemble

Files:
 *
License: GPL-3+
 Texte : License: autre chose

Files: a.c
License: ISC

License: GPL-3+
 Texte.
`;

test('licences d’un paquet du système', () => {
  assert.deepEqual(debianLicences(COPYRIGHT), { main: 'GPL-3+', others: ['ensemble', 'ISC'] });
  assert.deepEqual(debianLicences(COPYRIGHT.replace(' *\n', ' b.c\n')).main, UNKNOWN);
  assert.deepEqual(debianLicences('Texte libre.\nLicense: GPL\n'), { main: UNKNOWN, others: [] });
});

test('licence de Java : l’exception Classpath vient du texte', () => {
  const gpl = 'The GNU General Public License (GPL)\n\nVersion 2, June 1991\n';
  assert.equal(javaLicence(gpl), 'GPL-2.0-only');
  assert.equal(javaLicence(`${gpl}"CLASSPATH" EXCEPTION TO THE GPL\n`), 'GPL-2.0-only WITH Classpath-exception-2.0');
  assert.equal(javaLicence(''), UNKNOWN);
});

test('contenu de l’image : une sortie incomplète est refusée', () => {
  const output = `@@@systeme|Système 1\n@@@paquet|bash|5\n${COPYRIGHT}\n@@@paquet|nu|1\n@@@java|Java 21\nautre texte\n@@@fin\n`;
  const content = imageContent(output);
  assert.equal(content.system, 'Système 1');
  assert.deepEqual(content.packages.map(({ name, main }) => [name, main]), [['bash', 'GPL-3+'], ['nu', UNKNOWN]]);
  assert.deepEqual(content.java, { name: 'Java 21', licence: UNKNOWN });
  for (const broken of ['', output.replace('@@@fin\n', ''), output.replace(/@@@java.*\n/, ''), output.replaceAll('@@@paquet', '')]) {
    assert.throws(() => imageContent(broken), /illisible/);
  }
});

// Writes the licence inventory of a version, in Markdown.
//   node scripts/publication/inventory.mjs --image=<image> --sortie=<file>
// Both modules must be packaged and the image built: only what is on this machine is read. The image runs without
// network. Exit code: 0 when the inventory is written, 1 otherwise.
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { REPO, importTool, run, walk } from '../foundation/lib.mjs';
import { CONTRACT, declaredVersions } from '../foundation/versions.mjs';
import { IMAGE_SCRIPT, UNKNOWN, embeddedLibraries, imageContent, pomReader, repositoryPoms } from './licences.mjs';

const APPLICATION = 'prototypes/quarkus-gateway/target/quarkus-app';
const CLIENT_POM = 'prototypes/java-client/pom.xml';
const option = (name) => process.argv.find((arg) => arg.startsWith(`--${name}=`))?.slice(name.length + 3);

function docker(args) {
  const { code, out, err } = run('docker', args);
  if (code !== 0) throw new Error(`docker ${args[0]} : ${err.trim()}`);
  return out;
}

const cell = (value) => value.replaceAll('|', String.raw`\|`).replaceAll(/\s+/g, ' ');
const table = (header, rows) => [`| ${header.join(' | ')} |`, `|${' --- |'.repeat(header.length)}`, ...rows.map((row) => `| ${row.map(cell).join(' | ')} |`)].join('\n');

async function inventory(image) {
  const read = (file) => fs.readFileSync(path.join(REPO, file), 'utf8');
  const { JSDOM } = await importTool('jsdom/lib/api.js');
  const fromRepository = repositoryPoms(path.join(os.homedir(), '.m2', 'repository'));
  const { contract } = await declaredVersions(read);
  if (!contract) throw new Error(`${CONTRACT} : aucune version lisible`);
  const client = { group: 'io.heimdall', artifact: 'heimdall-client', version: contract };
  const poms = pomReader(JSDOM, (coordinates) => (coordinates.artifact === client.artifact ? read(CLIENT_POM) : fromRepository(coordinates)));

  const libraries = embeddedLibraries(read(`${APPLICATION}/quarkus-app-dependencies.txt`));
  const present = walk(REPO, `${APPLICATION}/lib`).map((file) => path.posix.basename(file)).sort();
  // The list and the archive must agree: a jar out of the list would have no line.
  const listed = libraries.map(({ file }) => file).sort();
  if (present.join() !== listed.join()) throw new Error(`${present.length} jars dans ${APPLICATION}/lib, ${listed.length} attendus : ${present.filter((file) => !listed.includes(file))} ${listed.filter((file) => !present.includes(file))}`);

  const [id, platform] = docker(['image', 'inspect', '--format', '{{.Id}} {{.Os}}/{{.Architecture}}', image]).trim().split(' ');
  const content = imageContent(docker(['run', '--rm', '--pull', 'never', '--network', 'none', '--entrypoint', 'sh', image, '-c', IMAGE_SCRIPT]));

  const rows = (list) => list.map((library) => [`${library.group}:${library.artifact}`, library.version, poms.licences(library)]);
  const service = rows(libraries);
  const application = rows(poms.runtimeDependencies(client));
  const unknown = [...service, ...application].filter(([, , licence]) => licence === UNKNOWN).length + content.packages.filter(({ main }) => main === UNKNOWN).length + Number(content.java.licence === UNKNOWN);
  return `# Licences des composants embarqués

Relevé de la version ${contract}, écrit par \`scripts/publication/inventory.mjs\` le ${new Date().toISOString().slice(0, 10)} : ne pas le corriger à la main. Ce n'est pas un avis juridique. HEIMDALL est sous « tous droits réservés » (\`LICENSE\`) ; chaque composant garde sa propre licence.

- **Image** : \`${id}\`, ${platform}, ${content.system}.
- **Composants** : ${service.length} bibliothèques de la passerelle, ${application.length} du client, ${content.packages.length} paquets du système et un environnement Java.
- **« ${UNKNOWN} »** : ${unknown}. La source ne nomme pas la licence sous une forme lisible par un programme ; le texte d'un paquet reste dans l'image, \`/usr/share/doc/<paquet>/copyright\`.

## Bibliothèques de la passerelle

Dans l'archive et dans l'image. Source : \`quarkus-app-dependencies.txt\` et le POM de chaque bibliothèque, ou celui de son parent.

${table(['Bibliothèque', 'Version', 'Licence déclarée'], service)}

## Bibliothèques du client

À fournir par l'application : le jar du client ne les contient pas. Source : \`${CLIENT_POM}\` et les POM de ses dépendances.

${table(['Bibliothèque', 'Version', 'Licence déclarée'], application)}

## Environnement Java de l'image

Source : \`legal/java.base/LICENSE\` de l'environnement. Le dossier \`legal/\` porte aussi les licences des bibliothèques tierces de chaque module.

${table(['Composant', 'Licence'], [[content.java.name, content.java.licence]])}

## Paquets du système de l'image

Source : \`/usr/share/doc/<paquet>/copyright\`. « Principale » est la licence de \`Files: *\` ; « Autres » celles que le même fichier nomme pour des parties du paquet source.

${table(['Paquet', 'Version', 'Principale', 'Autres'], content.packages.map(({ name, version, main, others }) => [name, version, main, others.join(' ; ') || '—']))}
`;
}

const image = option('image');
const output = option('sortie');
try {
  if (!image || !output) throw new Error('usage : inventory.mjs --image=<image> --sortie=<fichier>');
  fs.writeFileSync(path.resolve(output), await inventory(image));
  console.log(`Relevé écrit : ${output}`);
} catch (error) {
  console.error(`Relevé impossible : ${error.message}`);
  process.exitCode = 1;
}

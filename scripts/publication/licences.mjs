// Licences of what a version embeds, read from its sources on this machine: the POM files of the Maven repository and
// the files of the image. Nothing is downloaded. A licence that its source does not state is UNKNOWN, never guessed.
import fs from 'node:fs';
import path from 'node:path';

export const UNKNOWN = 'Non déterminé';

/** Reads POM files with their parents. `readPom` gives the text of a POM by its coordinates, or null. */
export function pomReader(JSDOM, readPom) {
  const children = (node, name) => [...(node?.children ?? [])].filter(({ localName }) => localName === name);
  const text = (node, name) => children(node, name)[0]?.textContent.trim();

  /** The project and its parents, nearest first; it stops at the first POM that cannot be read. */
  function lineage({ group, artifact, version }) {
    const chain = [];
    let next = { group, artifact, version };
    while (next) {
      const source = readPom(next);
      if (!source) break;
      const project = new JSDOM(source, { contentType: 'application/xml' }).window.document.documentElement;
      const [parent] = children(project, 'parent');
      chain.push({ ...next, project });
      next = parent && { group: text(parent, 'groupId'), artifact: text(parent, 'artifactId'), version: text(parent, 'version') };
    }
    return chain;
  }

  /** Maven inherits the licences of the nearest project that declares some. */
  function licences(coordinates) {
    for (const { project } of lineage(coordinates)) {
      const names = children(children(project, 'licenses')[0], 'license').map((licence) => text(licence, 'name') || text(licence, 'url')).filter(Boolean);
      if (names.length) return names.join(' ; ');
    }
    return UNKNOWN;
  }

  /** Coordinates that reach an application at run time: compile and runtime scopes, transitively. */
  function runtimeDependencies(coordinates, found = new Map()) {
    const chain = lineage(coordinates);
    if (chain.length === 0) throw new Error(`pom de ${coordinates.group}:${coordinates.artifact}:${coordinates.version} absent du dépôt Maven local`);
    const property = (name) => {
      if (name === 'project.version') return coordinates.version;
      if (name === 'project.groupId') return coordinates.group;
      return chain.map(({ project }) => text(children(project, 'properties')[0], name)).find(Boolean);
    };
    const resolve = (value = '') => {
      let resolved = value;
      for (let depth = 0; depth < 10 && resolved.includes('${'); depth++) resolved = resolved.replace(/\$\{([^}]+)\}/g, (whole, name) => property(name) ?? whole);
      return resolved;
    };
    for (const { project } of chain) {
      for (const dependency of children(children(project, 'dependencies')[0], 'dependency')) {
        if (!['compile', 'runtime'].includes(text(dependency, 'scope') ?? 'compile') || text(dependency, 'optional') === 'true') continue;
        const next = { group: resolve(text(dependency, 'groupId')), artifact: resolve(text(dependency, 'artifactId')), version: resolve(text(dependency, 'version')) };
        const key = `${next.group}:${next.artifact}`;
        if (!/^\d[\w.-]*$/.test(next.version)) throw new Error(`version de ${key} non résolue, demandée par ${coordinates.artifact}`);
        if (found.has(key)) continue;
        found.set(key, next);
        runtimeDependencies(next, found);
      }
    }
    return [...found.values()];
  }

  return { licences, runtimeDependencies };
}

/** Reads a POM in a local Maven repository. */
export const repositoryPoms = (repository) => ({ group, artifact, version }) => {
  const file = path.join(repository, ...group.split('.'), artifact, version, `${artifact}-${version}.pom`);
  return fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : null;
};

/** Libraries of quarkus-app-dependencies.txt, `group:artifact:classifier:type:version` by line. */
export function embeddedLibraries(list) {
  return list.split(/\r?\n/).filter(Boolean).map((line) => {
    const [group, artifact, classifier, type, version, ...rest] = line.split(':');
    if (!version || rest.length || type !== 'jar') throw new Error(`bibliothèque embarquée illisible : ${line}`);
    const suffix = classifier ? `-${classifier}` : '';
    return { group, artifact, version, file: `${group}.${artifact}-${version}${suffix}.jar` };
  });
}

/** Groups of lines that blank lines separate. The indentation of the first line of a group is dropped. */
function stanzasOf(text) {
  const stanzas = [[]];
  for (const line of text.split(/\r?\n/)) {
    const current = stanzas.at(-1);
    if (line.trim()) current.push(current.length ? line : line.trimStart());
    else if (current.length) stanzas.push([]);
  }
  return stanzas;
}

/** Licences of a Debian copyright file: the one of `Files: *` and the others, when the file is machine readable. */
export function debianLicences(copyright) {
  if (!/^Format:.*copyright-format/m.test(copyright)) return { main: UNKNOWN, others: [] };
  const stanzas = stanzasOf(copyright).map((lines) => {
    const fields = {};
    let name;
    for (const line of lines) {
      const field = /^([A-Za-z-]+):\s*(.*)$/.exec(line);
      if (field) { name = field[1].toLowerCase(); fields[name] = [field[2]]; } else if (name && /^\s/.test(line)) fields[name].push(line.trim());
    }
    return fields;
  });
  // The first line of the field is the name of the licence, the next ones are its text.
  const named = stanzas.filter(({ license }) => license?.[0].trim()).map(({ files, license }) => ({ files: files?.join(' ').trim().split(/\s+/) ?? [], licence: license[0].trim() }));
  const main = named.find(({ files }) => files.includes('*'))?.licence ?? UNKNOWN;
  return { main, others: [...new Set(named.map(({ licence }) => licence))].filter((licence) => licence !== main).sort((left, right) => left.localeCompare(right, 'en')) };
}

/** Licence of a Java runtime, from its own text: the GPL alone is not the GPL with the Classpath exception. */
export function javaLicence(text) {
  if (!/GNU General Public License \(GPL\)/i.test(text) || !/Version 2, June 1991/.test(text)) return UNKNOWN;
  return /"CLASSPATH" EXCEPTION TO THE GPL/.test(text) ? 'GPL-2.0-only WITH Classpath-exception-2.0' : 'GPL-2.0-only';
}

const MARK = '@@@';
/** Shell script, run in the image: its system, its packages with their copyright file, its Java runtime. */
export const IMAGE_SCRIPT = `
. /etc/os-release && echo "${MARK}systeme|$PRETTY_NAME"
dpkg-query -W -f '\${Package}|\${Version}\\n' | while IFS='|' read -r name version; do
  echo "${MARK}paquet|$name|$version"
  if [ -r "/usr/share/doc/$name/copyright" ]; then cat "/usr/share/doc/$name/copyright"; echo; fi
done
echo "${MARK}java|$(. "$JAVA_HOME/release" && echo "$IMPLEMENTOR $IMPLEMENTOR_VERSION $IMAGE_TYPE")"
cat "$JAVA_HOME/legal/java.base/LICENSE"
echo "${MARK}fin"
`;

/** Output of IMAGE_SCRIPT. An output that does not reach its end is refused. */
export function imageContent(output) {
  const sections = output.replaceAll('\r\n', '\n').split(new RegExp(`^${MARK}`, 'm')).slice(1).map((section) => {
    const end = section.indexOf('\n');
    return { head: section.slice(0, end).split('|'), body: section.slice(end + 1) };
  });
  const only = (kind) => sections.filter(({ head }) => head[0] === kind);
  const [system] = only('systeme');
  const [java] = only('java');
  const packages = only('paquet').map(({ head: [, name, version], body }) => ({ name, version, ...debianLicences(body) }));
  if (!system?.head[1] || !java?.head[1]?.trim() || packages.length === 0 || only('fin').length !== 1) throw new Error('contenu de l\'image illisible');
  return { system: system.head[1], java: { name: java.head[1], licence: javaLicence(java.body) }, packages };
}

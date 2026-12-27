// Versions that the repository declares: one contract, and the Maven modules that must carry the same (ARCH-012).
// Shared by the "versions" check of verify.mjs and by the publication rules.
import { importTool } from './lib.mjs';

export const CONTRACT = 'docs/api/heimdall.yaml';
/** Maven modules that carry the version of the contract. */
export const VERSIONED_MODULES = ['prototypes/quarkus-gateway/pom.xml', 'prototypes/java-client/pom.xml'];

/** A complete version: a number, a variable or a missing value is not one. */
const readableVersion = (value) => (typeof value === 'string' && /^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$/.test(value) ? value : undefined);

/** Version a pom.xml declares for its own project: never the one of a parent, a plugin or a dependency. */
function projectVersion(JSDOM, text) {
  let project;
  try {
    project = new JSDOM(text, { contentType: 'application/xml' }).window.document.documentElement;
  } catch {
    // Malformed XML holds no version: the caller names the file.
    return undefined;
  }
  return readableVersion([...project.children].find(({ localName }) => localName === 'version')?.textContent.trim());
}

/** `read` gives the text of a file of the repository. A version that cannot be read is undefined. */
export async function declaredVersions(read) {
  const { JSDOM } = await importTool('jsdom/lib/api.js');
  const { parse } = (await importTool('yaml/dist/index.js')).default;
  return {
    contract: readableVersion(parse(read(CONTRACT)).info?.version),
    modules: VERSIONED_MODULES.map((file) => ({ file, version: projectVersion(JSDOM, read(file)) })),
  };
}

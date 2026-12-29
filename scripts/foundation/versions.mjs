// Versions that the repository declares: one contract, and the Maven modules that must carry the same (ARCH-012),
// the JDK of the workflows and of the image, and Dependency-Check.
// Shared by the "versions" check of verify.mjs and by the publication rules.
import { importTool } from './lib.mjs';

export const CONTRACT = 'docs/api/heimdall.yaml';
/** Maven modules that carry the version of the contract. */
export const VERSIONED_MODULES = ['prototypes/quarkus-gateway/pom.xml', 'prototypes/java-client/pom.xml'];

export const DOCKERFILE = 'prototypes/quarkus-gateway/Dockerfile';

/** A complete version: a number, a variable or a missing value is not one. */
const readableVersion = (value) => (typeof value === 'string' && /^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$/.test(value) ? value : undefined);

/** Root element of a pom.xml. Malformed XML has none, hence no version: the caller names the file. */
function projectElement(JSDOM, text) {
  try {
    return new JSDOM(text, { contentType: 'application/xml' }).window.document.documentElement;
  } catch {
    return undefined;
  }
}

/** Text of a direct child: never the one of a parent, a plugin or a dependency. */
const childText = (element, name) => [...element?.children ?? []].find(({ localName }) => localName === name)?.textContent.trim();

/** `read` gives the text of a file of the repository. A version that cannot be read is undefined. */
export async function declaredVersions(read) {
  const { JSDOM } = await importTool('jsdom/lib/api.js');
  const { parse } = (await importTool('yaml/dist/index.js')).default;
  return {
    contract: readableVersion(parse(read(CONTRACT)).info?.version),
    modules: VERSIONED_MODULES.map((file) => ({ file, version: readableVersion(childText(projectElement(JSDOM, read(file)), 'version')) })),
  };
}

/** JDK of each setup-java step of the workflows, and of the image, both written as `21.0.13.1+2`. Undefined when unreadable. */
export async function jdkVersions(read, workflows) {
  const { parse } = (await importTool('yaml/dist/index.js')).default;
  const complete = (value) => (/^\d+(\.\d+){2,}\+\d+$/.test(value) ? value : undefined);
  const image = /^FROM eclipse-temurin:([\d.]+)_(\d+)-/m.exec(read(DOCKERFILE));
  return {
    image: image ? complete(`${image[1]}+${image[2]}`) : undefined,
    steps: workflows.flatMap((file) => Object.values(parse(read(file)).jobs).flatMap((job) => job.steps ?? [])
      .filter(({ uses }) => uses?.startsWith('actions/setup-java@')).map((step) => ({ file, version: complete(step.with?.['java-version']) }))),
  };
}

/** Version of the plugin that the "dependency-check" profile of each Maven module declares, its property resolved. */
export async function dependencyCheckVersions(read) {
  const { JSDOM } = await importTool('jsdom/lib/api.js');
  return VERSIONED_MODULES.map((file) => {
    const project = projectElement(JSDOM, read(file));
    const profile = [...project?.querySelectorAll('profiles > profile') ?? []].find((element) => childText(element, 'id') === 'dependency-check');
    const plugin = [...profile?.querySelectorAll('plugin') ?? []].find((element) => childText(element, 'artifactId') === 'dependency-check-maven');
    const declared = childText(plugin, 'version');
    const property = /^\$\{(.+)\}$/.exec(declared ?? '')?.[1];
    return { file, version: readableVersion(property ? childText(project.querySelector('properties'), property) : declared) };
  });
}

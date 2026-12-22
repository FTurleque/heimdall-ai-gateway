// Single verification command of the documentation and governance foundations.
//   verify [--only=<check>,...] [--root=<directory>]
// Exit code: 0 when every mandatory check ran and passed, 1 otherwise.
import fs from 'node:fs';
import path from 'node:path';
import { MODULES, REPO, VERSIONS, archgateCommand, archgateVersion, importTool, openspec, run, sha256, walk } from './lib.mjs';

const option = (name) => process.argv.find((arg) => arg.startsWith(`--${name}=`))?.slice(name.length + 3);
const ROOT = path.resolve(option('root') ?? REPO);
const only = option('only')?.split(',').filter(Boolean);
const REGISTRY = 'docs/architecture/adr';
const TRACEABILITY = 'docs/project/TRACEABILITY.md';

const read = (file) => fs.readFileSync(path.join(ROOT, file), 'utf8');
const exists = (file) => fs.existsSync(path.join(ROOT, file));
const ensure = (problems, condition, message) => { if (!condition) problems.push(message); };

/** Markdown written by hand or by the project: caches and build output are excluded. */
function documents() {
  const top = fs.readdirSync(ROOT).filter((name) => name.endsWith('.md'));
  const nested = ['docs', 'openspec', 'prototypes', 'benchmarks', '.github', '.archgate'].flatMap((directory) => walk(ROOT, directory))
    .filter((file) => file.endsWith('.md') && !/(^|\/)(node_modules|target|work)\//.test(file));
  return [...top, ...nested].sort((left, right) => left.localeCompare(right));
}

const withoutCode = (text) => text.replace(/^(```|~~~)[\s\S]*?^\1[ \t]*$/gm, '').replace(/`[^`\n]*`/g, '');
const slug = (heading) => heading.toLowerCase().replace(/[`*]|\[|\]\([^)]*\)/g, '').replace(/[^\p{L}\p{N}\p{M}\s_-]/gu, '').trim().replace(/\s/g, '-');

const checks = {
  async schema(problems) {
    const result = openspec(['schema', 'validate', 'detailed-uml'], { cwd: ROOT });
    ensure(problems, result.code === 0, result.err || result.out);
    ensure(problems, /^schema: detailed-uml$/m.test(read('openspec/config.yaml')), 'openspec/config.yaml ne sélectionne pas detailed-uml');
    const base = path.join(MODULES, '@fission-ai/openspec/schemas', VERSIONS.openspecSchemaBase.name);
    for (const [file, digest] of Object.entries(VERSIONS.openspecSchemaBase.sha256)) {
      ensure(problems, sha256(fs.readFileSync(path.join(base, file))) === digest, `schéma officiel modifié en amont : ${file}, comparer avant de mettre à jour tools/foundation/versions.json`);
    }
    return 'detailed-uml et sa base officielle';
  },

  async changes(problems) {
    const result = openspec(['validate', '--all', '--strict', '--json'], { cwd: ROOT });
    const report = JSON.parse(result.out.slice(result.out.indexOf('{')));
    for (const item of report.items.filter((entry) => !entry.valid)) {
      problems.push(`${item.id} : ${item.issues.map((issue) => issue.message).join(' ; ')}`);
    }
    ensure(problems, result.code === 0, `openspec validate a rendu ${result.code}`);
    ensure(problems, report.items.length > 0, 'aucun élément validé');
    return `${report.items.length} éléments en mode strict`;
  },

  async registry(problems) {
    ensure(problems, archgateVersion() === VERSIONS.archgate.version, `archgate ${archgateVersion() ?? 'absent'}, attendu ${VERSIONS.archgate.version}`);
    const result = run(archgateCommand(), ['adr', 'list', '--json'], { cwd: ROOT });
    const listed = result.code === 0 ? JSON.parse(result.out).map((adr) => adr.id).sort() : [];
    // gabarit/ holds the ADR templates: Archgate does not read subfolders of the registry.
    const files = walk(ROOT, REGISTRY).filter((file) => file.endsWith('.md') && !file.replaceAll('\\', '/').includes('/gabarit/')).map((file) => /^([A-Z]+-\d{3})-/.exec(file.split('/').pop())?.[1] ?? file).sort();
    ensure(problems, files.length > 0 && listed.join() === files.join(), `décisions reconnues [${listed}] différentes des fichiers [${files}]`);
    return `${listed.length} décisions reconnues`;
  },

  async rules(problems, warnings) {
    const base = JSON.parse(read('.archgate/config.json')).baseBranch;
    ensure(problems, run('git', ['rev-parse', '--verify', '--quiet', `${base}^{commit}`], { cwd: ROOT }).code === 0,
      `branche de base ${base} introuvable : l'analyse différentielle serait incomplète (en CI, récupérer tout l'historique)`);
    // Global analysis: rules without a `files` scope always run, whatever the diff.
    const result = run(archgateCommand(), ['check', '--verbose', '--output', 'json'], { cwd: ROOT });
    let report;
    try { report = JSON.parse(result.out); } catch { problems.push(`sortie archgate illisible : ${result.err}`); return ''; }
    const declared = walk(ROOT, REGISTRY).filter((file) => file.endsWith('.rules.ts'))
      .flatMap((file) => [...read(file).matchAll(/^ {4}"([a-z0-9-]+)": \{/gm)].map((match) => match[1]));
    const executed = new Set(report.results.map((entry) => entry.ruleId ?? entry.rule));
    ensure(problems, declared.length > 0, 'aucune règle déclarée');
    for (const id of declared) ensure(problems, executed.has(id), `règle non exécutée : ${id}`);
    for (const entry of report.results) {
      if (entry.error) problems.push(`${entry.adrId}/${entry.ruleId} ${entry.error}`);
      for (const violation of entry.violations ?? []) {
        (violation.severity === 'error' ? problems : warnings).push(`${entry.adrId}/${entry.ruleId} ${violation.file ?? ''} ${violation.message}`);
      }
    }
    for (const file of report.unparsedAdrs ?? []) problems.push(`${file} : illisible comme décision`);
    ensure(problems, result.code === 0, `archgate check a rendu ${result.code}`);
    return `${executed.size} règles exécutées`;
  },

  async types(problems) {
    // The Archgate CLI regenerates the declaration file; it is ignored by Git, so a fresh checkout has none.
    if (!exists('docs/architecture/rules.d.ts')) run(archgateCommand(), ['check'], { cwd: ROOT });
    ensure(problems, exists('docs/architecture/rules.d.ts'), 'rules.d.ts absent');
    const result = run(process.execPath, [path.join(MODULES, 'typescript/bin/tsc'), '-p', 'tools/foundation/tsconfig.rules.json'], { cwd: ROOT });
    ensure(problems, result.code === 0, result.out || result.err);
    return 'règles TypeScript';
  },

  async mermaid(problems) {
    const { JSDOM } = await importTool('jsdom/lib/api.js');
    const { window } = new JSDOM('<!doctype html><html><body></body></html>');
    globalThis.window = window;
    globalThis.document = window.document;
    const { default: mermaid } = await importTool('mermaid/dist/mermaid.core.mjs');
    mermaid.initialize({ startOnLoad: false });
    let count = 0;
    for (const file of documents()) {
      for (const [, source] of read(file).matchAll(/^```mermaid[ \t]*\r?\n([\s\S]*?)^```/gm)) {
        count++;
        try { await mermaid.parse(source); } catch (error) { problems.push(`${file} : ${String(error.message ?? error).split('\n').slice(0, 3).join(' ')}`); }
      }
    }
    ensure(problems, count > 0, 'aucun diagramme trouvé');
    return `${count} diagrammes`;
  },

  async links(problems) {
    let count = 0;
    for (const file of documents().filter((name) => !name.includes('/schemas/'))) {
      for (const [, raw] of withoutCode(read(file)).matchAll(/\]\(([^)\s]+)(?:\s+"[^"]*")?\)/g)) {
        if (/^[a-z][a-z0-9+.-]*:/i.test(raw)) continue;
        count++;
        const [target, anchor] = decodeURIComponent(raw).split('#');
        const resolved = target ? path.posix.normalize(target.startsWith('/') ? target.slice(1) : path.posix.join(path.posix.dirname(file), target)) : file;
        if (!exists(resolved)) { problems.push(`${file} : lien cassé ${raw}`); continue; }
        if (anchor && resolved.endsWith('.md')) {
          const headings = [...withoutCode(read(resolved)).matchAll(/^#{1,6}\s+(.+?)\s*$/gm)].map((match) => slug(match[1]));
          ensure(problems, headings.includes(anchor), `${file} : ancre absente ${raw}`);
        }
      }
    }
    return `${count} liens relatifs`;
  },

  async traceability(problems) {
    const rows = read(TRACEABILITY).split(/\r?\n/).filter((line) => /^\| `/.test(line)).map((line) => line.split('|').slice(1, -1).map((cell) => cell.trim()));
    const specs = [...walk(ROOT, 'openspec/changes').filter((file) => !file.includes('/archive/')), ...walk(ROOT, 'openspec/specs')].filter((file) => file.endsWith('spec.md'));
    const backlog = read('docs/etude/backlog.md');
    let requirements = 0;
    for (const file of specs) {
      const capability = path.posix.basename(path.posix.dirname(file));
      for (const block of read(file).split(/^### Requirement: /m).slice(1)) {
        requirements++;
        const title = block.split(/\r?\n/)[0].trim();
        const row = rows.find((cells) => cells[0] === `\`${capability}\`` && cells[2] === title);
        if (!row) { problems.push(`${capability} › ${title} : aucune ligne`); continue; }
        for (const [, id] of block.matchAll(/^#### Scenario: (\S+)/gm)) {
          ensure(problems, row[3].split(/[\s,]+/).includes(id), `${capability} › ${title} : scénario ${id} absent`);
        }
      }
    }
    ensure(problems, rows.length === requirements, `${rows.length} lignes pour ${requirements} exigences`);
    for (const row of rows) {
      const label = `${row[0]} ${row[2]}`;
      ensure(problems, row.length === 10 && row.every(Boolean), `${label} : dix colonnes renseignées attendues`);
      ensure(problems, ['prouvé', 'partiel', 'à faire'].includes(row[9]), `${label} : statut inconnu ${row[9]}`);
      ensure(problems, row[9] === 'à faire' || /\]\(/.test(row[8] ?? ''), `${label} : statut ${row[9]} sans lien de preuve`);
      for (const [id] of (row[6] ?? '').matchAll(/H-\d{2}/g)) ensure(problems, backlog.includes(`| ${id} |`), `${label} : ${id} absent du backlog`);
      for (const [id] of (row[5] ?? '').matchAll(/ADR-\d{4}/g)) ensure(problems, walk(ROOT, REGISTRY).some((name) => name.includes(`/${id}-`)), `${label} : ${id} absent du registre`);
    }
    return `${requirements} exigences`;
  },

  async openapi(problems) {
    const { Validator } = await importTool('@seriousme/openapi-schema-validator/index.js');
    const { default: Ajv } = await importTool('ajv/dist/2020.js');
    const { default: addFormats } = await importTool('ajv-formats/dist/index.js');
    const { parse } = (await importTool('yaml/dist/index.js')).default;
    const contract = parse(read('docs/api/heimdall.yaml'));
    const verdict = await new Validator().validate(structuredClone(contract));
    ensure(problems, verdict.valid, `contrat invalide : ${JSON.stringify(verdict.errors)?.slice(0, 600)}`);
    const ajv = new (Ajv.default ?? Ajv)({ strict: false });
    (addFormats.default ?? addFormats)(ajv);
    ajv.addSchema({ $id: 'contract', ...contract });
    const validator = (name) => ajv.getSchema(`contract#/components/schemas/${name}`);
    const { cases } = JSON.parse(read('docs/api/exemples.json'));
    for (const example of cases) {
      ensure(problems, validator(example.schema)?.(example.value) === example.valid, `exemple « ${example.name} » : ${example.valid ? 'refusé' : 'accepté'} à tort`);
    }
    let inline = 0;
    const inspect = (media, label) => {
      if (!media?.example) return;
      inline++;
      ensure(problems, validator(media.schema.$ref.split('/').pop())(media.example), `${label} : exemple du contrat non conforme`);
    };
    for (const [route, operations] of Object.entries(contract.paths)) {
      for (const [method, operation] of Object.entries(operations)) {
        inspect(operation.requestBody?.content?.['application/json'], `${method} ${route}`);
        for (const [status, response] of Object.entries(operation.responses)) inspect(response.content?.['application/json'], `${method} ${route} ${status}`);
      }
    }
    return `contrat et ${cases.length + inline} exemples`;
  },

  async images(problems) {
    const { parse } = (await importTool('yaml/dist/index.js')).default;
    const files = run('git', ['ls-files', '-z', '-co', '--exclude-standard'], { cwd: ROOT }).out.split('\0').filter((file) => file && exists(file));
    const dockerfiles = new Set(files.filter((file) => /(^|\/)((Docker|Container)file(\.[^/]+)?|[^/]+\.Dockerfile)$/i.test(file)));
    const composeFiles = files.filter((file) => /(^|\/)(docker-)?compose([.-][^/]+)?\.ya?ml$/.test(file));
    ensure(problems, composeFiles.length > 0, 'aucun fichier Compose trouvé');
    // A full version and a digest: a variable, a floating tag or a missing digest does not match.
    const pinned = /^(?:[\w.-]+:\d+\/)?[\w./-]+:v?\d+\.\d+\.\d+[\w.-]*@sha256:[0-9a-f]{64}$/;
    let count = 0;
    const inspect = (file, image) => {
      count++;
      ensure(problems, pinned.test(image), `${file} : image ${image} sans version complète et empreinte sha256`);
    };
    for (const file of composeFiles) {
      // A service that is built here carries a local name: its base image is read in its Dockerfile.
      for (const [name, service] of Object.entries(parse(read(file), { merge: true }).services ?? {})) {
        if (!service.build) { inspect(file, service.image ?? `absente du service ${name}`); continue; }
        ensure(problems, !service.build.dockerfile_inline, `${file} : service ${name}, Dockerfile en ligne non contrôlé`);
        const context = typeof service.build === 'string' ? service.build : service.build.context ?? '.';
        const dockerfile = path.posix.join(path.posix.dirname(file), context, service.build.dockerfile ?? 'Dockerfile');
        if (exists(dockerfile)) dockerfiles.add(dockerfile);
        else problems.push(`${file} : service ${name}, Dockerfile ${dockerfile} introuvable`);
      }
    }
    ensure(problems, dockerfiles.size > 0, 'aucun Dockerfile trouvé');
    for (const file of dockerfiles) {
      const text = read(file);
      const syntax = /^#\s*syntax\s*=\s*(\S+)/im.exec(text)?.[1];
      if (syntax) inspect(file, syntax);
      const stages = new Set(['scratch']);
      // Docker removes comment lines before it joins continued lines.
      for (const line of text.replace(/^[ \t]*#.*(\r?\n|$)/gm, '').replace(/\\[ \t]*\r?\n/g, ' ').split(/\r?\n/)) {
        const from = /^\s*FROM\s+(?:--\S+\s+)*(\S+)(?:\s+AS\s+(\S+))?/i.exec(line);
        // --from=<image> of COPY, and from=<image> of each RUN --mount: a stage name or number is not an image.
        const copied = /^\s*(COPY|ADD|RUN)\s/i.test(line) ? [...line.matchAll(/\s--(?:from=|mount=(?:\S*,)?from=)([^\s,]+)/gi)].map(([, image]) => image) : [];
        for (const image of [from?.[1], ...copied.filter((item) => !/^\d+$/.test(item))]) {
          if (image && !stages.has(image.toLowerCase())) inspect(file, image);
        }
        if (from?.[2]) stages.add(from[2].toLowerCase());
      }
    }
    return `${count} références d'images tierces`;
  },

  async privacy(problems) {
    const files = run('git', ['ls-files', '-z', '-co', '--exclude-standard'], { cwd: ROOT }).out.split('\0').filter((file) => file && exists(file));
    const user = process.env.USERNAME ?? process.env.USER ?? '';
    const patterns = [[/[A-Z]:[\\/]+Users[\\/]+(?!<)[\w.-]+/i, 'chemin personnel'], [/\/home\/(?!runner\b)[a-z][\w-]+\//, 'chemin personnel'], [/-----BEGIN [A-Z ]*PRIVATE KEY-----/, 'clé privée'],
      ...[/\bgh[pousr]_[A-Za-z0-9]{30,}\b/, /\bgithub_pat_\w{40,}\b/, /\bsk-[\w-]{24,}\b/, /\bAKIA[0-9A-Z]{16}\b/, /\bxox[baprs]-[A-Za-z0-9-]{20,}\b/]
        .map((pattern) => [pattern, 'jeton'])];
    if (user.length > 3 && !['runner', 'root'].includes(user)) {
      const literal = user.replace(/[.*+?^${}()|[\]\\]/g, String.raw`\$&`);
      patterns.push([new RegExp(String.raw`(?<!\w)${literal}(?!\w)`, 'i'), 'nom de session']);
    }
    for (const file of files) {
      const content = fs.readFileSync(path.join(ROOT, file));
      if (content.includes(0)) continue;
      for (const [pattern, label] of patterns) ensure(problems, !pattern.test(content.toString('utf8')), `${file} : ${label}`);
    }
    return `${files.length} fichiers`;
  },
};

let failures = 0;
const unknown = (only ?? []).filter((name) => !checks[name]);
if (unknown.length) { console.error(`Contrôle inconnu : ${unknown.join(', ')}. Disponibles : ${Object.keys(checks).join(', ')}`); process.exit(1); }
for (const [name, check] of Object.entries(checks)) {
  if (only && !only.includes(name)) continue;
  const problems = [];
  const warnings = [];
  let summary = '';
  let state = 'OK';
  try {
    summary = await check(problems, warnings);
    if (problems.length) state = 'ÉCHEC';
  } catch (error) {
    // A mandatory check that cannot run is a failure, never a silent success.
    state = 'NON EXÉCUTÉ';
    problems.push(String(error.message ?? error));
  }
  if (problems.length) failures++;
  console.log(`${state.padEnd(12)} ${name}${summary ? ` : ${summary}` : ''}`);
  for (const problem of problems) console.log(`             - ${problem.trim()}`);
  for (const warning of warnings) console.log(`             ! avertissement ${warning.trim()}`);
}
console.log(failures ? `\n${failures} contrôle(s) en échec.` : '\nFondations conformes.');
process.exit(failures ? 1 : 0);

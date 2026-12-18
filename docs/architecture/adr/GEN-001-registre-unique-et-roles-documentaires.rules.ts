/// <reference path="../rules.d.ts" />

const REGISTRY = "docs/architecture/adr";
const INDEX = "docs/architecture/arc42/09-decisions.md";
const PREFIXES: Record<string, string> = { architecture: "ARCH", backend: "BE", frontend: "FE", data: "DATA", general: "GEN", security: "SEC" };
const ADR_FILE = /^((?:ARCH|BE|FE|DATA|GEN|SEC)-\d{3})-[a-z0-9-]+\.md$/;
// The second form is the numbering used by external links: only the correspondence page may cite it.
const ADR_ID = /\b(?:(?:ARCH|BE|FE|DATA|GEN|SEC)-\d{3}|ADR-\d{4})\b/;
const REQUIRED_SECTIONS = [
  "Context",
  "Decision",
  "Do's and Don'ts",
  "Consequences",
  "Compliance and Enforcement",
  "References",
];

const baseName = (path: string): string => path.split("/").pop() ?? path;

async function registryFiles(ctx: RuleContext): Promise<string[]> {
  const files = await ctx.glob(`${REGISTRY}/*.md`);
  return files.sort();
}

async function frontmatter(ctx: RuleContext, file: string): Promise<Record<string, YamlValue>> {
  return (await ctx.readYAML(file)).frontmatter ?? {};
}

export default {
  rules: {
    "adr-id-matches-file-name": {
      description: "Each ADR is named <PREFIX>-NNN-<slug>.md after its domain, carries the same id, and owns its number",
      severity: "error",
      async check(ctx) {
        const files = await registryFiles(ctx);
        if (files.length === 0) {
          ctx.report.violation({ message: `No ADR found in ${REGISTRY}: nothing can be verified.`, file: INDEX });
        }
        const owners = new Map<string, string>();
        for (const file of files) {
          const expected = ADR_FILE.exec(baseName(file))?.[1];
          const { id, domain } = await frontmatter(ctx, file);
          if (expected === undefined || id !== expected || PREFIXES[String(domain)] !== expected.split("-")[0]) {
            ctx.report.violation({
              message: `File name, id and domain disagree: ${baseName(file)} carries id ${String(id ?? "(missing)")} in domain ${String(domain)}.`,
              file,
              fix: "Name the file <PREFIX>-NNN-<slug>.md with the prefix of its domain, and repeat <PREFIX>-NNN in its id.",
            });
            continue;
          }
          const owner = owners.get(expected);
          if (owner !== undefined) {
            ctx.report.violation({ message: `${expected} is already used by ${owner}.`, file });
          }
          owners.set(expected, file);
        }
      },
    },

    "adr-heading-matches-title": {
      description: "The level-one heading of an ADR repeats its title",
      severity: "error",
      async check(ctx) {
        for (const file of await registryFiles(ctx)) {
          const { title } = await frontmatter(ctx, file);
          const heading = (await ctx.readFile(file)).split(/\r?\n/).find((line) => line.startsWith("# "));
          if (heading !== `# ${String(title)}`) {
            ctx.report.violation({ message: `Heading "${heading ?? "(missing)"}" differs from title "${String(title)}".`, file });
          }
        }
      },
    },

    "adr-status-matches-index": {
      description: "Each ADR has one index row that repeats its status and date",
      severity: "error",
      async check(ctx) {
        const rows = (await ctx.readFile(INDEX)).split(/\r?\n/).filter((line) => /^\| \[[A-Z]+-\d{3}\]/.test(line));
        const files = await registryFiles(ctx);
        for (const file of files) {
          const [, status, date] = /^\*\*Statut : (\p{L}+) \((\d{4}-\d{2}-\d{2})\)\.\*\*/mu.exec(await ctx.readFile(file)) ?? [];
          const row = rows.find((line) => line.includes(`](../adr/${baseName(file)})`));
          if (status === undefined) {
            ctx.report.violation({ message: "Missing line **Statut : <status> (<date>).**", file });
          } else if (row === undefined) {
            ctx.report.violation({ message: `${baseName(file)} has no row in ${INDEX}.`, file });
          } else if (row.split("|")[4]?.trim() !== status || row.split("|")[5]?.trim() !== date) {
            ctx.report.violation({ message: `Status "${status}" or date ${date} differs from the index row.`, file });
          }
        }
        if (rows.length !== files.length) {
          ctx.report.violation({ message: `The index lists ${rows.length} ADRs, the registry holds ${files.length}.`, file: INDEX });
        }
      },
    },

    "adr-has-required-sections": {
      description: "Each ADR keeps the sections read by archgate review-context and by reviewers",
      severity: "error",
      async check(ctx) {
        for (const file of await registryFiles(ctx)) {
          const lines = (await ctx.readFile(file)).split(/\r?\n/);
          for (const section of REQUIRED_SECTIONS.filter((name) => !lines.includes(`## ${name}`))) {
            ctx.report.violation({ message: `Missing section "## ${section}".`, file });
          }
        }
      },
    },

    "registry-is-unique": {
      description: "docs/architecture/adr holds every decision and nothing else, except the templates in gabarit/",
      severity: "error",
      async check(ctx) {
        for (const file of await ctx.glob(`${REGISTRY}/**/*`)) {
          if (file.startsWith(`${REGISTRY}/gabarit/`)) continue;
          const decision = baseName(file).replace(/\.rules\.ts$/, ".md");
          if (!ADR_FILE.test(decision)) ctx.report.violation({ message: `${file} is not a decision.`, file, fix: "Move it out of the registry." });
        }
        for (const directory of [".archgate/adrs", "docs/adr"]) {
          for (const file of await ctx.glob(`${directory}/**/*`)) {
            if (baseName(file) === "README.md") continue;
            ctx.report.violation({ message: `${file} competes with the registry ${REGISTRY}.`, file, fix: `Move it to ${REGISTRY}.` });
          }
        }
      },
    },

    "adr-references-resolve": {
      description: "Every HEIMDALL ADR id cited in documentation or OpenSpec exists in the registry",
      severity: "error",
      async check(ctx) {
        const known = new Set((await registryFiles(ctx)).map((file) => ADR_FILE.exec(baseName(file))?.[1]));
        for (const pattern of ["*.md", "docs/**/*.md", "openspec/changes/**/*.md", "openspec/specs/**/*.md"]) {
          for (const match of await ctx.grepFiles(ADR_ID, pattern)) {
            if (match.file === "docs/adr/README.md") continue;
            // Lines about a reference project cite that project's own registry.
            if (/argos|minos|morpheus|nexus|jarvis/i.test(match.content)) continue;
            for (const [id] of match.content.matchAll(new RegExp(ADR_ID, "g"))) {
              if (!known.has(id)) {
                ctx.report.violation({ message: `${id} is cited but absent from ${REGISTRY}.`, file: match.file, line: match.line });
              }
            }
          }
        }
      },
    },
  },
} satisfies RuleSet;

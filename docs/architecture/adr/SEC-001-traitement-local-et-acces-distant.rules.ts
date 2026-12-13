/// <reference path="../rules.d.ts" />

const SETTINGS = "prototypes/quarkus-gateway/src/main/resources/application.properties";
const LOOPBACK = /^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:\d+)?(\/|$)/;

export default {
  rules: {
    "engine-defaults-to-loopback": {
      description: "Every engine URL shipped in the prototype configuration defaults to loopback",
      // The decision is proposed: the rule informs until the owner accepts it.
      severity: "warning",
      async check(ctx) {
        const matches = await ctx.grep(SETTINGS, /^[^#]*https?:\/\//);
        if (matches.length === 0) {
          ctx.report.warning({ message: "No engine URL found: the rule cannot verify the default destination.", file: SETTINGS });
        }
        for (const match of matches) {
          for (const [url] of match.content.matchAll(/https?:\/\/[^\s}"]+/g)) {
            if (!LOOPBACK.test(url)) {
              ctx.report.warning({ message: `Default destination ${url} is not loopback.`, file: SETTINGS, line: match.line });
            }
          }
        }
      },
    },
  },
} satisfies RuleSet;

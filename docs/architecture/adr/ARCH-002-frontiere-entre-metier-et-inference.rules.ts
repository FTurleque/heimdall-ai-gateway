/// <reference path="../rules.d.ts" />

const CONTRACT = "docs/api/heimdall.yaml";
const REQUEST_SCHEMAS = ["Input", "VectorInput"];
const ROUTING_PROPERTIES = ["model", "url", "host", "endpoint", "provider", "client", "clientId", "options"];

type Mapping = { [key: string]: YamlValue };
const asMapping = (value: YamlValue | undefined): Mapping =>
  typeof value === "object" && value !== null && !Array.isArray(value) ? value : {};

export default {
  rules: {
    "contract-exposes-no-routing-choice": {
      description: "Request schemas reject unknown properties and declare no routing choice",
      // The decision is proposed: the rule informs until the owner accepts it.
      severity: "warning",
      async check(ctx) {
        const contract = asMapping((await ctx.readYAML(CONTRACT)).content);
        const schemas = asMapping(asMapping(contract.components).schemas);
        for (const schema of REQUEST_SCHEMAS) {
          const input = asMapping(schemas[schema]);
          if (input.additionalProperties !== false) {
            ctx.report.warning({ message: `components.schemas.${schema} must set additionalProperties: false.`, file: CONTRACT });
          }
          const declared = Object.keys(asMapping(input.properties));
          for (const name of declared.filter((property) => ROUTING_PROPERTIES.includes(property))) {
            ctx.report.warning({ message: `${schema} declares the routing property "${name}".`, file: CONTRACT });
          }
        }
      },
    },
  },
} satisfies RuleSet;

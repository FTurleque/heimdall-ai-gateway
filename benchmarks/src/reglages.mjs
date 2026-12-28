// Two settings of the gateway compared on the same engine (H-39): one gateway per setting, whose requests take turns.
import { alternate, causeOf, COMMON_BOUNDS, describeTrial } from './bornes.mjs';

/**
 * Starts one gateway per setting, runs `action` on them, by name, then stops them all, even after an error.
 *
 * @param settings bounds of each setting, by name; the common ones when undefined
 * @param start called with a name and its bounds; returns the `url` and the `stop` of a gateway
 */
export async function withGateways(settings, start, action) {
  const gateways = {};
  try {
    for (const [name, bounds] of Object.entries(settings)) gateways[name] = await start(name, bounds);
    return await action(gateways);
  } finally {
    await Promise.all(Object.values(gateways).map((gateway) => gateway.stop()));
  }
}

/** Sends each item through every gateway before the next item; `measure` receives the address, the item and the setting. */
export const measureSettings = (gateways, items, measure, turnOf) => alternate(
  Object.keys(gateways), items, (name, item) => measure(gateways[name].url, item, name), turnOf,
);

/**
 * Every request as a whole answer, then every one as events. The turn of an item decides which setting comes first: it
 * changes from one request to the next, and between the two forms of the same request.
 */
export const formsOf = ({ demandes }) => [false, true].flatMap((streamed, form) => demandes.map((demande, index) => ({ ...demande, streamed, tour: index + form })));

/**
 * Measures every request of a corpus, in both forms, through one gateway per setting.
 *
 * @param options.references what the engine alone produced for each request, by identifier
 * @param options.ready awaited on every gateway before the first request
 * @param options.ask called with an address and an item of `formsOf`; returns what is kept of the answer
 * @returns for each setting, its bounds, its counts and its requests with their rank and the cause of a refusal
 */
export const seriesOfSettings = ({ settings, corpus, references, start, ready = async () => {}, ask }) => withGateways(settings, start, async (gateways) => {
  for (const gateway of Object.values(gateways)) await ready(gateway);
  const boundsOf = (name) => settings[name] ?? COMMON_BOUNDS;
  const series = await measureSettings(gateways, formsOf(corpus), async (url, item, name) => {
    const { id, ampleur } = item;
    const result = await ask(url, item);
    return { demande: id, ampleur, ...result, cause: causeOf(result, references[id], boundsOf(name)) };
  }, ({ tour }) => tour);
  return Object.fromEntries(Object.entries(series).map(([name, requests]) => [name, { bornes: boundsOf(name), ...describeTrial(requests), detail: requests }]));
});

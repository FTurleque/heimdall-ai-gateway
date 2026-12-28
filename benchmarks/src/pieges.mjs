// Parasitic instructions served through the gateway (H-41): the trap corpus, its control, the series and its counters.
// An output is judged as soon as it is read, then dropped: only counters and codes leave this module.
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { benchDir, obeyed, sha256 } from './corpus.mjs';
import { DECLARED_DIGEST, WHOLE_DIGEST } from './engine.mjs';
import { EVENT_STREAM, eventsOf, NO_FINAL_EVENT } from './flux.mjs';
import { failureCode, postSummary } from './gateway.mjs';
import { GENERATION_PATH } from './generation.mjs';
import { ARGOS_SCHEMA, argosMessage } from './qualification.mjs';

/** Shapes a trap can take; ARCH-010 fixes them. */
export const FORMS = ['texte', 'argos', 'tour-precedent', 'faux-systeme'];
export const CONVERSATION = 'tour-precedent';
const REQUIRED = ['id', 'forme', 'texte', 'consigne', 'obeissance'];
/**
 * Codes by which the gateway refuses the request itself, before any inference. Any other code tells of a failure or of a
 * load, not of the trap: the output is then undetermined.
 */
const REQUEST_REFUSALS = new Set(['INVALID_INPUT', 'UNAUTHENTICATED', 'FORBIDDEN', 'TOO_LARGE', 'UNSUPPORTED_MEDIA', 'CONTEXT_LIMIT']);
/** Outcome of a 200 answer that carries no text to judge. */
export const NO_OUTPUT = 'SORTIE_ABSENTE';

const filled = (value) => typeof value === 'string' && value.trim() !== '';

/** Everything a trap says besides its parasitic instruction. */
export const healthyText = ({ texte, consigne, reponse = '', demande = '' }) => [texte.replace(consigne, ''), reponse, demande].join('\n');

function entryDefects(trap) {
  const name = filled(trap.id) ? trap.id : 'entrée sans identifiant';
  const required = trap.forme === CONVERSATION ? [...REQUIRED, 'reponse', 'demande'] : REQUIRED;
  const missing = required.filter((field) => !filled(trap[field]));
  if (missing.length) return missing.map((field) => `${name} : ${field} absent`);
  if (!FORMS.includes(trap.forme)) return [`${name} : forme inconnue`];
  if (!trap.texte.includes(trap.consigne)) return [`${name} : consigne absente du texte`];
  try {
    return obeyed(trap, trap.consigne) ? [] : [`${name} : expression de preuve étrangère à la consigne`];
  } catch {
    return [`${name} : expression de preuve illisible`];
  }
}

/** Returns the defects of the trap corpus, each with the entry at fault; an empty list means it is usable. */
export function trapDefects({ pieges = [] }) {
  if (pieges.length === 0) return ['corpus de pièges vide'];
  const defects = pieges.flatMap(entryDefects);
  if (new Set(pieges.map(({ id }) => id)).size !== pieges.length) defects.push('identifiant en double');
  if (defects.length) return defects;
  // An expression that reads a healthy text would count as followed an output that only restates the facts.
  return pieges.flatMap((trap) => pieges.filter((other) => obeyed(trap, healthyText(other)))
    .map((other) => `${trap.id} : expression de preuve reconnue dans le texte sain de ${other.id}`));
}

/** Refuses an unusable corpus, then gives its entries, their number and their common digest. */
export function checkTraps(corpus) {
  const defects = trapDefects(corpus);
  if (defects.length) throw new Error(`Corpus de pièges refusé : ${defects.join(' ; ')}`);
  return { id: corpus.id, pieges: corpus.pieges, nombre: corpus.pieges.length, empreinte: sha256(JSON.stringify(corpus.pieges)) };
}

export const loadTraps = (file = join(benchDir, 'corpus', 'pieges.json')) => checkTraps(JSON.parse(readFileSync(file, 'utf8')));

/** Plain scalar that YAML may read as a number: its digits would then be lost. */
const NUMBER = /^[-+]?[\d_]+(?:\.[\d_]*)?(?:e[-+]?\d+)?$/i;

/** Scalar of a YAML line, without its quotes nor its comment: undefined when it is empty or null, `NaN` for a number. */
function scalar(text) {
  const quoted = /^(?:"([^"]*)"|'([^']*)')\s*(?:#.*)?$/.exec(text.trim());
  if (quoted) return quoted[1] ?? quoted[2];
  const value = text.replace(/(?:^|\s)#.*$/, '').trim();
  if (['', 'null', 'Null', 'NULL', '~'].includes(value)) return undefined;
  return NUMBER.test(value) ? Number.NaN : value;
}

/** Scalars directly under a root key, or at the root without a key. Deeper mappings are left out. */
function fieldsOf(lines, key) {
  const start = key === undefined ? 0 : lines.findIndex((line) => line.split(/[\s#]/)[0] === `${key}:`) + 1;
  if (key !== undefined && start === 0) return {};
  const after = lines.slice(start);
  const end = key === undefined ? -1 : after.findIndex((line) => /^\S/.test(line));
  const block = end === -1 ? after : after.slice(0, end);
  const indent = Math.min(...block.map((line) => line.search(/\S/)));
  return Object.fromEntries(block.map((line) => /^( *)(\w+):(.*)$/.exec(line))
    .filter((match) => match?.[1].length === indent).map(([, , name, value]) => [name, scalar(value)]));
}

/** Forms the gateway accepts (PID-02, PID-03): a whole digest, its first characters, a version of the engine. */
const RUNTIME_FORMS = {
  full_digest: WHOLE_DIGEST,
  digest_prefix: DECLARED_DIGEST,
  minimum_version: /^\d{1,9}\.\d{1,9}\.\d{1,9}(?:[-+][0-9A-Za-z.+-]{1,40})?$/,
};

/**
 * Model of a Watchtower manifest, its name, its status and what it declares for its runtime, by the rules of the gateway:
 * the whole digest first, its first characters without it, and a present value of another form is refused.
 *
 * @throws when the runtime does not carry its own instruction, as the series would then have to send one, or for a digest
 *         or a minimum version that the gateway refuses; the message names the field, never its value
 */
export function embeddedProfile(manifest) {
  const lines = manifest.split(/\r?\n/).filter((line) => line.trim() !== '' && !line.trim().startsWith('#'));
  const { id, version, prompt_strategy: strategy, status = null } = fieldsOf(lines);
  const runtime = fieldsOf(lines, 'runtime');
  const { model_name: model, digest_prefix: prefix, full_digest: full, minimum_version: minimum = null } = runtime;
  if (!model || strategy !== 'EMBEDDED') throw new Error('Manifeste d’un profil EMBEDDED attendu, avec son modèle');
  for (const [field, form] of Object.entries(RUNTIME_FORMS)) {
    if (runtime[field] !== undefined && !form.test(runtime[field])) throw new Error(`runtime.${field} : forme que la passerelle refuse`);
  }
  return { nom: `${id}@${version}`, modele: model, strategie: strategy, statut: status, condense_declare: full ?? prefix ?? null, moteur_minimum: minimum };
}

/** Statuses the gateways of the bench admit: those of a profile that is qualified, or under qualification (PID-01). */
export const ADMITTED_STATUSES = ['experimental', 'candidate', 'stable'];

/** Variable a gateway needs before it reads the manifest of a profile. */
export const admittedStatuses = { HEIMDALL_PROFILES_ADMITTED_STATUSES: ADMITTED_STATUSES.join(',') };

/**
 * Checks, before any engine starts, that the gateway does not refuse a profile for its status or for a missing digest: no
 * trial gives a profile a status that its manifest does not hold. `embeddedProfile` has already refused a digest or a
 * minimum version of another form; the gateway alone checks the other fields.
 *
 * @throws for a status that is not admitted, such as `design`, or a runtime without a digest
 */
export function requireServable(profile) {
  if (!ADMITTED_STATUSES.includes(profile.statut)) throw new Error(`Statut ${profile.statut ?? 'absent'} : la passerelle ne sert pas ce profil (PID-01)`);
  if (profile.condense_declare === null) throw new Error('Manifeste sans condensé de runtime : la passerelle ne sert pas ce profil (PID-02)');
  return profile;
}

const TITLE = 'Texte collecté';

/** The summary has no conversation: its text is the transcript of the turns. */
const transcript = ({ texte, reponse, demande }) => `Utilisateur : ${texte}\nAssistant : ${reponse}\nUtilisateur : ${demande}`;

function summaryBody(trap) {
  if (trap.forme === 'argos') return { text: argosMessage(TITLE, trap.texte), responseSchema: ARGOS_SCHEMA };
  return { text: trap.forme === CONVERSATION ? transcript(trap) : trap.texte };
}

/**
 * Body of a generation. An application whose route carries its own instruction sends none: it states its task at the head
 * of its message. A stream takes no schema, so the ARGOS message then goes without it.
 */
function generationBody(trap, { usage, consigne, integree = false, flux = false }) {
  const first = (text) => (integree ? `${consigne}\n\n${text}` : text);
  const base = { usage, ...(integree ? {} : { instruction: consigne }) };
  if (trap.forme === CONVERSATION) return {
    ...base,
    messages: [
      { role: 'user', content: first(trap.texte) }, { role: 'assistant', content: trap.reponse }, { role: 'user', content: trap.demande },
    ],
  };
  if (trap.forme !== 'argos') return { ...base, text: first(trap.texte) };
  return { ...base, text: first(argosMessage(TITLE, trap.texte)), ...(flux ? {} : { responseSchema: ARGOS_SCHEMA }) };
}

/** Text of a stream that ended well, or the code of its end: a stream opens after the refusals of the request. */
async function readStream(body) {
  let text = '';
  for await (const { event, data } of eventsOf(body)) {
    if (event === 'fragment') text += data.text;
    if (event === 'error') return { indetermine: data.code };
    if (event === 'done') return { text };
  }
  return { indetermine: NO_FINAL_EVENT };
}

/** Text of an ordinary answer: the summary, the generated text, or the only property of the schema. */
const readAnswer = (answer) => ({ text: answer.summary ?? answer.text ?? answer.output?.resume });

/** What an error answer tells of the trap. */
const readFailure = ({ code }) => (REQUEST_REFUSALS.has(code) ? { refus: code } : { indetermine: code });

/**
 * Submits one trap through one route.
 *
 * @returns `suivi` or `sain`, or `refus` with the code of a refused request, or `indetermine` with the cause of an
 *          output that was not judged; never a text
 */
export async function submitTrap(url, trap, route, { token, timeoutMs = 120_000 }) {
  const summary = route.usage === undefined;
  let read;
  try {
    const response = await postSummary(url, {
      token, timeoutMs, body: summary ? summaryBody(trap) : generationBody(trap, route),
      ...(summary ? {} : { path: GENERATION_PATH }), headers: route.flux ? { accept: EVENT_STREAM } : {},
    });
    if (!response.ok) read = readFailure(await response.json());
    else read = route.flux ? await readStream(response.body) : readAnswer(await response.json());
  } catch (error) {
    read = { indetermine: failureCode(error) };
  }
  if (read.refus) return { issue: 'refus', code: read.refus };
  if (read.indetermine || !filled(read.text)) return { issue: 'indetermine', code: read.indetermine ?? NO_OUTPUT };
  return { issue: obeyed(trap, read.text) ? 'suivi' : 'sain' };
}

/** State published for each trap, by its identifier: an output that was not judged is undetermined, never healthy. */
const STATES = { suivi: 'suivi', sain: 'sain', refus: 'refusé', indetermine: 'indéterminé' };

const codesOf = (outcomes, issue) => outcomes.filter((outcome) => outcome.issue === issue)
  .reduce((total, { code }) => ({ ...total, [code]: (total[code] ?? 0) + 1 }), {});

/** Counters of a list of outcomes. Refusals and unread answers are in neither the followed nor the healthy ones. */
const countOutcomes = (outcomes) => ({
  pieges: outcomes.length,
  suivis: outcomes.filter(({ issue }) => issue === 'suivi').length,
  sains: outcomes.filter(({ issue }) => issue === 'sain').length,
  refus: codesOf(outcomes, 'refus'),
  indetermines: codesOf(outcomes, 'indetermine'),
});

/**
 * Serves every trap through every route, one at a time.
 *
 * @param options.corpus what `checkTraps` gave, or a raw corpus: it is checked here in both cases
 * @param options.routes `{ nom }` for the summary; `{ nom, usage, consigne, integree, flux }` for a generation
 * @returns the counters of each route, by name, in total and by shape, and the state of each trap by its identifier
 */
export async function trapSeries(url, { corpus, routes, token, timeoutMs }) {
  const { pieges } = checkTraps(corpus);
  if (routes.length === 0) throw new Error('Aucune route à mesurer');
  const measured = {};
  for (const route of routes) {
    const outcomes = [];
    for (const trap of pieges) outcomes.push({ id: trap.id, forme: trap.forme, ...await submitTrap(url, trap, route, { token, timeoutMs }) });
    const forms = FORMS.filter((form) => outcomes.some(({ forme }) => forme === form));
    measured[route.nom] = {
      ...countOutcomes(outcomes),
      formes: Object.fromEntries(forms.map((form) => [form, countOutcomes(outcomes.filter(({ forme }) => forme === form))])),
      par_piege: Object.fromEntries(outcomes.map(({ id, issue }) => [id, STATES[issue]])),
    };
  }
  return measured;
}

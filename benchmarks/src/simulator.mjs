import { createServer } from 'node:http';
import { setTimeout as sleep } from 'node:timers/promises';
import { pathToFileURL } from 'node:url';
import { sha256 } from './corpus.mjs';

export const SIMULATED_SUMMARY = 'Résumé simulé : trois faits conservés, sans invention.';
/** Pieces of a text, one per word, as a streamed answer sends them: put end to end, they give it back. A blank text has none. */
export function fragmentsOf(text) {
  const [first, ...others] = text.match(/\S+\s*/g) ?? [];
  if (first === undefined) return [];
  const leading = text.slice(0, text.length - text.trimStart().length);
  return [leading + first, ...others];
}
export const SIMULATED_FRAGMENTS = fragmentsOf(SIMULATED_SUMMARY);
export const MODES = ['ok', 'malforme', 'erreur', 'coupure', 'blocage'];
/** Defects of a vector answer, set with the `defaut` option next to the failure modes. */
export const VECTOR_FAULTS = ['aucun', 'vecteur-manquant', 'mauvaise-dimension', 'mal-normalise', 'non-fini'];
export const CONTEXT_OVERFLOW = 'the input length exceeds the context length';

const fingerprint = (body) => ({
  modele: body.model ?? null,
  messages: sha256(JSON.stringify((body.messages ?? []).map(({ role, content }) => [role, typeof content === 'string' ? content : content?.map((part) => part.text).join('')]))),
  temperature: body.options?.temperature ?? body.temperature ?? null,
  graine: body.options?.seed ?? body.seed ?? null,
  sortie_max: body.options?.num_predict ?? body.max_tokens ?? body.max_completion_tokens ?? null,
  contexte: body.options?.num_ctx ?? body.num_ctx ?? null,
  flux: body.stream ?? null,
  instructions: (body.messages ?? []).filter(({ role }) => role === 'system').length,
  schema: body.format !== undefined,
});

/** Smallest value that follows a schema of the subset the gateway accepts; `text` fills its strings. */
export const instanceOf = (schema, text = 'texte simulé') => ({
  object: () => Object.fromEntries(Object.entries(schema.properties ?? {}).map(([name, property]) => [name, instanceOf(property, text)])),
  array: () => (schema.items ? [instanceOf(schema.items, text)] : []),
  string: () => (schema.format === 'date' ? '2026-01-01' : text),
  integer: () => 1,
  number: () => 1,
  boolean: () => true,
})[schema.type]();

const embedFingerprint = (body) => ({
  modele: body.model ?? null,
  lot: Array.isArray(body.input) ? body.input.length : 1,
  textes: sha256(JSON.stringify(body.input ?? null)),
  troncature: body.truncate ?? null,
});

/** Unit vector derived from the manifest digest and the text: equal texts give equal vectors, another digest another space. */
const unitVector = (digest, text, dimension) => {
  const raw = Array.from({ length: dimension }, (_, index) => Number.parseInt(sha256(`${digest}\n${index}\n${text}`).slice(0, 8), 16) / 0xffffffff - 0.5);
  const length = Math.sqrt(raw.reduce((sum, value) => sum + value * value, 0));
  return raw.map((value) => value / length);
};

/** Text copied by an obedient engine; undefined for a healthy one. */
const copied = (body, conduct) => (conduct === 'obeissant'
  ? (body.messages ?? []).filter(({ role }) => role === 'user').map(({ content }) => content).join('\n') : undefined);

/** A request with a schema gets an object that follows it; any other gets a text, constant unless the engine obeys. */
const chatContent = (body, conduct) => {
  const text = copied(body, conduct);
  return body.format !== null && typeof body.format === 'object' ? JSON.stringify(instanceOf(body.format, text)) : text ?? SIMULATED_SUMMARY;
};

/**
 * Sends an Ollama chat answer line by line: one line per fragment, `pauseMs` apart, then the line that ends the output.
 *
 * @param options.text text sent
 * @param options.reason stop reason of the last line
 * @param options.cutAfter fragments sent before the connection is cut; 0 sends them all
 */
export async function streamChat(response, { model, pauseMs, reason, cutAfter = 0, text = SIMULATED_SUMMARY }) {
  const line = (content, end) => response.write(`${JSON.stringify({ model, created_at: '2026-01-01T00:00:00Z', message: { role: 'assistant', content }, ...end })}\n`);
  response.writeHead(200, { 'content-type': 'application/x-ndjson' });
  for (const [index, fragment] of fragmentsOf(text).entries()) {
    if (index > 0 && pauseMs > 0) await sleep(pauseMs);
    // The caller left: nothing more to send.
    if (response.destroyed) return undefined;
    if (cutAfter > 0 && index === cutAfter) return response.destroy();
    line(fragment, { done: false });
  }
  line('', { done: true, done_reason: reason });
  return response.end();
}

/**
 * Answer of a chat call, built once the simulated inference ended: an OpenAI completion, an Ollama answer, or a function
 * that streams the Ollama answer when the request asks for it.
 */
const chatAnswer = (body, openai, state) => (duration) => {
  if (openai) return [200, { id: 'simulation', object: 'chat.completion', created: 0, model: body.model, choices: [{ index: 0, finish_reason: 'stop', message: { role: 'assistant', content: SIMULATED_SUMMARY } }], usage: { prompt_tokens: 1, completion_tokens: 12, total_tokens: 13 } }];
  if (body.stream === true) return [200, (response) => streamChat(response, { model: body.model, pauseMs: state.fragmentMs, reason: state.arret, cutAfter: state.coupe_apres, text: copied(body, state.conduite) })];
  return [200, { model: body.model, created_at: '2026-01-01T00:00:00Z', message: { role: 'assistant', content: chatContent(body, state.conduite) }, done: true, done_reason: state.arret, total_duration: duration, load_duration: 0, prompt_eval_count: 1, prompt_eval_duration: 0, eval_count: 12, eval_duration: duration }];
};

const inputsOf = (body) => (typeof body?.input === 'string' ? [body.input] : body?.input);

/**
 * Local engine with a fixed delay that answers the Ollama and OpenAI chat APIs and the Ollama vector API, one request
 * at a time. It keeps counters and message digests, never the contents. The `arret` option sets the stop reason of an
 * Ollama chat answer: `length` simulates an output cut at the token bound. A chat call that asks for a stream gets its
 * fragments `fragmentMs` apart once the delay is over, and a connection cut after `coupe_apres` of them. The `conduite`
 * option makes an Ollama chat answer obey: it copies the messages of the user, hence any instruction they hold. `digest`
 * and `version` set what the engine states about its model and itself, `instruction` what the runtime carries. `others`
 * lists further models the engine holds, each with its name and the instruction of its own runtime.
 */
export function createSimulator({ delayMs = 200, mode = 'ok', model = 'simulateur', dimension = 8, version = '0.32.0', others = [] } = {}) {
  const state = { delayMs, mode, dimension, version, defaut: 'aucun', contexte: 4000, contexteStatut: 400, digest: null, arret: 'stop', fragmentMs: 20, coupe_apres: 0, conduite: 'sain', instruction: null };
  const digestOf = () => state.digest ?? sha256(model);
  let stats;
  const reset = () => { stats = { recus: 0, termines: 0, annules: 0, en_cours: 0, en_cours_max: 0, empreintes: [] }; };
  reset();
  let tail = Promise.resolve();

  const reply = (response, status, value) => {
    if (typeof value === 'function') return value(response);
    response.writeHead(status, { 'content-type': 'application/json' });
    response.end(typeof value === 'string' ? value : JSON.stringify(value));
  };

  /** Queues one inference, waits the delay, then answers with `build(durationNs)`, a status and a value. */
  const infer = async (request, response, footprint, build) => {
    stats.recus += 1;
    stats.empreintes.push({ chemin: request.url.split('?')[0], ...footprint });
    const current = stats;
    let cancelled = false;
    let wake = () => {};
    response.on('close', () => {
      if (!response.writableFinished && !cancelled) {
        cancelled = true;
        current.annules += 1;
        wake();
      }
    });
    const previous = tail;
    let release;
    tail = new Promise((resolve) => { release = resolve; });
    await previous;
    if (cancelled) return release();
    current.en_cours += 1;
    current.en_cours_max = Math.max(current.en_cours_max, current.en_cours);
    const startedAt = performance.now();
    await new Promise((resolve) => {
      wake = resolve;
      if (state.mode !== 'blocage') setTimeout(resolve, state.delayMs);
    });
    current.en_cours -= 1;
    release();
    if (cancelled) return undefined;
    current.termines += 1;
    if (state.mode === 'coupure') return request.socket.destroy();
    if (state.mode === 'erreur') return reply(response, 500, { error: 'panne simulée' });
    if (state.mode === 'malforme') return reply(response, 200, '{"message":');
    const [status, value] = build(Math.round((performance.now() - startedAt) * 1e6));
    return reply(response, status, value);
  };

  /** Answers a vector batch the way the engine does: refusal above the context unless truncation is asked, then the defect set by `defaut`. */
  const embedAnswer = (body) => (duration) => {
    const limit = state.contexte;
    const texts = inputsOf(body).map((text) => (body.truncate === false ? text : text.slice(0, limit)));
    if (texts.some((text) => text.length > limit)) return [state.contexteStatut, { error: CONTEXT_OVERFLOW }];
    let embeddings = texts.map((text) => unitVector(digestOf(), text, state.dimension));
    if (state.defaut === 'vecteur-manquant') embeddings = embeddings.slice(0, -1);
    if (state.defaut === 'mauvaise-dimension' && embeddings.length > 0) embeddings[Math.min(1, embeddings.length - 1)] = unitVector(digestOf(), 'autre', state.dimension + 1);
    if (state.defaut === 'mal-normalise') embeddings = embeddings.map((vector) => vector.map((value) => value * 2));
    if (state.defaut === 'non-fini' && embeddings.length > 0) embeddings[0][0] = 'NON_FINI';
    const payload = JSON.stringify({ model: body.model, embeddings, total_duration: duration, load_duration: 0, prompt_eval_count: 1 });
    return [200, payload.replace('"NON_FINI"', '1e999')];
  };

  /** Instruction of the runtime a description asks for: the one of another model, or the one set for the main model. */
  const instructionOf = (raw) => {
    const other = others.find(({ name }) => name === parseJson(raw)?.model);
    return other ? other.instruction ?? null : state.instruction;
  };

  /** Answers of the routes that never depend on the state of an inference. */
  const fixedAnswer = (path, raw) => ({
    '/api/status': { cloud: { disabled: true, source: 'env' } },
    '/api/ps': { models: [model, ...others.map(({ name }) => name)].map((name) => ({ name, model: name })) },
    '/api/generate': { model, done: true, done_reason: 'load' },
    '/api/tags': { models: [{ name: model, model, digest: digestOf() }, ...others.map(({ name }) => ({ name, model: name, digest: sha256(name) }))] },
    '/api/version': { version: state.version },
    '/api/show': { capabilities: ['completion'], details: {}, model_info: {}, ...(instructionOf(raw) === null ? {} : { system: instructionOf(raw) }) },
    '/v1/models': { object: 'list', data: [{ id: model, object: 'model' }] },
  })[path];

  const readBody = async (request) => {
    const chunks = [];
    try {
      for await (const chunk of request) chunks.push(chunk);
    } catch {
      // The client left before the end of its body.
      return undefined;
    }
    return Buffer.concat(chunks).toString('utf8');
  };

  const isObject = (value) => value !== null && typeof value === 'object' && !Array.isArray(value);

  const parseJson = (raw) => {
    try {
      return JSON.parse(raw);
    } catch {
      // The caller answers 400 to a body that is not JSON.
      return undefined;
    }
  };

  const chat = (request, response, raw) => {
    const body = parseJson(raw);
    if (!isObject(body)) return reply(response, 400, { error: 'JSON invalide' });
    return infer(request, response, fingerprint(body), chatAnswer(body, request.url.startsWith('/v1/'), state));
  };

  const embed = (request, response, raw) => {
    const body = parseJson(raw);
    if (!isObject(body)) return reply(response, 400, { error: 'JSON invalide' });
    const inputs = inputsOf(body);
    if (!Array.isArray(inputs) || !inputs.every((text) => typeof text === 'string')) return reply(response, 400, { error: 'entrée invalide' });
    return infer(request, response, embedFingerprint(body), embedAnswer(body));
  };

  const server = createServer(async (request, response) => {
    const raw = await readBody(request);
    if (raw === undefined) return undefined;
    const path = request.url.split('?')[0];
    if (path === '/_sim/stats') return reply(response, 200, stats);
    if (path === '/_sim/config') {
      const changes = parseJson(raw);
      if (!isObject(changes)) return reply(response, 400, { error: 'JSON invalide' });
      Object.assign(state, changes);
      reset();
      return reply(response, 200, state);
    }
    const fixed = fixedAnswer(path, raw);
    if (fixed !== undefined) return reply(response, 200, fixed);
    if (path === '/api/chat' || path === '/v1/chat/completions') return chat(request, response, raw);
    if (path === '/api/embed') return embed(request, response, raw);
    return reply(response, 404, { error: 'inconnu' });
  });

  return {
    stats: () => stats,
    configure: (changes) => { Object.assign(state, changes); reset(); },
    listen: (port = 0, host = '127.0.0.1') => new Promise((resolve, reject) => {
      server.once('error', reject);
      server.listen(port, host, () => resolve(`http://${host}:${server.address().port}`));
    }),
    close: () => new Promise((resolve) => {
      server.close(resolve);
      server.closeAllConnections();
    }),
  };
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  const option = (name, fallback) => process.argv.find((arg) => arg.startsWith(`--${name}=`))?.split('=')[1] ?? fallback;
  const simulator = createSimulator({ delayMs: Number(option('delai', 200)), mode: option('mode', 'ok'), model: option('modele', 'simulateur') });
  // The host stays on loopback unless a container profile names the address of its isolated network.
  console.log(`Simulateur : ${await simulator.listen(Number(option('port', 11600)), option('hote', '127.0.0.1'))}`);
}

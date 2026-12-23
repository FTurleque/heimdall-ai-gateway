// First trial of POST /v1/vectors against real Ollama engines, on the synthetic corpus.
//
//   node docs/benchmarks/m2/essai-reel.mjs --nomic-volume=<Docker volume> --models-dir=<Ollama models directory>
//     [--nomic-alt-volume=<Docker volume>] [--work=<empty directory>] [--out=<result file>] [--no-gpu] [--quick]
//     [--docker=<absolute path of the docker executable>] [--git=<absolute path of the git executable>]
//
// Every engine is an ephemeral container of an image that is already present (--pull never, OLLAMA_NO_CLOUD=1, port
// published on 127.0.0.1 only). The container sits on the default bridge network: that it cannot reach the outside is
// not proven. Model sources are mounted read-only and copied into the container. The gateway is the built prototype
// (JDK 21), its clients come from config/application.properties of its working directory (benchmarks/work, ignored by Git).
// The result file holds statuses, counters, durations and digests: no text, no vector, no token.
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { fileURLToPath } from 'node:url';
import { findJava, startSampler } from '../../../benchmarks/src/processes.mjs';
import { averagedMedian, seriesDurations } from '../../../benchmarks/src/stats.mjs';
import { assertLoopback, nvidiaSmi } from '../../../benchmarks/src/config.mjs';
import { docker as checkedDocker, installedDocker } from '../../../benchmarks/src/docker.mjs';
import { requireFreeMemory } from '../../../benchmarks/src/engine.mjs';
import { GATEWAY_APP_DIR, startGateway as startGatewayProcess } from '../../../benchmarks/src/gateway.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const REPO = path.resolve(HERE, '../../..');
const options = (name) => process.argv.filter((a) => a.startsWith(`--${name}=`)).map((a) => a.slice(name.length + 3));
const flag = (name) => process.argv.includes(`--${name}`);
const [NOMIC_VOLUME] = options('nomic-volume');
const [NOMIC_ALT_VOLUME] = options('nomic-alt-volume');
const [MODELS_DIR] = options('models-dir');
const WORK = options('work')[0] ?? path.join(REPO, 'benchmarks/work/essai-vecteurs');
const OUT = options('out')[0] ?? path.join(HERE, 'essai-reel-vecteurs.json');
const QUICK = flag('quick');
const GPU = !flag('no-gpu');
const DOCKER = options('docker')[0] ?? installedDocker();
const GIT = options('git')[0] ?? (process.platform === 'win32'
  ? ['C:\\Program Files\\Git\\cmd\\git.exe'].find((f) => fs.existsSync(f))
  : ['/usr/bin/git', '/usr/local/bin/git'].find((f) => fs.existsSync(f)));
if (!NOMIC_VOLUME || !MODELS_DIR) throw new Error('--nomic-volume and --models-dir are required');
if (!DOCKER || !path.isAbsolute(DOCKER)) throw new Error('docker not found at a fixed location: pass --docker=<absolute path>');
if (!GIT || !path.isAbsolute(GIT)) throw new Error('git not found at a fixed location: pass --git=<absolute path>');
if (fs.existsSync(WORK) && fs.readdirSync(WORK).length > 0) throw new Error('--work must be empty or absent: move it, do not delete it');

const PORTS = { gateway: 18085, current: 18434, previous: 18435, alternate: 18436, gpu: 18437 };
const IMAGES = { current: 'ollama/ollama:0.40.21', previous: 'ollama/ollama:0.32.0' };
const MODELS = { nomic: 'nomic-embed-text:latest', bge: 'bge-m3:latest' };
const EXPECTED_MANIFEST = { nomic: '0a109f422b47', bge: '790764642607' };
const TOKEN = { vectors: 'jeton-fictif-essai-vecteurs-0001', other: 'jeton-fictif-essai-vecteurs-0002' };
/** Functional stages check behaviour, not the deadline: a CPU batch of the whole corpus can outlast 30 s. */
const FUNCTIONAL_DEADLINE = '180S';
const REPETITIONS = QUICK ? 2 : 5;
const RUN = createHash('sha256').update(String(Date.now())).digest('hex').slice(0, 6);

const sha256 = (data) => createHash('sha256').update(data).digest('hex');
const round = (x, digits = 6) => (x === null || x === undefined ? null : Number(x.toFixed(digits)));
const now = () => new Date().toISOString();

// ---- guards ------------------------------------------------------------------------------

function guard() {
  if (fs.existsSync(path.join(REPO, 'benchmarks/work/ARRET'))) throw new Error('stop file benchmarks/work/ARRET present');
  requireFreeMemory();
}

// ---- docker ------------------------------------------------------------------------------

const docker = (args, extra = {}) => checkedDocker(args, { executable: DOCKER, ...extra });

const COPY = String.raw`
set -eu
for model in "$@"; do
  name=` + '${model%:*}' + String.raw`; tag=` + '${model#*:}' + String.raw`; found=
  for source in /src/*; do
    base=$source; [ -d "$source/models" ] && base=$source/models
    manifest=manifests/registry.ollama.ai/library/$name/$tag
    [ -f "$base/$manifest" ] || continue
    mkdir -p /work/models/blobs "/work/models/$(dirname $manifest)"
    cp -L "$base/$manifest" "/work/models/$manifest"
    for digest in $(grep -o 'sha256:[0-9a-f]\{64\}' "$base/$manifest" | sort -u); do
      blob=blobs/sha256-` + '${digest#sha256:}' + String.raw`
      [ -f "/work/models/$blob" ] || cp -L "$base/$blob" "/work/models/$blob"
    done
    printf '%s %s\n' "$model" "$(sha256sum "/work/models/$manifest" | cut -d' ' -f1)"
    found=1; break
  done
  [ -n "$found" ] || { echo "missing model: $model" >&2; exit 1; }
done
`;

/** A body that is empty or not JSON is null: the caller publishes the status. */
const NO_JSON_BODY = () => null;

const containers = new Set();
let gateway = null;

async function cleanup() {
  if (gateway) {
    await gateway.process.stop().catch(() => { /* the containers below must be removed anyway */ });
    gateway.sampler?.stop();
    gateway = null;
  }
  for (const name of containers) docker(['rm', '-f', name], { allowFailure: true });
  containers.clear();
}

class Engine {
  constructor({ label, image, port, gpu = false, sources, models }) {
    Object.assign(this, { label, image, port, gpu, sources, models });
    this.name = `heimdall-essai-${label}-${RUN}`;
    this.url = `http://127.0.0.1:${port}`;
  }

  async start() {
    guard();
    assertLoopback(this.url);
    this.imageId = docker(['image', 'inspect', this.image, '--format', '{{.Id}}']).trim();
    const args = ['run', '-d', '--name', this.name, '--pull', 'never', '-p', `127.0.0.1:${this.port}:11434`,
      ...(this.gpu ? ['--gpus', 'all'] : []),
      '-e', 'OLLAMA_NO_CLOUD=1', '-e', 'OLLAMA_NOPRUNE=1', '-e', 'OLLAMA_MODELS=/work/models', '-e', 'OLLAMA_HOST=0.0.0.0:11434',
      ...this.sources.flatMap((source, i) => ['--mount', source.volume
        ? `type=volume,src=${source.volume},dst=/src/${i},readonly,volume-subpath=models`
        : `type=bind,src=${source.directory},dst=/src/${i},readonly`]),
      '--entrypoint', 'sleep', this.image, 'infinity'];
    docker(args);
    containers.add(this.name);
    fs.mkdirSync(path.join(WORK, 'engine'), { recursive: true });
    const script = path.join(WORK, 'engine', 'copy.sh');
    fs.writeFileSync(script, COPY);
    docker(['exec', this.name, 'mkdir', '-p', '/work']);
    docker(['cp', script, `${this.name}:/work/copy.sh`]);
    this.manifests = Object.fromEntries(docker(['exec', this.name, 'bash', '/work/copy.sh', ...this.models])
      .trim().split('\n').map((l) => l.split(' ')));
    await this.serve();
    return this;
  }

  async serve() {
    docker(['exec', '-d', this.name, 'bash', '-c', 'exec ollama serve >> /work/serve.log 2>&1']);
    const startedAt = performance.now();
    for (let attempt = 0; attempt < 240; attempt++) {
      try {
        const response = await fetch(`${this.url}/api/version`, { signal: AbortSignal.timeout(1000) });
        if (response.ok) {
          this.version = (await response.json()).version;
          this.serveMs = Math.round(performance.now() - startedAt);
          return;
        }
      } catch { /* not ready: asked again until the last attempt, which throws */ }
      await sleep(250);
    }
    throw new Error(`engine ${this.label} not ready`);
  }

  async restart() {
    docker(['restart', '-t', '1', this.name]);
    await this.serve();
  }

  async get(route) {
    const response = await fetch(`${this.url}${route}`, { signal: AbortSignal.timeout(30_000) });
    return { status: response.status, body: await response.json().catch(NO_JSON_BODY) };
  }

  async post(route, body, timeoutMs = 300_000) {
    const startedAt = performance.now();
    const response = await fetch(`${this.url}${route}`, {
      method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(body), signal: AbortSignal.timeout(timeoutMs),
    });
    return { status: response.status, body: await response.json().catch(NO_JSON_BODY), ms: Math.round(performance.now() - startedAt) };
  }

  /** Number of /api/embed requests the engine has logged since the container was created; null when unreadable. */
  embedCount() {
    const out = docker(['exec', this.name, 'grep', '-c', '"/api/embed"', '/work/serve.log'], { allowFailure: true }).trim();
    return /^\d+$/.test(out) ? Number(out) : null;
  }

  unload(model) {
    docker(['exec', this.name, 'ollama', 'stop', model], { allowFailure: true });
  }

  async loaded(model) {
    const { body } = await this.get('/api/ps');
    const entry = (body?.models ?? []).find((m) => m.name === model || m.model === model);
    return entry
      ? { loaded: true, onGpu: (entry.size_vram ?? 0) > 0, contextLength: entry.context_length ?? null }
      : { loaded: false, onGpu: false, contextLength: null };
  }

  async digest(model) {
    const { body } = await this.get('/api/tags');
    return (body?.models ?? []).find((m) => m.name === model)?.digest ?? null;
  }

  async remove() {
    docker(['rm', '-f', this.name], { allowFailure: true });
    containers.delete(this.name);
  }
}

// ---- gateway -----------------------------------------------------------------------------

const APP_JAR = fs.readdirSync(GATEWAY_APP_DIR).find((f) => f.endsWith('.jar'));
let gatewaySequence = 0;

async function startGateway({ engine, model, reference, equivalent = [], maxTotal = '30S' }) {
  guard();
  const id = `essai-vec-${RUN}-${++gatewaySequence}`;
  const config = path.join(REPO, 'benchmarks/work/cwd', id, 'config');
  fs.mkdirSync(config, { recursive: true });
  fs.writeFileSync(path.join(config, 'application.properties'), [
    `heimdall.vectors.model=${model}`,
    `heimdall.vectors.reference-version=${reference}`,
    ...(equivalent.length ? [`heimdall.vectors.equivalent-versions=${equivalent.join(',')}`] : []),
    `heimdall.clients.essai.token=${TOKEN.vectors}`,
    'heimdall.clients.essai.operations=vectors',
    `heimdall.clients.sansvecteurs.token=${TOKEN.other}`,
    'heimdall.clients.sansvecteurs.operations=summary',
    '',
  ].join('\n'));
  const processInfo = await startGatewayProcess({
    // The summary model is absent from the engines: the model keeper then fails quietly and never loads anything.
    id, port: PORTS.gateway, engine: engine.url, model: 'absent-synthetic-summary:none', env: { HEIMDALL_MAX_TOTAL: maxTotal },
  });
  const sampler = startSampler(processInfo.pid);
  gateway = { process: processInfo, sampler, url: processInfo.url, id, model, reference, equivalent, maxTotal };
  return gateway;
}

async function stopGateway() {
  if (!gateway) return null;
  const externes = gateway.sampler.latest.externes;
  const log = gateway.process.output();
  gateway.sampler.stop();
  await gateway.process.stop();
  const closed = { id: gateway.id, externalConnectionsSampled: externes, log };
  gateway = null;
  return closed;
}

/** One request to the gateway. The body is a JSON value, or a string sent as it is. */
async function vectors(body, { token = TOKEN.vectors, contentType = 'application/json', timeoutMs = 120_000 } = {}) {
  const startedAt = performance.now();
  const headers = { 'content-type': contentType, ...(token ? { authorization: `Bearer ${token}` } : {}) };
  const response = await fetch(`${gateway.url}/v1/vectors`, {
    method: 'POST', headers, body: typeof body === 'string' ? body : JSON.stringify(body), signal: AbortSignal.timeout(timeoutMs),
  });
  const text = await response.text();
  let parsed = null;
  try { parsed = JSON.parse(text); } catch { /* empty or not JSON: the status alone is published */ }
  const timing = Object.fromEntries([...(response.headers.get('server-timing') ?? '').matchAll(/(\w+);dur=([\d.]+)/g)]
    .map(([, n, ms]) => [n, Number(ms)]));
  return {
    status: response.status, ms: Math.round(performance.now() - startedAt), body: parsed, queueMs: timing.queue ?? null,
    engineMs: timing.engine ?? null,
  };
}

// ---- inputs ------------------------------------------------------------------------------

const corpus = JSON.parse(fs.readFileSync(path.join(HERE, 'corpus.json'), 'utf8'));
const articles = fs.readdirSync(path.join(REPO, 'benchmarks/corpus/articles')).sort().map((file) => ({
  id: file.replace('.txt', ''), text: fs.readFileSync(path.join(REPO, 'benchmarks/corpus/articles', file), 'utf8'),
}));
const texts = [...articles, ...corpus.cases.map((c) => ({ id: c.id, text: c.text.normalize(c.normalization ?? 'NFC') }))];
const SENTENCE = corpus.overflow.sentence;
const cycle = (count) => Array.from({ length: count }, (_, i) => texts[i % texts.length].text);
/** A synthetic text of `repetitions` sentences, numbered so that two texts of a batch differ. */
const sentences = (repetitions, label = '') => `${label}${SENTENCE.repeat(repetitions)}`;
/** Largest body the gateway accepts on /v1/vectors. */
const MAX_BODY_BYTES = 262_144;
const utf8 = (value) => Buffer.byteLength(JSON.stringify(value), 'utf8');

const dot = (a, b) => a.reduce((sum, x, i) => sum + x * b[i], 0);
const norm = (v) => Math.sqrt(dot(v, v));
const cosine = (a, b) => dot(a, b) / (norm(a) * norm(b));
const vectorSummary = (set) => {
  const norms = set.map(norm);
  return { count: set.length, dimension: set[0]?.length ?? null,
    normMin: round(Math.min(...norms), 7), normMax: round(Math.max(...norms), 7),
    allFinite: set.every((v) => v.every(Number.isFinite)), withinTolerance: norms.every((n) => Math.abs(n - 1) <= 1e-3),
    sha256: sha256(JSON.stringify(set)) };
};
const signatureSummary = (body) => body?.signature
  ? { id: body.signature.id, format: body.signature.format, model: body.signature.model, dimension: body.signature.dimension,
    normalization: body.signature.normalization, preparation: body.signature.preparation, engine: body.signature.engine } : null;
const outcome = (r) => ({
  status: r.status, code: r.body?.code ?? null, textIndex: r.body?.textIndex ?? null, ms: r.ms, queueMs: r.queueMs,
  engineMs: r.engineMs,
});

// ---- report ------------------------------------------------------------------------------

const report = {
  schema: 1, date: now(),
  command: `node docs/benchmarks/m2/essai-reel.mjs ${QUICK ? '--quick ' : ''}${GPU ? '' : '--no-gpu '}(sources by volume and directory)`,
  simulated: false, stages: {},
};

function versionOf(command, args) {
  const result = spawnSync(command, args, { encoding: 'utf8' });
  return `${result.stdout ?? ''}${result.stderr ?? ''}`.split(/\r?\n/).find((l) => /\d/.test(l))?.trim() ?? null;
}

/** Loads a model in the engine with one short synthetic text, outside the gateway. */
async function warm(engine, model) {
  await engine.post('/api/embed', { model, input: [texts[4].text], truncate: false });
}

// ---- stage 1 : VEC-01 / VEC-02 on two models ----------------------------------------------

async function stageVectors(engine) {
  const result = {};
  for (const [key, model] of Object.entries(MODELS)) {
    const entry = {
      model, startedAt: now(), engineVersion: engine.version, manifestSha256: engine.manifests[model]?.slice(0, 12),
      manifestExpected: EXPECTED_MANIFEST[key],
    };
    const status = await engine.get('/api/status');
    entry.engineCloudDisabled = status.body?.cloud?.disabled ?? null;
    entry.engineTagDigest = (await engine.digest(model))?.slice(0, 12) ?? null;
    await warm(engine, model);
    const direct = await engine.post('/api/embed', { model, input: texts.map((t) => t.text), truncate: false });
    const directSet = direct.body?.embeddings ?? [];
    entry.direct = { status: direct.status, ms: direct.ms, ...(directSet.length ? vectorSummary(directSet) : {}) };
    const published = path.join(HERE, 'signature-vectorielle.json');
    const reference = fs.existsSync(published)
      ? JSON.parse(fs.readFileSync(published, 'utf8')).models?.[model]?.runs?.['0.40.21 cpu']?.vectorsSha256
      : undefined;
    entry.publishedCpuSha256Equal = reference === undefined ? null : reference === entry.direct.sha256;

    await startGateway({ engine, model, reference: engine.version, maxTotal: FUNCTIONAL_DEADLINE });
    const first = await vectors({ texts: texts.map((t) => t.text) });
    const second = await vectors({ texts: texts.map((t) => t.text) });
    const summarize = (r) => ({
      ...outcome(r), signature: signatureSummary(r.body), ...(r.body?.vectors ? vectorSummary(r.body.vectors) : {}),
    });
    entry.first = summarize(first);
    entry.second = summarize(second);
    entry.sameSignatureTwoCalls = first.body?.signature?.id !== undefined && first.body?.signature?.id === second.body?.signature?.id;
    entry.sameVectorsTwoCalls = entry.first.sha256 !== undefined && entry.first.sha256 === entry.second.sha256;
    entry.gatewayEqualsEngine = entry.first.sha256 !== undefined && entry.first.sha256 === entry.direct.sha256;
    entry.requestIdIsUuid = /^[0-9a-f-]{36}$/.test(first.body?.requestId ?? '');
    // Order and duplicates: vector i of the batch is the vector of text i taken alone, and the two copies of a text are equal.
    const singles = [];
    for (const text of texts) singles.push((await vectors({ texts: [text.text] })).body?.vectors?.[0] ?? null);
    const batch = first.body?.vectors ?? [];
    entry.singleVsBatch = { texts: texts.length,
      identical: singles.filter((v, i) => v && JSON.stringify(v) === JSON.stringify(batch[i])).length,
      minCosine: round(Math.min(...singles.map((v, i) => (v && batch[i] ? cosine(v, batch[i]) : 0))), 7) };
    const e03 = texts.findIndex((t) => t.id === 'E03');
    const e04 = texts.findIndex((t) => t.id === 'E04');
    entry.duplicatesIdentical = batch.length > 0 && JSON.stringify(batch[e03]) === JSON.stringify(batch[e04]);
    const another = await vectors({ texts: [texts[1].text, texts[0].text] });
    entry.orderSwap = {
      status: another.status, firstIsSecond: JSON.stringify(another.body?.vectors?.[0]) === JSON.stringify(batch[1]),
      secondIsFirst: JSON.stringify(another.body?.vectors?.[1]) === JSON.stringify(batch[0]),
    };
    const firstClosed = await stopGateway();

    // A new engine process and a new gateway: same space, same signature.
    await engine.restart();
    const restartedGateway = await startGateway({ engine, model, reference: engine.version, maxTotal: FUNCTIONAL_DEADLINE });
    const third = await vectors({ texts: texts.map((t) => t.text) });
    entry.afterEngineRestart = { ...summarize(third), firstCallAfterRestartIncludesModelLoad: true, engineServeReadyMs: engine.serveMs };
    entry.sameSignatureAfterRestart = third.body?.signature?.id === first.body?.signature?.id;
    entry.sameVectorsAfterRestart = entry.afterEngineRestart.sha256 === entry.first.sha256;
    const closed = await stopGateway();
    entry.gatewayLog = privacy(`${firstClosed.log}\n${closed.log}`);
    entry.externalConnectionsSampled = [firstClosed.externalConnectionsSampled, closed.externalConnectionsSampled];
    entry.gatewayMaxTotal = FUNCTIONAL_DEADLINE;
    entry.gatewayId = restartedGateway.id;
    result[key] = entry;
    report.stages.vectors = result;
  }
  return result;
}

/** Counts without keeping anything: log lines carrying a slice of the corpus or of a token. */
function privacy(log) {
  const slices = texts.map((t) => t.text.trim().slice(0, 30)).filter((s) => s.length >= 12);
  const leaked = slices.filter((s) => log.includes(s)).length;
  return { lines: log.split('\n').length, corpusSlicesFound: leaked, tokenFound: Object.values(TOKEN).some((t) => log.includes(t)),
    vectorOutcomeLines: (log.match(/vectors client=/g) ?? []).length };
}

// ---- stage 2 : T08 / VEC-03 ---------------------------------------------------------------

async function stageSignature(current, previous, alternate) {
  const result = {};
  for (const [key, model] of Object.entries(MODELS)) {
    const batch = { texts: texts.map((t) => t.text) };
    const run = async (engine, reference, equivalent = [], embedCountEngine = engine) => {
      await warm(engine, model);
      await startGateway({ engine, model, reference, equivalent, maxTotal: FUNCTIONAL_DEADLINE });
      const before = embedCountEngine.embedCount();
      const r = await vectors(batch);
      const after = embedCountEngine.embedCount();
      const closed = await stopGateway();
      return { r, embedCalls: before === null || after === null ? null : after - before, privacy: privacy(closed.log) };
    };
    const entry = { model, startedAt: now() };
    const view = ({ r, embedCalls }) => ({
      ...outcome(r), signature: signatureSummary(r.body), embedCalls,
      vectorsSha256: r.body?.vectors ? vectorSummary(r.body.vectors).sha256 : null,
    });
    const base = await run(current, current.version);
    entry.current_0_40_21 = view(base);
    // (a) a reference version that the engine does not report; by design the unqualified engine carries its own number.
    const unlisted = await run(current, '0.99.0');
    entry.referenceDiffersFromEngine = { referenceVersion: '0.99.0', engineVersion: current.version, ...view(unlisted) };
    entry.referenceDiffersFromEngine.sameIdAsReference0_40_21 = unlisted.r.body?.signature?.id === base.r.body?.signature?.id;
    // Same name, a model that the engine does not hold: refused before any embedding.
    await startGateway({
      engine: current, model: 'absent-synthetic-vector:none', reference: current.version, maxTotal: FUNCTIONAL_DEADLINE,
    });
    const countBefore = current.embedCount();
    const absent = await vectors(batch);
    entry.modelAbsentInEngine = {
      ...outcome(absent),
      embedCalls: current.embedCount() === null || countBefore === null ? null : current.embedCount() - countBefore,
    };
    await stopGateway();
    if (previous) {
      // (b) the other engine version, unqualified then qualified.
      const old = await run(previous, previous.version);
      entry.previous_0_32_0 = { engineVersion: previous.version, ...view(old) };
      const unq = await run(previous, current.version);
      entry.previousUnqualifiedAgainst_0_40_21 = view(unq);
      const qual = await run(previous, current.version, [previous.version]);
      entry.previousQualifiedAgainst_0_40_21 = view(qual);
      const sig = (v) => v?.signature?.id ?? null;
      entry.comparisons = {
        idDiffersBetweenVersions: sig(entry.current_0_40_21) && sig(entry.previous_0_32_0)
          ? sig(entry.current_0_40_21) !== sig(entry.previous_0_32_0)
          : null,
        sameModelDigestBetweenVersions: entry.current_0_40_21.signature && entry.previous_0_32_0.signature
          ? entry.current_0_40_21.signature.model === entry.previous_0_32_0.signature.model
          : null,
        unqualifiedPreviousKeepsOwnId: sig(entry.previous_0_32_0)
          ? sig(entry.previous_0_32_0) === sig(entry.previousUnqualifiedAgainst_0_40_21)
          : null,
        qualifiedPreviousGivesReferenceId: sig(entry.current_0_40_21)
          ? sig(entry.current_0_40_21) === sig(entry.previousQualifiedAgainst_0_40_21)
          : null,
      };
      // Witness criterion of the design (cosine of at least 0.999 for every text) between the two engines, from the gateway.
      if (base.r.body?.vectors && old.r.body?.vectors) {
        const cosines = base.r.body.vectors.map((v, i) => cosine(v, old.r.body.vectors[i]));
        entry.witnessCosine = {
          texts: cosines.length, min: round(Math.min(...cosines), 7), criterion: 0.999, met: Math.min(...cosines) >= 0.999,
        };
      }
    } else {
      entry.previous_0_32_0 = null;
    }
    if (alternate && key === 'nomic') {
      // Same name and tag, another manifest: another model digest, another id.
      const alt = await run(alternate, alternate.version);
      entry.sameNameOtherManifest = { manifestSha256: alternate.manifests[model]?.slice(0, 12), ...view(alt) };
      entry.sameNameOtherManifest.idDiffers = alt.r.body?.signature?.id && base.r.body?.signature?.id
        ? alt.r.body.signature.id !== base.r.body.signature.id
        : null;
      if (alt.r.body?.vectors && base.r.body?.vectors) {
        const cosines = base.r.body.vectors.map((v, i) => cosine(v, alt.r.body.vectors[i]));
        entry.sameNameOtherManifest.minCosineToFirstManifest = round(Math.min(...cosines), 7);
        entry.sameNameOtherManifest.identicalVectors = vectorSummary(alt.r.body.vectors).sha256
        === vectorSummary(base.r.body.vectors).sha256;
      }
    }
    result[key] = entry;
    report.stages.signature = result;
  }
  return result;
}

// ---- stage 3 : VEC-04 ---------------------------------------------------------------------

const CONTRACT_CHARS = 12_000;

async function findLimit(engine, model) {
  const maxRepetitions = Math.floor(CONTRACT_CHARS / SENTENCE.length);
  const probes = [];
  const probe = async (repetitions) => {
    const r = await engine.post('/api/embed', { model, input: [sentences(repetitions)], truncate: false });
    const entry = { repetitions, chars: sentences(repetitions).length, status: r.status, tokens: r.body?.prompt_eval_count ?? null,
      error: r.body?.error ? String(r.body.error).slice(0, 80) : null, ms: r.ms };
    probes.push(entry);
    return entry;
  };
  const top = await probe(maxRepetitions);
  if (top.status === 200) return { reachedWithinContract: false, acceptedRepetitions: maxRepetitions, refusedRepetitions: null, probes };
  let accepted = 0;
  let refused = maxRepetitions;
  while (refused - accepted > 1) {
    const middle = (accepted + refused) >> 1;
    const entry = await probe(middle);
    if (entry.status === 200) accepted = middle; else refused = middle;
  }
  return { reachedWithinContract: true, acceptedRepetitions: accepted, refusedRepetitions: refused, probes };
}

async function stageContext(engine) {
  const result = {};
  for (const [key, model] of Object.entries(MODELS)) {
    const entry = { model, startedAt: now(), contractMaxChars: CONTRACT_CHARS };
    const limit = await findLimit(engine, model);
    entry.engineLimit = { ...limit, sentenceChars: SENTENCE.length, acceptedChars: limit.acceptedRepetitions * SENTENCE.length,
      acceptedTokens: limit.probes.find((p) => p.repetitions === limit.acceptedRepetitions)?.tokens ?? null };
    entry.engineLimit.contractBoundExceedsEngine = limit.reachedWithinContract;
    await startGateway({ engine, model, reference: engine.version });
    const short = (i) => texts[i].text;
    const over = sentences(limit.refusedRepetitions ?? limit.acceptedRepetitions);
    const countCalls = async (body) => {
      const before = engine.embedCount();
      const r = await vectors(body);
      const after = engine.embedCount();
      return { ...outcome(r), embedCalls: before === null || after === null ? null : after - before };
    };
    entry.cases = {};
    entry.cases.overflowAtIndex2 = {
      batchSize: 4, expectedIndex: 2, ...(await countCalls({ texts: [short(0), short(4), over, short(1)] })),
    };
    entry.cases.overflowAtIndex0Alone = { batchSize: 1, expectedIndex: 0, ...(await countCalls({ texts: [over] })) };
    entry.cases.overflowAtIndex31OfShort = { batchSize: 32, expectedIndex: 31, ...(await countCalls({ texts: [...cycle(31), over] })) };
    entry.cases.largestAcceptedAlone = { batchSize: 1, ...(await countCalls({ texts: [sentences(limit.acceptedRepetitions)] })) };
    entry.cases.contractMaxChars = {
      batchSize: 1, chars: CONTRACT_CHARS,
      ...(await countCalls({ texts: [sentences(maxChars(CONTRACT_CHARS)).slice(0, CONTRACT_CHARS)] })),
    };
    // The search of the position costs one call per text before the position: worst case, with texts near the limit.
    const near = Math.max(1, Math.floor(limit.acceptedRepetitions * 0.5));
    entry.cases.worstCaseSearch = {
      batchSize: 32, expectedIndex: 31, textRepetitions: near,
      ...(await countCalls({ texts: [...Array.from({ length: 31 }, (_, i) => sentences(near, `D${i}. `)), over] })),
    };
    const closed = await stopGateway();
    entry.gatewayLog = privacy(closed.log);
    result[key] = entry;
    report.stages.context = result;
  }
  return result;
}

/** Number of characters of a text made of whole sentences and cut at `chars`. */
function maxChars(chars) { return Math.ceil(chars / SENTENCE.length); }

// ---- stage 4 : durations ------------------------------------------------------------------

/** Unloads the model and says whether it is really out of the memory of the engine. */
async function unloadModel(engine, model) {
  engine.unload(model);
  for (let wait = 0; wait < 20 && (await engine.loaded(model)).loaded; wait++) await sleep(250);
  return !(await engine.loaded(model)).loaded;
}

async function series(engine, model, label, body, { cold, repetitions = REPETITIONS }) {
  const entries = [];
  for (let i = 0; i < repetitions; i++) {
    guard();
    const unloadedBefore = cold ? await unloadModel(engine, model) : null;
    if (!cold && i === 0) await vectors(body);
    const r = await vectors(body);
    entries.push({ ...outcome(r), unloadedBefore });
    if (r.status !== 200) await sleep(5000);
  }
  const ok = entries.filter((e) => e.status === 200);
  const failures = entries.filter((e) => e.status !== 200);
  return {
    label, cold, repetitions, bodyBytes: Buffer.byteLength(JSON.stringify(body)), texts: body.texts.length,
    ok: ok.length, failures: failures.map((f) => ({ status: f.status, code: f.code, ms: f.ms })),
    ...seriesDurations(ok),
    unloadedBeforeEveryColdRun: cold ? entries.every((e) => e.unloadedBefore === true) : null,
  };
}

/** The largest batch the gateway admits: 32 texts, each near the largest accepted text, body at most 262 144 bytes. */
function buildMaximalBatch(limit) {
  let repetitions = Math.max(1, Math.floor(limit.acceptedRepetitions * 0.97));
  const build = () => ({ texts: Array.from({ length: 32 }, (_, i) => sentences(repetitions, `D${String(i).padStart(2, '0')}. `)) });
  while (utf8(build()) > MAX_BODY_BYTES && repetitions > 1) repetitions--;
  return { batch: build(), repetitions };
}

/** The maximal batch asked of the engine directly, without gateway and without deadline: what the 30 s must cover. */
async function directDurations(engine, model, input) {
  await warm(engine, model);
  const directMaximalBatch = [];
  for (let i = 0; i < REPETITIONS; i++) {
    guard();
    const r = await engine.post('/api/embed', { model, input, truncate: false }, 900_000);
    directMaximalBatch.push({ status: r.status, ms: r.ms });
  }
  const ok = directMaximalBatch.filter((d) => d.status === 200).map((d) => d.ms);
  const [max, min] = ok.length ? [Math.max(...ok), Math.min(...ok)] : [null, null];
  return { directMaximalBatch, directMaximalSummary: { ok: ok.length, median: averagedMedian(ok), max, min } };
}

async function stageDurations(engine, limits, label) {
  const result = {};
  for (const [key, model] of Object.entries(MODELS)) {
    const entry = { model, device: label, startedAt: now(), series: [] };
    await startGateway({ engine, model, reference: engine.version });
    const { batch: maximal, repetitions } = buildMaximalBatch(limits[key]);
    entry.maximalBatch = { texts: 32, repetitionsPerText: repetitions, bodyBytes: utf8(maximal), bodyLimitBytes: MAX_BODY_BYTES,
      charsPerText: maximal.texts[0].length, limitedBy: limits[key].reachedWithinContract ? 'engine context' : 'contract' };
    const sizes = [
      ['1 text', { texts: cycle(1) }], ['8 texts', { texts: cycle(8) }], ['32 texts', { texts: cycle(32) }],
      ['32 texts, maximal batch', maximal],
    ];
    for (const [name, body] of sizes) {
      for (const cold of [true, false]) {
        entry.series.push(await series(engine, model, name, body, { cold }));
      }
    }
    Object.assign(entry, await directDurations(engine, model, maximal.texts));
    const state = await engine.loaded(model);
    entry.onGpu = state.onGpu;
    entry.contextLengthReportedByEngine = state.contextLength;
    await stopGateway();
    result[key] = entry;
  }
  return result;
}

// ---- stage 5 : client isolation -----------------------------------------------------------

async function stageIsolation(engine) {
  const model = MODELS.nomic;
  const entry = { model, startedAt: now(), cases: [], gatewayMaxTotal: FUNCTIONAL_DEADLINE };
  await startGateway({ engine, model, reference: engine.version, maxTotal: FUNCTIONAL_DEADLINE });
  const warmUp = await vectors({ texts: [texts[0].text] });
  entry.engineLogReadable = engine.embedCount() !== null && engine.embedCount() >= 1 && warmUp.status === 200;
  const attempt = async (name, body, expected, options = {}) => {
    const before = engine.embedCount();
    const r = await vectors(body, options);
    const after = engine.embedCount();
    entry.cases.push({ name, expectedStatus: expected, status: r.status, code: r.body?.code ?? null, passed: r.status === expected,
      embedCalls: before === null || after === null ? null : after - before });
  };
  const one = [texts[0].text];
  await attempt('model imposed by the client', { texts: one, model: 'other-model:tag' }, 400);
  await attempt('url imposed by the client', { texts: one, url: 'http://127.0.0.1:9' }, 400);
  await attempt('dimensions imposed by the client', { texts: one, dimensions: 8 }, 400);
  await attempt('truncate imposed by the client', { texts: one, truncate: true }, 400);
  await attempt('client without the vectors operation', { texts: one }, 403, { token: TOKEN.other });
  await attempt('no token', { texts: one }, 401, { token: null });
  await attempt('unknown token', { texts: one }, 401, { token: 'jeton-fictif-inconnu-0000' });
  await attempt('empty list', { texts: [] }, 400);
  await attempt('33 texts', { texts: cycle(33) }, 400);
  await attempt('blank text', { texts: ['   '] }, 400);
  await attempt('text of 12001 characters', { texts: ['a'.repeat(12_001)] }, 400);
  await attempt('body above 262144 bytes', { texts: Array.from({ length: 33 }, () => 'a'.repeat(12_000)) }, 413);
  await attempt('media type other than JSON', JSON.stringify({ texts: one }), 415, { contentType: 'text/plain' });
  await attempt('unreadable body', '{"texts": [', 400);
  entry.allPassed = entry.cases.every((c) => c.passed);
  entry.noEngineCallOnRefusal = entry.cases.every((c) => c.embedCalls === 0);
  const closed = await stopGateway();
  entry.gatewayLog = privacy(closed.log);
  entry.externalConnectionsSampled = closed.externalConnectionsSampled;
  report.stages.isolation = entry;
  return entry;
}

// ---- run ---------------------------------------------------------------------------------

let current;
const processes = ['SIGINT', 'SIGTERM'];
for (const signal of processes) process.on(signal, () => {
  void cleanup().catch(() => { /* the script stops on this signal, cleaned or not */ }).finally(() => process.exit(130));
});

try {
  fs.mkdirSync(WORK, { recursive: true });
  const engines = { current: undefined, previous: undefined, alternate: undefined, gpu: undefined };
  const sources = [{ volume: NOMIC_VOLUME }, { directory: MODELS_DIR }];
  report.environment = {
    node: process.version, java: versionOf(findJava(), ['-version']),
    maven: versionOf('mvn.cmd', ['--version']) ?? versionOf('mvn', ['--version']),
    docker: docker(['version', '--format', '{{.Server.Version}}']).trim(),
    dockerCpus: Number(docker(['info', '--format', '{{.NCPU}}']).trim()),
    host: {
      processor: os.cpus()[0].model.trim(), logicalCores: os.cpus().length, freeMemoryGiB: round(os.freemem() / 1024 ** 3, 2),
      totalMemoryGiB: round(os.totalmem() / 1024 ** 3, 2),
    },
    gatewayJarSha256: sha256(fs.readFileSync(path.join(GATEWAY_APP_DIR, APP_JAR))),
    repositoryCommit: spawnSync(GIT, ['-C', REPO, 'rev-parse', 'HEAD'], { encoding: 'utf8' }).stdout.trim(),
    corpus: { texts: texts.length, ids: texts.map((t) => t.id), sha256: sha256(JSON.stringify(texts.map((t) => t.text))) },
    engineIsolation: {
      network: 'bridge par défaut, port publié sur 127.0.0.1 seulement', outboundTrafficBlocked: 'indéterminé',
      cloud: 'OLLAMA_NO_CLOUD=1, état lu par la passerelle avant chaque lot',
    },
    contractBounds: { maxTexts: 32, maxCharsPerText: CONTRACT_CHARS, maxBodyBytes: 262_144, totalDeadlineSeconds: 30 },
    quick: QUICK, repetitions: REPETITIONS,
  };
  report.corpusLabel = 'synthétique, 12 articles et 10 cas limites';

  current = await new Engine({
    label: 'courant', image: IMAGES.current, port: PORTS.current, sources, models: Object.values(MODELS),
  }).start();
  engines.current = current;
  report.environment.engines = {
    current: { image: IMAGES.current, imageId: current.imageId.slice(7, 19), version: current.version, manifests: current.manifests },
  };
  await stageVectors(current);

  const previous = await new Engine({
    label: 'precedent', image: IMAGES.previous, port: PORTS.previous, sources, models: Object.values(MODELS),
  }).start();
  report.environment.engines.previous = {
    image: IMAGES.previous, imageId: previous.imageId.slice(7, 19), version: previous.version, manifests: previous.manifests,
  };
  const alternate = NOMIC_ALT_VOLUME
    ? await new Engine({
      label: 'manifeste', image: IMAGES.current, port: PORTS.alternate, sources: [{ volume: NOMIC_ALT_VOLUME }],
      models: [MODELS.nomic],
    }).start() : null;
  if (alternate) report.environment.engines.alternate = {
    image: IMAGES.current, version: alternate.version, manifests: alternate.manifests,
  };
  await stageSignature(current, previous, alternate);
  await previous.remove();
  if (alternate) await alternate.remove();

  const limits = Object.fromEntries(Object.entries(await stageContext(current)).map(([key, value]) => [key, value.engineLimit]));
  const durationsCpu = await stageDurations(current, limits, 'cpu');
  report.stages.durations = { cpu: durationsCpu };
  await stageIsolation(current);

  if (GPU) {
    const free = spawnSync(nvidiaSmi, ['--query-gpu=memory.free', '--format=csv,noheader,nounits'], { encoding: 'utf8' }).stdout.trim();
    report.environment.gpuFreeMiB = /^\d+$/.test(free) ? Number(free) : null;
    if (report.environment.gpuFreeMiB !== null && report.environment.gpuFreeMiB >= 3000) {
      await current.remove();
      const gpu = await new Engine({
        label: 'gpu', image: IMAGES.current, port: PORTS.gpu, gpu: true, sources, models: Object.values(MODELS),
      }).start();
      current = gpu;
      report.stages.durations.gpu = await stageDurations(gpu, limits, 'gpu');
      // The signature does not depend on the hardware: the id on the GPU must be the id on the processor.
      await startGateway({ engine: gpu, model: MODELS.nomic, reference: gpu.version });
      const onGpu = await vectors({ texts: texts.map((t) => t.text) });
      const gpuState = await gpu.loaded(MODELS.nomic);
      await stopGateway();
      report.stages.gpuSignature = { status: onGpu.status, onGpu: gpuState.onGpu, signatureId: onGpu.body?.signature?.id ?? null,
        sameIdAsProcessor: onGpu.body?.signature?.id === report.stages.vectors?.nomic?.first?.signature?.id };
    } else {
      report.stages.durations.gpu = 'indéterminé : mémoire graphique libre insuffisante ou illisible';
    }
  } else {
    report.stages.durations.gpu = 'indéterminé : non demandé';
  }
  report.finishedAt = now();
} catch (error) {
  report.error = String(error.message ?? error).slice(0, 300);
  report.finishedAt = now();
  process.exitCode = 1;
} finally {
  await cleanup();
  fs.mkdirSync(path.dirname(OUT), { recursive: true });
  fs.writeFileSync(OUT, `${JSON.stringify(report, null, 2)}\n`);
  const stopped = report.error ? ` (stopped: ${report.error})` : '';
  console.log(`written: ${path.relative(REPO, OUT)}${stopped}`);
}

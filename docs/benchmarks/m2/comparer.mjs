// Compares the embeddings of several Ollama versions for identical model files.
//
//   node docs/benchmarks/m2/comparer.mjs --work=<empty directory outside the sources>
//     --source=<models directory or Docker volume> [--source=...]
//     [--version=<image tag>]... [--model=<name:tag>]... [--out=<result file>]
//     [--image=<version label>=<image reference>]... [--container=<container name>]
//     [--docker=<absolute path of the docker executable>]
//
// A version is an image tag of ollama/ollama unless --image maps its label to another image
// reference (an image id for an untagged image). The version reported by the engine is recorded.
//
// One ephemeral container per version, without any network: requests are sent from inside
// the container to its own loopback. Model sources are mounted read-only and copied into the
// container, so neither the host nor the volumes are written to. Nothing is downloaded.
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const REPO = path.resolve(HERE, '../../..');
const options = (name) => process.argv.filter((a) => a.startsWith(`--${name}=`)).map((a) => a.slice(name.length + 3));
const [WORK] = options('work');
const SOURCES = options('source');
const VERSIONS = options('version').length ? options('version') : ['0.12.6', '0.32.0', '0.40.21'];
const MODELS = options('model').length ? options('model')
  : ['nomic-embed-text:latest', 'bge-m3:latest', 'embeddinggemma:latest', 'qwen3-embedding:0.6b'];
// Docker is run from a fixed location, never found through PATH.
const DOCKER_LOCATIONS = process.platform === 'win32'
  ? ['C:\\Program Files\\Docker\\Docker\\resources\\bin\\docker.exe']
  : ['/usr/bin/docker', '/usr/local/bin/docker'];
const DOCKER = options('docker')[0] ?? DOCKER_LOCATIONS.find((location) => fs.existsSync(location));
const OUT = options('out')[0] ?? path.join(HERE, 'signature-vectorielle.json');
const DEVICES = ['gpu', 'cpu'];
const CONTAINER = options('container')[0] ?? 'heimdall-vec-compare';
const IMAGES = Object.fromEntries(options('image').map((a) => [a.slice(0, a.indexOf('=')), a.slice(a.indexOf('=') + 1)]));
if (!WORK || SOURCES.length === 0) throw new Error('--work and at least one --source are required');
if (!DOCKER || !path.isAbsolute(DOCKER)) throw new Error('docker not found at a fixed location: pass --docker=<absolute path>');
// Subfolders of the work directory are deleted: it must not hold anything else.
if (fs.existsSync(WORK) && fs.readdirSync(WORK).length > 0) throw new Error('--work must be empty');

const sha256 = (data) => createHash('sha256').update(data).digest('hex');

function docker(args, { allowFailure = false } = {}) {
  const result = spawnSync(DOCKER, args, { encoding: 'utf8', maxBuffer: 256 << 20 });
  if (result.status !== 0 && !allowFailure) throw new Error(`docker ${args.join(' ')}: ${result.stderr}`);
  return result.stdout ?? '';
}

// ---- inputs ------------------------------------------------------------------------------

const corpus = JSON.parse(fs.readFileSync(path.join(HERE, 'corpus.json'), 'utf8'));
const articles = fs.readdirSync(path.join(REPO, 'benchmarks/corpus/articles')).sort().map((file) => ({
  id: file.replace('.txt', ''),
  label: 'synthetic article',
  text: fs.readFileSync(path.join(REPO, 'benchmarks/corpus/articles', file), 'utf8'),
}));
const texts = [...articles, ...corpus.cases.map((c) => ({ ...c, text: c.text.normalize(c.normalization ?? 'NFC') }))];
const long = (size) => corpus.overflow.sentence.repeat(corpus.overflow.repetitions[size]);

/** Requests of one model; the response file takes the request name. */
function requests(model) {
  const embed = (name, input, extra = {}) => ({ name, path: '/api/embed', body: { model, input, truncate: false, ...extra } });
  return [
    embed('batch', texts.map((t) => t.text)),
    embed('repeat', texts.map((t) => t.text)),
    ...texts.map((t) => embed(`single-${t.id}`, [t.text])),
    embed('medium-strict', [long('medium')]),
    embed('medium-truncate', [long('medium')], { truncate: true }),
    embed('huge-strict', [long('huge')]),
    embed('huge-truncate', [long('huge')], { truncate: true }),
    embed('huge-in-batch', [texts[0].text, long('huge'), texts[1].text]),
    embed('empty-string', ['']),
    embed('empty-among-texts', [texts[0].text, '', texts[1].text]),
    { name: 'show', path: '/api/show', body: { model } },
    { name: 'ps', path: '/api/ps' },
    { name: 'tags', path: '/api/tags' },
    { name: 'version', path: '/api/version' },
  ];
}

// ---- container ---------------------------------------------------------------------------

// HTTP/1.0 client run inside the container: the images carry Perl but no curl.
const CLIENT = String.raw`
use strict; use warnings; use IO::Socket::INET;
my ($method, $path, $in, $out) = @ARGV;
my $body = '';
if ($in ne '-') { open my $fh, '<:raw', $in or die "$in: $!"; local $/; $body = <$fh>; }
my $socket = IO::Socket::INET->new(PeerAddr => '127.0.0.1:11434') or die "connect: $!";
binmode $socket;
print $socket "$method $path HTTP/1.0\r\nHost: localhost\r\nContent-Type: application/json\r\nContent-Length: " . length($body) . "\r\n\r\n" . $body;
local $/; my $response = <$socket>;
open my $fh, '>:raw', $out or die "$out: $!"; print $fh $response;
`;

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

function parseResponse(file) {
  const raw = fs.readFileSync(file);
  const split = raw.indexOf('\r\n\r\n');
  const status = Number(raw.subarray(0, raw.indexOf('\r\n')).toString().split(' ')[1]);
  const text = raw.subarray(split + 4).toString('utf8');
  let body;
  try { body = JSON.parse(text); } catch { body = { unparsed: text.slice(0, 300) }; }
  return { status, body };
}

function serve(device) {
  docker(['restart', '-t', '1', CONTAINER]);
  const env = device === 'cpu' ? ['-e', 'CUDA_VISIBLE_DEVICES=-1'] : [];
  docker(['exec', '-d', ...env, CONTAINER, 'bash', '-c', `exec ollama serve > /work/serve-${device}.log 2>&1`]);
  for (let attempt = 0; attempt < 120; attempt++) {
    const probe = spawnSync(DOCKER, ['exec', CONTAINER, 'perl', '/work/client.pl', 'GET', '/api/version', '-', '/work/probe'], { encoding: 'utf8' });
    if (probe.status === 0) return;
    Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 500);
  }
  throw new Error('engine not ready');
}

/** Runs every request of every model, then copies the raw responses to `target`. */
function send(target) {
  const inbox = path.join(WORK, 'requests');
  fs.rmSync(inbox, { recursive: true, force: true });
  fs.mkdirSync(inbox, { recursive: true });
  const script = ['set -eu', 'rm -rf /work/responses; mkdir -p /work/responses'];
  MODELS.forEach((model, m) => {
    for (const request of requests(model)) {
      const id = `${m}.${request.name}`;
      if (request.body) fs.writeFileSync(path.join(inbox, id), JSON.stringify(request.body));
      script.push(`perl /work/client.pl ${request.body ? 'POST' : 'GET'} ${request.path} ${request.body ? `/work/requests/${id}` : '-'} /work/responses/${id}`);
    }
  });
  fs.writeFileSync(path.join(inbox, 'run.sh'), script.join('\n'));
  docker(['exec', CONTAINER, 'rm', '-rf', '/work/requests']);
  docker(['cp', inbox, `${CONTAINER}:/work/requests`]);
  docker(['exec', CONTAINER, 'bash', '/work/requests/run.sh']);
  fs.rmSync(target, { recursive: true, force: true });
  docker(['cp', `${CONTAINER}:/work/responses`, target]);
}

function collect(version) {
  const image = IMAGES[version] ?? `ollama/ollama:${version}`;
  const imageId = docker(['image', 'inspect', image, '--format', '{{.Id}}']).trim();
  docker(['rm', '-f', CONTAINER], { allowFailure: true });
  docker(['run', '-d', '--name', CONTAINER, '--pull', 'never', '--network', 'none', '--gpus', 'all',
    '-e', 'OLLAMA_NO_CLOUD=1', '-e', 'OLLAMA_NOPRUNE=1', '-e', 'OLLAMA_MODELS=/work/models', '-e', 'OLLAMA_HOST=127.0.0.1:11434',
    ...SOURCES.flatMap((source, i) => ['-v', `${source}:/src/${i}:ro`]),
    '--entrypoint', 'sleep', image, 'infinity']);
  try {
    fs.writeFileSync(path.join(WORK, 'client.pl'), CLIENT);
    fs.writeFileSync(path.join(WORK, 'copy.sh'), COPY);
    docker(['exec', CONTAINER, 'mkdir', '-p', '/work']);
    docker(['cp', path.join(WORK, 'client.pl'), `${CONTAINER}:/work/client.pl`]);
    docker(['cp', path.join(WORK, 'copy.sh'), `${CONTAINER}:/work/copy.sh`]);
    const manifests = Object.fromEntries(docker(['exec', CONTAINER, 'bash', '/work/copy.sh', ...MODELS]).trim().split('\n').map((l) => l.split(' ')));
    const runs = {};
    for (const device of DEVICES) {
      serve(device);
      const first = path.join(WORK, `${version}-${device}`);
      send(first);
      // A second server process on the same files measures the variation across restarts.
      serve(device);
      const second = path.join(WORK, `${version}-${device}-restarted`);
      send(second);
      runs[device] = { first, second };
    }
    return { version, imageId, manifests, runs };
  } finally {
    docker(['rm', '-f', CONTAINER], { allowFailure: true });
  }
}

// ---- measures ----------------------------------------------------------------------------

const dot = (a, b) => a.reduce((sum, x, i) => sum + x * b[i], 0);
const cosine = (a, b) => dot(a, b) / Math.sqrt(dot(a, a) * dot(b, b));
const round = (x) => Number(x.toPrecision(10));

/** Component-wise comparison of two ordered sets of vectors. */
function distance(left, right) {
  if (left.length !== right.length || left.some((v, i) => v.length !== right[i].length)) return { comparable: false };
  let identical = 0, maxAbs = 0, minCos = 1;
  left.forEach((v, i) => {
    let worst = 0;
    v.forEach((x, k) => { worst = Math.max(worst, Math.abs(x - right[i][k])); });
    if (worst === 0) identical++;
    maxAbs = Math.max(maxAbs, worst);
    minCos = Math.min(minCos, cosine(v, right[i]));
  });
  return { comparable: true, vectors: left.length, identical, maxAbsoluteDifference: round(maxAbs), minCosine: round(minCos) };
}

/** Leave-one-out nearest neighbours of each query among the index, identical texts excluded. */
function neighbours(queries, index, depth) {
  return queries.map((q, i) => index
    .map((v, k) => ({ k, score: cosine(q, v) }))
    .filter(({ k }) => texts[k].text.normalize('NFC').trim() !== texts[i].text.normalize('NFC').trim())
    .sort((a, b) => b.score - a.score || a.k - b.k)
    .slice(0, depth)
    .map(({ k }) => k));
}

/** Queries of B against an index built by A, compared with a search entirely made by A. */
function ranking(index, queries) {
  const reference = neighbours(index, index, 3);
  const mixed = neighbours(queries, index, 3);
  const differs = (depth) => reference.filter((list, i) => list.slice(0, depth).join() !== mixed[i].slice(0, depth).join()).length;
  return { queries: reference.length, top1Changed: differs(1), top3Changed: differs(3) };
}

function measure(collected) {
  const result = {};
  MODELS.forEach((model, m) => {
    const vectors = {};
    const runs = {};
    for (const { version, runs: byDevice } of collected) {
      for (const device of DEVICES) {
        const load = (directory, name) => parseResponse(path.join(directory, `${m}.${name}`));
        const { first, second } = byDevice[device];
        const batch = load(first, 'batch');
        const key = `${version} ${device}`;
        if (batch.status !== 200) { runs[key] = { error: batch }; continue; }
        const set = batch.body.embeddings;
        vectors[key] = set;
        const singles = texts.map((t) => load(first, `single-${t.id}`).body.embeddings[0]);
        const show = load(first, 'show').body;
        const loaded = load(first, 'ps').body.models?.find((x) => x.name === model || x.model === model);
        const info = show.model_info ?? {};
        const suffix = (name) => Object.entries(info).find(([k]) => k.endsWith(name))?.[1];
        const norms = set.map((v) => Math.sqrt(dot(v, v)));
        const id = (label) => texts.findIndex((t) => t.id === label);
        const overflow = {};
        for (const name of ['medium-strict', 'medium-truncate', 'huge-strict', 'huge-truncate', 'huge-in-batch', 'empty-string', 'empty-among-texts']) {
          const { status, body } = load(first, name);
          overflow[name] = {
            status,
            ...(body.error ? { error: String(body.error).slice(0, 200) } : {}),
            ...(body.embeddings ? { vectors: body.embeddings.length, dimensions: [...new Set(body.embeddings.map((v) => v.length))] } : {}),
            ...(body.prompt_eval_count ? { promptEvalCount: body.prompt_eval_count } : {}),
          };
        }
        runs[key] = {
          engineVersion: load(first, 'version').body.version,
          apiTagsDigest: load(first, 'tags').body.models.find((x) => x.name === model)?.digest,
          weightsBlob: /^FROM .*(sha256-[0-9a-f]{64})/m.exec(show.modelfile ?? '')?.[1],
          templateSha256: sha256(show.template ?? ''),
          parameters: show.parameters ?? '',
          quantization: show.details?.quantization_level,
          contextLength: suffix('.context_length'),
          loadedContextLength: loaded?.context_length,
          poolingType: suffix('.pooling_type'),
          onGpu: (loaded?.size_vram ?? 0) > 0,
          dimension: set[0].length,
          count: set.length,
          tokensByText: texts.map((t) => load(first, `single-${t.id}`).body.prompt_eval_count),
          allFinite: set.every((v) => v.every(Number.isFinite)),
          norm: { min: round(Math.min(...norms)), max: round(Math.max(...norms)) },
          vectorsSha256: sha256(JSON.stringify(set)),
          sameProcess: distance(set, load(first, 'repeat').body.embeddings),
          afterRestart: distance(set, load(second, 'batch').body.embeddings),
          batchVsSingle: distance(set, singles),
          duplicatesIdentical: JSON.stringify(set[id('E03')]) === JSON.stringify(set[id('E04')]),
          nfcVsNfdCosine: round(cosine(set[id('E01')], set[id('E02')])),
          surroundingSpaceCosine: round(cosine(set[id('E03')], set[id('E08')])),
          lfVsCrlfCosine: round(cosine(set[id('E09')], set[id('E10')])),
          overflow,
        };
      }
    }
    const pairs = [];
    const add = (kind, a, b) => {
      if (!vectors[a] || !vectors[b]) return;
      const difference = distance(vectors[a], vectors[b]);
      const detail = () => ({
        cosineByText: vectors[a].map((v, i) => Number(cosine(v, vectors[b][i]).toFixed(6))),
        ranking: ranking(vectors[a], vectors[b]),
      });
      pairs.push({ kind, index: a, queries: b, ...difference, ...(difference.comparable ? detail() : {}) });
    };
    for (const device of DEVICES) {
      VERSIONS.forEach((a, i) => VERSIONS.slice(i + 1).forEach((b) => add('version', `${a} ${device}`, `${b} ${device}`)));
    }
    for (const version of VERSIONS) add('device', `${version} gpu`, `${version} cpu`);
    result[model] = { runs, pairs };
  });
  return result;
}

fs.mkdirSync(WORK, { recursive: true });
const collected = VERSIONS.map(collect);
const report = {
  date: new Date().toISOString(),
  images: Object.fromEntries(collected.map((c) => [c.version, c.imageId])),
  manifestSha256: Object.fromEntries(collected.map((c) => [c.version, c.manifests])),
  inputs: { count: texts.length, ids: texts.map((t) => t.id), sha256: sha256(JSON.stringify(texts.map((t) => t.text))) },
  models: measure(collected),
};
fs.writeFileSync(OUT, `${JSON.stringify(report, null, 2)}\n`);
console.log(`written: ${path.relative(REPO, OUT)}`);

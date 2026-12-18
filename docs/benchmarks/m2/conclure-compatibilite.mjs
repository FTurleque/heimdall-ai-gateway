// Turns the output of comparer.mjs into a verdict per (version, reference) pair.
//
//   node docs/benchmarks/m2/conclure-compatibilite.mjs --in=<comparer output> --out=<status file>
//     [--reference=<version label>] [--model=<name:tag>] [--threshold=0.999]
//
// A pair is "compatible" when, on each device, every text reaches the threshold and the model
// identity (manifest digest, weights blob, dimension) and the reported engine version are
// consistent. It is "incompatible" when a text falls under the threshold, and "indeterminate"
// when a measure is missing or the identity cannot be established. No vector is read or written:
// only cosines already computed by comparer.mjs.
import fs from 'node:fs';

const options = (name) => process.argv.filter((a) => a.startsWith(`--${name}=`)).map((a) => a.slice(name.length + 3));
const [INPUT] = options('in');
const [OUTPUT] = options('out');
const REFERENCE = options('reference')[0] ?? '0.40.21';
const MODEL = options('model')[0] ?? 'nomic-embed-text:latest';
const THRESHOLD = Number(options('threshold')[0] ?? '0.999');
if (!INPUT || !OUTPUT) throw new Error('--in and --out are required');
if (!Number.isFinite(THRESHOLD) || THRESHOLD <= 0 || THRESHOLD > 1) throw new Error('--threshold must be a number in ]0, 1]');

const report = JSON.parse(fs.readFileSync(INPUT, 'utf8'));
const model = report.models[MODEL];
if (!model) throw new Error(`model absent from the measure: ${MODEL}`);
const devices = ['gpu', 'cpu'];
const versions = Object.keys(report.images).filter((v) => v !== REFERENCE);

function verdict(version) {
  const byDevice = {};
  for (const device of devices) {
    const own = model.runs[`${version} ${device}`];
    const ref = model.runs[`${REFERENCE} ${device}`];
    const pair = model.pairs.find((p) => p.kind === 'version' && p.index === `${REFERENCE} ${device}` && p.queries === `${version} ${device}`);
    if (!own || own.error || !ref || ref.error || !pair?.comparable || !pair.cosineByText) {
      byDevice[device] = { status: 'indéterminé', reason: 'measure missing or not comparable' };
      continue;
    }
    const cosines = pair.cosineByText;
    const identity = {
      engineVersionReported: own.engineVersion,
      engineVersionMatchesLabel: own.engineVersion === version && ref.engineVersion === REFERENCE,
      manifestSha256Identical: report.manifestSha256[version]?.[MODEL] === report.manifestSha256[REFERENCE]?.[MODEL],
      weightsBlobIdentical: own.weightsBlob === ref.weightsBlob && Boolean(own.weightsBlob),
      dimensionIdentical: own.dimension === ref.dimension,
      dimension: own.dimension,
      textCount: cosines.length,
    };
    const identityKnown = identity.engineVersionMatchesLabel && identity.manifestSha256Identical
      && identity.weightsBlobIdentical && identity.dimensionIdentical && cosines.length === report.inputs.count;
    const below = cosines.filter((c) => c < THRESHOLD).length;
    const identityStatus = identityKnown ? 'compatible' : 'indéterminé';
    byDevice[device] = {
      status: below > 0 ? 'incompatible' : identityStatus,
      minCosine: Math.min(...cosines),
      meanCosine: Number((cosines.reduce((a, b) => a + b, 0) / cosines.length).toFixed(6)),
      maxCosine: Math.max(...cosines),
      textsBelowThreshold: below,
      identicalVectors: pair.identical,
      maxAbsoluteDifference: pair.maxAbsoluteDifference,
      top1Changed: pair.ranking.top1Changed,
      top3Changed: pair.ranking.top3Changed,
      identity,
      vectorsSha256: { reference: ref.vectorsSha256, candidate: own.vectorsSha256 },
    };
  }
  const statuses = devices.map((d) => byDevice[d].status);
  const allCompatible = statuses.every((s) => s === 'compatible') ? 'compatible' : 'indéterminé';
  const status = statuses.includes('incompatible') ? 'incompatible' : allCompatible;
  return { version, reference: REFERENCE, status, byDevice };
}

const result = {
  source: INPUT.split(/[\\/]/).pop(),
  sourceDate: report.date,
  model: MODEL,
  threshold: THRESHOLD,
  rule: 'compatible if every text reaches the threshold on each device; hardware is never mixed',
  inputs: report.inputs,
  images: report.images,
  pairs: versions.map(verdict),
};
fs.writeFileSync(OUTPUT, `${JSON.stringify(result, null, 2)}\n`);
for (const p of result.pairs) console.log(`${p.version} vs ${p.reference}: ${p.status}`);

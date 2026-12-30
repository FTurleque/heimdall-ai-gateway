// Copies one Ollama model, its manifest and its blobs, from a read-only directory of the host to the volume of the engine.
//   node charger-poids.mjs <source> <cible> <modele>   e.g. /source /cible granite4:7b-a1b-h
// The source may hold the manifest under either layout of Ollama; the newer one is taken first. The manifest is written
// unchanged, hence with the same digest, under the layout every engine version reads. Nothing is downloaded: the weights
// must already be on the host. A copy that already exists is kept.
import { copyFileSync, existsSync, mkdirSync, readFileSync, statSync } from 'node:fs';
import { dirname, join } from 'node:path';

const [source, target, model] = process.argv.slice(2);
if (!source || !target || !model) throw new Error('Usage : charger-poids.mjs <source> <cible> <nom:etiquette>');
const [name, tag = 'latest'] = model.split(':');
const manifest = join('manifests', 'registry.ollama.ai', 'library', name, tag);
const found = [join('manifests-v2', 'ollama.com', 'library', name, tag), manifest].find((path) => existsSync(join(source, path)));
if (!found) throw new Error(`Modèle ${model} absent du dossier des poids`);
const content = JSON.parse(readFileSync(join(source, found), 'utf8'));
const blobs = [content.config.digest, ...content.layers.map(({ digest }) => digest)].map((digest) => join('blobs', digest.replace(':', '-')));
let copied = 0;
// The manifest goes last: the engine never lists a model whose blobs are not all there.
for (const [from, to] of [...blobs.map((blob) => [blob, blob]), [found, manifest]]) {
  const destination = join(target, to);
  mkdirSync(dirname(destination), { recursive: true });
  if (!existsSync(destination) || statSync(destination).size !== statSync(join(source, from)).size) {
    copyFileSync(join(source, from), destination);
    copied += 1;
  }
}
console.log(`${model} : ${blobs.length} blobs et un manifeste, ${copied} fichiers copiés`);

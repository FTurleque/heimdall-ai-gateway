// Copies one Ollama model, its manifest and its blobs, from a read-only directory of the host to the volume of the engine.
//   node charger-poids.mjs <source> <cible> <modele>   e.g. /source /cible granite4:7b-a1b-h
// Nothing is downloaded: the weights must already be on the host. A copy that already exists is kept.
import { copyFileSync, existsSync, mkdirSync, readFileSync, statSync } from 'node:fs';
import { dirname, join } from 'node:path';

const [source, target, model] = process.argv.slice(2);
if (!source || !target || !model) throw new Error('Usage : charger-poids.mjs <source> <cible> <nom:etiquette>');
const [name, tag = 'latest'] = model.split(':');
const manifest = join('manifests', 'registry.ollama.ai', 'library', name, tag);
const content = JSON.parse(readFileSync(join(source, manifest), 'utf8'));
const blobs = [content.config.digest, ...content.layers.map(({ digest }) => digest)].map((digest) => join('blobs', digest.replace(':', '-')));
let copied = 0;
for (const blob of [...blobs, manifest]) {
  const destination = join(target, blob);
  mkdirSync(dirname(destination), { recursive: true });
  if (!existsSync(destination) || statSync(destination).size !== statSync(join(source, blob)).size) {
    copyFileSync(join(source, blob), destination);
    copied += 1;
  }
}
console.log(`${model} : ${blobs.length} blobs et un manifeste, ${copied} fichiers copiés`);

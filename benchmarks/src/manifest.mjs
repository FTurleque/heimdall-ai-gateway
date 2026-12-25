import { spawnSync } from 'node:child_process';
import { statfsSync } from 'node:fs';
import { cpus, freemem, hostname, release, totalmem, userInfo } from 'node:os';
import { candidates, nvidiaSmi, parameterDigest, parameters, repoDir } from './config.mjs';

const gib = (bytes) => Math.round((bytes / 2 ** 30) * 10) / 10;

function version(command, pattern = /\d+\.\d+[\w.-]*/) {
  const result = spawnSync(command, { encoding: 'utf8', shell: true, timeout: 30_000 });
  const text = `${result.stdout ?? ''}${result.stderr ?? ''}`.replaceAll('\0', '');
  return result.status === 0 ? pattern.exec(text)?.[1] ?? pattern.exec(text)?.[0] ?? null : null;
}

/** Graphics cards of the workstation and the memory other programs hold on them; null without a readable one. */
export function gpu() {
  const result = spawnSync(nvidiaSmi, ['--query-gpu=name,memory.total,memory.used,driver_version', '--format=csv,noheader,nounits'], { encoding: 'utf8' });
  if (result.status !== 0) return null;
  return result.stdout.trim().split(/\r?\n/).map((line) => {
    const [nom, total, used, pilote] = line.split(', ');
    return { nom, memoire_totale_mio: Number(total), memoire_utilisee_mio: Number(used), pilote };
  });
}

/** Personal values of the workstation. */
export function localIdentity() {
  const { username, homedir } = userInfo();
  return [username, hostname(), homedir];
}

/**
 * Returns personal values present in a document: user name, host name, home path or private address.
 * An identity value of one or two characters is skipped: it would match ordinary words.
 */
export function personalData(text, identity = localIdentity()) {
  const patterns = identity.filter((value) => value.length > 2);
  const lower = text.toLowerCase();
  return [
    ...patterns.filter((value) => lower.includes(value.toLowerCase()) || lower.includes(JSON.stringify(value).slice(1, -1).toLowerCase())),
    ...(text.match(/\b(?:10|192\.168|172\.(?:1[6-9]|2\d|3[01]))(?:\.\d{1,3}){2,3}\b/g) ?? []),
  ];
}

/** Describes the workstation without any personal value. An unavailable tool stays null. */
export async function buildManifest(corpus, engineUrl) {
  const disk = statfsSync(repoDir);
  const { models } = await (await fetch(`${engineUrl}/api/tags`)).json();
  const model = models.find((item) => item.name === parameters.modele);
  const manifest = {
    genere_le: new Date().toISOString().slice(0, 10),
    materiel: {
      processeur: cpus()[0].model.trim(), coeurs_logiques: cpus().length, memoire_totale_gio: gib(totalmem()), memoire_libre_gio: gib(freemem()),
      gpu: gpu(), disque_libre_gio: gib(disk.bavail * disk.bsize), systeme: `${process.platform} ${release()}`,
    },
    versions: {
      node: process.versions.node, ollama: version('ollama --version'), java_par_defaut: version('java -version', /version "([^"]+)"/),
      maven: version('mvn -v', /Apache Maven (\S+)/), java_de_maven: version('mvn -v', /Java version: ([^,]+)/), python: version('python --version'), uv: version('uv --version'),
      docker: version('docker --version'), docker_compose: version('docker compose version'), wsl: process.platform === 'win32' ? version('wsl --version') : null,
      openspec: version('openspec --version'), archgate: version('archgate --version'),
    },
    modeles_locaux: models.map(({ name, digest, size, details }) => ({ nom: name, empreinte: digest, taille_gio: gib(size), quantification: details?.quantization_level ?? null })),
    gel: {
      modele: { nom: model.name, empreinte: model.digest, famille: model.details.family, parametres: model.details.parameter_size, quantification: model.details.quantization_level },
      corpus: { id: corpus.id, empreinte: corpus.empreintes.corpus }, prompt: { fichier: 'benchmarks/prompts/resume-v1.txt', empreinte: corpus.empreintes.prompt },
      parametres: parameters, empreinte_parametres: parameterDigest(),
    },
    candidats: candidates.map(({ id, version: value, variante }) => ({ id, version: value, ...(variante ? { variante } : {}) })),
  };
  const leaks = personalData(JSON.stringify(manifest));
  if (leaks.length) throw new Error(`Le manifeste contient ${leaks.length} donnée(s) personnelle(s)`);
  return manifest;
}

/** Digests that freeze a campaign, read from the published manifest. */
export const frozenDigests = ({ gel }) => ({ modele: gel.modele.empreinte, corpus: gel.corpus.empreinte, prompt: gel.prompt.empreinte });

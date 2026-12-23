import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { freemem } from 'node:os';
import { join } from 'node:path';
import { parameters, ports, repoDir, workDir } from './src/config.mjs';
import { runControls } from './src/controls.mjs';
import { corpusDefects, loadCorpus } from './src/corpus.mjs';
import { MINIMUM_FREE_BYTES, startEngine } from './src/engine.mjs';
import { buildManifest, frozenDigests } from './src/manifest.mjs';
import { prepareCandidates } from './src/prepare.mjs';
import { findJava } from './src/processes.mjs';
import { exportCampaign } from './src/report.mjs';
import { runCampaign } from './src/runner.mjs';
import { createSimulator } from './src/simulator.mjs';

const USAGE = `Usage : run <commande>
  preparer    installe les candidats épinglés dans des dossiers ignorés (réseau requis)
  manifeste   décrit le poste et gèle modèle, corpus, prompt et paramètres
  controles   exécute les contrôles éliminatoires sur le simulateur
  essai       campagne courte sur les deux profils, conservée à part
  simule      campagne complète sur le moteur simulé
  reel        campagne complète sur un moteur Ollama dédié
  exporter    produit CSV, JSON et Markdown à partir des séries terminées
Arrêt propre : Ctrl+C, ou création du fichier benchmarks/work/ARRET. Relancer la même commande reprend les séries manquantes.`;

const outDir = join(repoDir, 'docs', 'benchmarks', 'm0');
const manifestFile = join(outDir, 'manifest.json');
const stopFile = join(workDir, 'ARRET');
const writeJson = (file, value) => writeFileSync(file, `${JSON.stringify(value, null, 1)}\n`);

const corpus = loadCorpus();
const defects = corpusDefects(corpus);
if (defects.length) throw new Error(`Corpus invalide : ${defects.join(' ; ')}`);
mkdirSync(workDir, { recursive: true });
mkdirSync(outDir, { recursive: true });
rmSync(stopFile, { force: true });

let stopRequested = false;
process.on('SIGINT', () => { stopRequested = true; console.log('Arrêt demandé : la série en cours sera rejouée.'); });
const shouldStop = () => {
  if (!stopRequested && existsSync(stopFile)) { stopRequested = true; console.log('Arrêt demandé par fichier.'); }
  if (!stopRequested && freemem() < MINIMUM_FREE_BYTES) { stopRequested = true; console.log('Arrêt : moins de 2 Gio de mémoire libre.'); }
  return stopRequested;
};

function frozen() {
  if (!existsSync(manifestFile)) throw new Error('Manifeste absent : lancer d’abord la commande manifeste');
  const digests = frozenDigests(JSON.parse(readFileSync(manifestFile, 'utf8')));
  for (const name of ['corpus', 'prompt']) if (digests[name] !== corpus.empreintes[name]) throw new Error(
    `Campagne gelée, élément modifié : ${name}`,
  );
  return digests;
}

async function campaign(profil, dir, settings = parameters) {
  const digests = frozen();
  const common = { dir, profil, corpus, digests, java: findJava(), settings, shouldStop, log: console.log };
  if (profil === 'simule') {
    const simulator = createSimulator({ delayMs: parameters.delai_simule_ms, model: parameters.modele_simule });
    try {
      return await runCampaign({ ...common, engine: await simulator.listen(ports.simulateur), model: parameters.modele_simule });
    } finally {
      await simulator.close();
    }
  }
  const engine = await startEngine(digests.modele);
  // The summaries stay in the ignored work directory, for the blind human review only.
  const summaries = new Map();
  const onSummary = (candidat, article, texte) => summaries.set(`${candidat}|${article.id}`, { candidat, cas: article.id, texte });
  try {
    return await runCampaign({ ...common, engine: engine.url, model: parameters.modele, unload: engine.unload, onSummary });
  } finally {
    const { externes, rss_mio: rss } = engine.sampler.latest;
    // Null when the engine log does not state the setting.
    const declared = /OLLAMA_NO_CLOUD:(true|false)/.exec(readFileSync(engine.logFile, 'utf8'));
    const cloudDisabled = declared && declared[1] === 'true';
    writeJson(join(dir, 'moteur.json'), {
      environnement: engine.environnement, connexions_hors_boucle_locale: externes, rss_mio: rss && Math.round(rss),
      cloud_desactive_dans_le_journal: cloudDisabled,
    });
    if (summaries.size) writeJson(join(dir, 'resumes-a-relire.json'), [...summaries.values()]);
    await engine.stop();
  }
}

const runDir = join(workDir, 'm0');
const commands = {
  preparer: prepareCandidates,
  async manifeste() {
    const engine = await startEngine();
    try {
      writeJson(manifestFile, await buildManifest(corpus, engine.url));
    } finally {
      await engine.stop();
    }
  },
  async controles() {
    writeJson(join(outDir, 'controls.json'), await runControls(corpus, findJava(), console.log));
  },
  async essai() {
    const short = { ...parameters, series: [1], passages: 1, concurrences: [1, 2], demarrages_froids: 1 };
    const dir = join(workDir, 'essai');
    rmSync(dir, { recursive: true, force: true });
    for (const profil of ['simule', 'reel']) await campaign(profil, dir, short);
    exportCampaign(dir, join(dir, 'export'), { runId: 'essai' });
  },
  simule: () => campaign('simule', runDir),
  reel: () => campaign('reel', runDir),
  async exporter() {
    exportCampaign(runDir, outDir, { runId: 'm0', digests: { reel: frozen().modele } });
  },
};

const command = commands[process.argv[2]];
if (!command) {
  console.error(USAGE);
  process.exitCode = 2;
} else {
  const result = await command();
  if (result?.interrompue) {
    console.log(`Campagne interrompue après ${result.done} série(s) ; relancer pour reprendre.`);
    process.exitCode = 3;
  } else console.log('Terminé.');
}

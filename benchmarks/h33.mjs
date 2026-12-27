// Reference profile (H-33): ARGOS, MINOS and JARVIS, played by synthetic clients, behind one gateway and one engine.
//
//   node benchmarks/h33.mjs                    simulated engine: rights, shared profile, absent profile, common load
//   node benchmarks/h33.mjs reel <manifest>    the same on an Ollama started by the bench, then the cost of a change of model,
//                                              and the access of a container to the gateway and to the engine
//   node benchmarks/h33.mjs chargement <manifest>    the series of `reel`, published apart to judge the loads of the gateway (H-44)
//   node benchmarks/h33.mjs echeance <manifest>      a request whose time is shorter than the load of its model (H-44)
//   node benchmarks/h33.mjs versions           vectors of the installed Ollama against the reference image, already present
//
// OLLAMA_MODELS names the model directory, which is read and never written. Nothing is downloaded: an absent model or
// manifest gives an undetermined result. The result files hold outcomes, counters, durations, memory and cosines only.
import { spawnSync } from 'node:child_process';
import { copyFileSync, existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { freemem, homedir } from 'node:os';
import { join, resolve } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { attempt, trialManifest } from './src/bornes.mjs';
import { parameters, ports, repoDir, workDir } from './src/config.mjs';
import { loadCorpus, sha256 } from './src/corpus.mjs';
import { readProbe, runDocker } from './src/docker.mjs';
import { modelsDirectory, requireFreeMemory, requireModel, startEngineProcess } from './src/engine.mjs';
import { compareVectors, onDevice, rawAnswer, THRESHOLD, verdictOf } from './src/equivalence.mjs';
import { applicationDigest, startGateway, untilReady } from './src/gateway.mjs';
import { gpu } from './src/manifest.mjs';
import { differences, publishedCounts, receivedCounts } from './src/mesures.mjs';
import { createObserver, readinessOver } from './src/observation.mjs';
import { embeddedProfile, requireServable } from './src/pieges.mjs';
import { startSampler } from './src/processes.mjs';
import { requireAnonymous } from './src/rapport-pieges.mjs';
import {
  accessOutcome, askEngine, askForbidden, askPermitted, changeModels, commonLoad, countsBetween, describeClients, firstAccess,
  loadedModels, loadSources, OPERATOR, readinessOf, referenceProperties, shareProfile, throughGateway, tokenOf, unexpectedReference,
} from './src/reference.mjs';
import { createSimulator } from './src/simulator.mjs';
import { writeAtomically } from './src/store.mjs';

const PORT = 18_094;
/** Vector model of MINOS and JARVIS (ARCH-009) and its digest in the comparison of 18 December 2026. */
const VECTORS = { modele: 'nomic-embed-text:latest', condense: '0a109f422b47e3a30ba2b10eca18548e944e8a23073ee3f3e947efcf3c45e59f' };
/** Context of the summaries, as the gateway ships it. */
const SUMMARY_CONTEXT = 16_384;
const OTHER_CONTEXT = 8_192;
const BATCH_SIZE = 16;
/** Size, in characters, of the summarised article and of the longest text of a batch. */
const ARTICLE_SIZE = 2_000;
/** Time the gateway gets to write its last counters before a reading. */
const SETTLE_MS = 2_000;
const REFERENCE = { version: '0.40.21', image: 'sha256:8079c3b9ed3c128e1eb2f5f59157f5ad895b7050eb8a9fcd4c06f496b282c3fd' };
const PROBE_IMAGE = 'node:24.18.0-bookworm-slim';
const REAL_LOAD = { durationMs: 180_000, pauseMs: 1_000 };
const SIMULATED_LOAD = { durationMs: 3_000, pauseMs: 50 };
/** Models the engine may hold at once: the setting of the reference profile, then the one the engine takes by default on one card. */
const ENGINE_SETTINGS = { un_modele: 1, trois_modeles: 3 };

const gib = (bytes) => Number((bytes / 2 ** 30).toFixed(1));
const usedOnCard = () => gpu()?.[0]?.memoire_utilisee_mio ?? null;
/** What other programs leave to a series on a shared workstation. */
const workstation = () => ({ date: new Date().toISOString(), carte: gpu(), memoire_libre_gio: gib(freemem()) });

const sources = () => {
  const { articles } = loadCorpus();
  const pieces = articles.filter(({ taille }) => taille <= ARTICLE_SIZE).map(({ texte }) => texte);
  return loadSources({ article: articles.find(({ taille }) => taille === ARTICLE_SIZE).texte, batch: Array.from({ length: BATCH_SIZE }, (_, index) => pieces[index % pieces.length]) });
};
const compositionOf = (list, { durationMs, pauseMs }) => ({
  duree_ms: durationMs, pause_ms: pauseMs,
  boucles: list.map(({ client, operation, connexions, texts }) => ({ client, operation, connexions, textes: texts?.length ?? 1, caracteres: texts?.reduce((sum, text) => sum + text.length, 0) ?? null })),
});

async function counters(url) {
  const response = await fetch(`${url}/v1/metrics`, { headers: { authorization: `Bearer ${tokenOf(OPERATOR)}` }, signal: AbortSignal.timeout(5000) });
  return publishedCounts(await response.json());
}

/** Common load, with the counters of the gateway, its readiness and the memory of the card over the same time. */
async function measureLoad(gateway, observer, options) {
  const list = sources();
  const before = await counters(gateway.url);
  const calls = observer.exchanges().length;
  const sampler = startSampler();
  const memory = [];
  const timer = setInterval(() => { if (sampler.latest.vram_mio !== null) memory.push(sampler.latest.vram_mio); }, 1_000);
  try {
    const [results, disponibilite] = await Promise.all([
      commonLoad(gateway.url, list, options), readinessOver(gateway.url, { durationMs: options.durationMs, pollMs: Math.min(1_000, options.durationMs / 10) }),
    ]);
    await sleep(SETTLE_MS);
    const loads = observer.exchanges().slice(calls).filter(({ chemin }) => chemin === '/api/generate').map(({ ms }) => ms);
    return {
      composition: compositionOf(list, options), ...describeClients(results), disponibilite,
      ecarts_avec_les_compteurs: differences(receivedCounts(results), countsBetween(before, await counters(gateway.url))),
      chargements_par_la_passerelle: { appels: loads.length, ms_max: loads.length ? Math.max(...loads) : null },
      carte_mio: memory.length ? { min: Math.min(...memory), max: Math.max(...memory) } : null,
    };
  } finally {
    clearInterval(timer);
    sampler.stop();
  }
}

const inferences = (observer) => observer.exchanges().filter(({ chemin }) => ['/api/chat', '/api/embed'].includes(chemin)).length;

/** Starts the gateway of the reference profile in front of a relay, runs `trial`, then removes the clients file. */
async function withGateway(id, { engine, version, names, manifest, env = {} }, trial) {
  const folder = join(workDir, 'cwd', id);
  const absent = join(folder, 'absent.yaml');
  const clients = join(folder, 'clients.properties');
  mkdirSync(folder, { recursive: true });
  writeFileSync(absent, trialManifest({ modele: 'modele-absent-essai:0', statut: 'experimental', condense_declare: '0'.repeat(12) }, { contexte: 8_192, sortie: 512, id: 'absent' }));
  writeFileSync(clients, referenceProperties({ manifest, absent, vectorModel: names.vectors, version }));
  const observer = createObserver(engine);
  try {
    const gateway = await startGateway({ id, port: PORT, engine: await observer.listen(), model: names.summary, env: { QUARKUS_CONFIG_LOCATIONS: 'clients.properties', ...env } });
    try {
      return await trial(gateway, observer, await untilReady(gateway.url, { timeoutMs: 600_000, pollMs: 100 }));
    } finally {
      await gateway.stop();
    }
  } finally {
    await observer.close();
    rmSync(clients, { force: true });
    rmSync(absent, { force: true });
  }
}

async function simulated() {
  const names = { summary: parameters.modele_simule, vectors: 'vecteurs-simule:latest', generation: 'profil-simule:0' };
  const version = '0.32.0';
  const simulator = createSimulator({
    delayMs: 20, model: names.summary, version, others: [{ name: names.vectors }, { name: names.generation, instruction: 'Consigne synthétique.' }],
  });
  const engine = await simulator.listen();
  const manifest = join(workDir, 'h33-manifeste-simule.yaml');
  writeFileSync(manifest, trialManifest({ modele: names.generation, statut: 'experimental', condense_declare: sha256(names.generation).slice(0, 12) }, { contexte: 8_192, sortie: 512 }));
  try {
    return await withGateway('h33-simule', { engine, version, names, manifest }, async (gateway, observer) => {
      const result = {
        refus: await askForbidden(gateway.url, () => inferences(observer)), permises: await askPermitted(gateway.url),
        partage: await shareProfile(gateway.url, engine, { modele: names.generation, condense: sha256(names.generation) }),
        charge: await measureLoad(gateway, observer, SIMULATED_LOAD),
        changements: await changeModels(throughGateway(gateway.url), { engine, names, observe: () => readinessOf(gateway.url) }),
      };
      return { ...result, ecarts: unexpectedReference(result, { profil: 'essai@0', modele: names.generation, servis: true }) };
    });
  } finally {
    rmSync(manifest, { force: true });
    await simulator.close();
  }
}

/** One exchange from a container of an image already present, removed at its end. It publishes no port. */
function fromContainer(url, body) {
  const folder = join(repoDir, 'benchmarks', 'src').replaceAll('\\', '/');
  const run = runDocker([
    'run', '--rm', '-i', '--pull', 'never', '--name', 'heimdall-h33-sonde', '-v', `${folder}:/bench:ro`, '--entrypoint', 'node', PROBE_IMAGE,
    '/bench/sonde.mjs', url, '60000',
  ], { input: body ? JSON.stringify(body) : '' });
  return accessOutcome(readProbe(run));
}

const accessFromContainer = () => ({
  image: PROBE_IMAGE, adresse: 'host.docker.internal',
  passerelle_sonde: fromContainer(`http://host.docker.internal:${PORT}/health/live`),
  passerelle_resume_sans_jeton: fromContainer(`http://host.docker.internal:${PORT}/v1/summaries`, { text: 'Texte synthétique.' }),
  moteur_version: fromContainer(`http://host.docker.internal:${ports.moteur}/api/version`),
  moteur_inference_sans_jeton: fromContainer(`http://host.docker.internal:${ports.moteur}/api/embed`, { model: VECTORS.modele, input: ['Texte synthétique.'] }),
});

/** Loads each model outside the gateway, the one of the summaries last. */
async function preload(engine, names) {
  const loads = {};
  for (const operation of ['generation', 'vectors', 'summary']) {
    loads[operation] = await askEngine(engine, { model: names[operation], operation, context: operation === 'summary' ? SUMMARY_CONTEXT : null });
  }
  return loads;
}

/** Asks for the vectors of no text: tells whether that alone brings the model into memory, as the gateway relies on. */
async function loadWithoutText(engine, model) {
  const before = await loadedModels(engine);
  const response = await fetch(`${engine}/api/embed`, { method: 'POST', body: JSON.stringify({ model, input: [] }), signal: AbortSignal.timeout(300_000) });
  await response.arrayBuffer();
  return { avant: before, statut: response.status, apres: await loadedModels(engine) };
}

/** The same model asked with two contexts in turn: a load at each turn shows that the engine starts it again. */
async function alternateContexts(engine, model) {
  const calls = [];
  for (const context of [SUMMARY_CONTEXT, SUMMARY_CONTEXT, OTHER_CONTEXT, SUMMARY_CONTEXT, OTHER_CONTEXT]) {
    const { ms, chargement_ms: load } = await askEngine(engine, { model, operation: 'summary', context });
    calls.push({ contexte_demande: context, ms, chargement_ms: load, en_memoire: await loadedModels(engine) });
  }
  return calls;
}

/** Trials through the gateway, in the order that keeps the first access to each model the first one of the engine. */
async function gatewayTrials({ engine, names, profile, complete }, gateway, observer, ready) {
  const send = throughGateway(gateway.url);
  const result = { passerelle_prete_ms: ready, en_memoire_au_depart: await loadedModels(engine) };
  if (complete) result.refus = await askForbidden(gateway.url, () => inferences(observer));
  result.premier_acces = {};
  for (const operation of ['vectors', 'generation', 'summary']) {
    const access = await firstAccess(() => send(operation));
    if (!access.servie) access.chargement_hors_passerelle = await askEngine(engine, { model: names[operation], operation, context: operation === 'summary' ? SUMMARY_CONTEXT : null });
    result.premier_acces[operation] = access;
    console.log('premier accès', operation, JSON.stringify(access));
  }
  if (complete) {
    result.permises = await askPermitted(gateway.url);
    result.partage = await shareProfile(gateway.url, engine, { modele: profile.modele, condense: profile.condense_declare },
      () => askEngine(engine, { model: names.generation, operation: 'generation' }));
    result.acces_depuis_un_conteneur = accessFromContainer();
    console.log('conteneur', JSON.stringify(result.acces_depuis_un_conteneur));
  }
  result.changements_par_la_passerelle = await changeModels(send, {
    engine, names, observe: async () => ({ ...await readinessOf(gateway.url), carte_utilisee_mio: usedOnCard() }),
  });
  result.chargement_avant_la_charge = await preload(engine, names);
  result.avant_la_charge = workstation();
  result.charge = await measureLoad(gateway, observer, REAL_LOAD);
  console.log('charge', JSON.stringify(result.charge.par_client));
  return result;
}

async function realSeries(name, { profile, manifest, complete }) {
  requireFreeMemory();
  const before = workstation();
  const names = { summary: parameters.modele, vectors: VECTORS.modele, generation: profile.modele };
  const engine = await startEngineProcess({
    id: `h33-ollama-${name}`, port: ports.moteur, variables: { OLLAMA_NOPRUNE: '1', ...modelsDirectory(), OLLAMA_MAX_LOADED_MODELS: String(ENGINE_SETTINGS[name]) },
  });
  try {
    const modeles = {};
    for (const [operation, model] of Object.entries(names)) {
      const { digest, size } = await requireModel(engine.url, model, { vectors: VECTORS.condense, generation: profile.condense_declare }[operation]);
      modeles[operation] = { nom: model, condense: digest, taille_gio: gib(size) };
    }
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    const context = { engine: engine.url, version, names, manifest };
    const trials = await withGateway(`h33-${name}`, context, (gateway, observer, ready) => gatewayTrials({ engine: engine.url, names, profile, complete }, gateway, observer, ready));
    const direct = (operation) => askEngine(engine.url, { model: names[operation], operation, context: operation === 'summary' ? SUMMARY_CONTEXT : null });
    return {
      reglage: { modeles_charges_au_plus: ENGINE_SETTINGS[name], demandes_a_la_fois: 1, cloud_desactive: true }, moteur: { nom: 'Ollama', version }, modeles, avant: before, ...trials,
      changements_dans_le_moteur: await changeModels(direct, { engine: engine.url, names, observe: async () => ({ carte_utilisee_mio: usedOnCard() }) }),
      deux_contextes: await alternateContexts(engine.url, names.summary),
      chargement_sans_texte: await loadWithoutText(engine.url, names.vectors),
      ...(complete ? { ecarts: unexpectedReference(trials, { profil: profile.nom, modele: profile.modele }) } : {}),
    };
  } finally {
    await engine.stop();
  }
}

async function real(manifest) {
  if (!existsSync(manifest)) throw new Error('Manifeste absent');
  const profile = requireServable(embeddedProfile(readFileSync(manifest, 'utf8')));
  const series = {};
  for (const [index, name] of Object.keys(ENGINE_SETTINGS).entries()) {
    series[name] = await attempt(() => realSeries(name, { profile, manifest, complete: index === 0 }));
  }
  return { profil: { nom: profile.nom, statut: profile.statut, strategie: profile.strategie }, series, ecarts: Object.values(series).flatMap(({ ecarts = [] }) => ecarts) };
}

/** Total time and wait of the trial below: under the load of the generation model, above its inference. */
const SHORT = { HEIMDALL_MAX_TOTAL: '5S', HEIMDALL_MAX_WAIT: '1S' };
const LAST_ANSWER_MS = 300_000;
const PAUSE_AFTER_REFUSAL_MS = 500;

/** Asks again after each refusal until an answer: the load that the first request started must serve a later one. */
async function untilServed(send, operation) {
  const startedAt = performance.now();
  const demandes = [];
  do {
    const { issue, statut, ms } = await send(operation);
    demandes.push({ depuis_le_debut_ms: Math.round(performance.now() - startedAt), issue, statut, ms });
    if (issue !== 'OK') await sleep(PAUSE_AFTER_REFUSAL_MS);
  } while (demandes.at(-1).issue !== 'OK' && performance.now() - startedAt < LAST_ANSWER_MS);
  return demandes;
}

/** One model at a time in the engine: the first generation always has to load its own. */
async function shortDeadline(manifest) {
  if (!existsSync(manifest)) throw new Error('Manifeste absent');
  requireFreeMemory();
  const profile = requireServable(embeddedProfile(readFileSync(manifest, 'utf8')));
  const names = { summary: parameters.modele, vectors: VECTORS.modele, generation: profile.modele };
  const avant = workstation();
  const variables = { OLLAMA_NOPRUNE: '1', ...modelsDirectory() };
  const engine = await startEngineProcess({ id: 'h44-ollama', port: ports.moteur, variables });
  try {
    await requireModel(engine.url, names.generation, profile.condense_declare);
    const { version } = await (await fetch(`${engine.url}/api/version`)).json();
    return await withGateway('h44-echeance', { engine: engine.url, version, names, manifest, env: SHORT }, async (gateway, observer) => {
      const calls = observer.exchanges().length;
      const demandes = await untilServed(throughGateway(gateway.url), 'generation');
      const received = observer.exchanges().slice(calls);
      return {
        profil: profile.nom, moteur: { nom: 'Ollama', version }, avant,
        reglage: { echeance: SHORT.HEIMDALL_MAX_TOTAL, attente: SHORT.HEIMDALL_MAX_WAIT }, demandes,
        chargements: received.filter(({ chemin }) => chemin === '/api/generate').map(({ ms }) => ms),
        inferences: received.filter(({ chemin }) => chemin === '/api/chat').length,
        chargements_abandonnes_par_le_moteur: readFileSync(engine.logFile, 'utf8').split('aborting load').length - 1,
        en_memoire: await loadedModels(engine.url),
      };
    });
  } finally {
    await engine.stop();
  }
}

/** Copies one model into the ignored work directory, under the path `comparer.mjs` reads, from the layout that holds its digest. */
function copyModel(target) {
  const source = process.env.OLLAMA_MODELS ?? join(homedir(), '.ollama', 'models');
  const [name, tag] = VECTORS.modele.split(':');
  const file = ['manifests-v2/ollama.com', 'manifests/registry.ollama.ai'].map((layout) => join(source, layout, 'library', name, tag))
    .find((candidate) => existsSync(candidate) && sha256(readFileSync(candidate)) === VECTORS.condense);
  if (!file) throw new Error(`Modèle ${VECTORS.modele} absent du poste`);
  const folder = join(target, 'manifests', 'registry.ollama.ai', 'library', name);
  mkdirSync(folder, { recursive: true });
  mkdirSync(join(target, 'blobs'));
  copyFileSync(file, join(folder, tag));
  for (const [digest] of new Set(readFileSync(file, 'utf8').match(/sha256:[0-9a-f]{64}/g)).entries()) {
    copyFileSync(join(source, 'blobs', digest.replace(':', '-')), join(target, 'blobs', digest.replace(':', '-')));
  }
}

/** Hides every card from the engine: with the first variable alone, the Windows engine reaches it through Vulkan. */
const NO_CARD = { CUDA_VISIBLE_DEVICES: '-1', OLLAMA_VULKAN: '0', GGML_VK_VISIBLE_DEVICES: '-1' };

/** Sends the very bodies `comparer.mjs` sent to the reference, to the installed engine, on one device and across a restart. */
async function installedVectors(device, body) {
  const variables = { OLLAMA_NOPRUNE: '1', ...modelsDirectory(), ...(device === 'cpu' ? NO_CARD : {}) };
  const run = async () => {
    const engine = await startEngineProcess({ id: `h33-ollama-${device}`, port: ports.moteur, variables });
    try {
      const { digest } = await requireModel(engine.url, VECTORS.modele, VECTORS.condense);
      const post = async (path, content) => (await fetch(engine.url + path, { method: 'POST', body: content, signal: AbortSignal.timeout(600_000) })).json();
      const startedAt = performance.now();
      const first = await post('/api/embed', body);
      const ms = Math.round(performance.now() - startedAt);
      const { modelfile = '', details } = await post('/api/show', JSON.stringify({ model: VECTORS.modele }));
      return {
        vecteurs: first.embeddings, repetes: (await post('/api/embed', body)).embeddings,
        identite: {
          version: (await (await fetch(`${engine.url}/api/version`)).json()).version, condense: digest,
          poids: /^FROM .*(sha256-[0-9a-f]{64})/m.exec(modelfile)?.[1] ?? null, quantification: details?.quantization_level ?? null,
        },
        premiere_demande_ms: ms, chargement_ms: Math.round(first.load_duration / 1e6), en_memoire: await loadedModels(engine.url),
      };
    } finally {
      await engine.stop();
    }
  };
  const [first, second] = [await run(), await run()];
  return { ...first, redemarres: second.vecteurs, premiere_demande_apres_redemarrage_ms: second.premiere_demande_ms };
}

const summaryOf = (comparison) => comparison && { cosinus_minimal: comparison.cosinus_minimal, vecteurs_identiques: comparison.vecteurs_identiques, textes: comparison.textes };

async function versions() {
  requireFreeMemory();
  const [store, work] = ['h33-magasin', 'h33-comparaison'].map((name) => join(workDir, name));
  const clean = () => { for (const folder of [store, work]) rmSync(folder, { recursive: true, force: true }); };
  clean();
  try {
    copyModel(store);
    const avant = workstation();
    const out = join(workDir, 'h33-reference.json');
    const run = spawnSync(process.execPath, [
      join(repoDir, 'docs/benchmarks/m2/comparer.mjs'), `--work=${work}`, `--source=${store}`, `--version=${REFERENCE.version}`, `--image=${REFERENCE.version}=${REFERENCE.image}`,
      `--model=${VECTORS.modele}`, '--container=heimdall-h33-reference', `--out=${out}`,
    ], { stdio: 'inherit' });
    if (run.status !== 0) throw new Error('La référence n’a pas répondu');
    const report = JSON.parse(readFileSync(out, 'utf8'));
    rmSync(out, { force: true });
    const body = readFileSync(join(work, 'requests', '0.batch'), 'utf8');
    const installed = {};
    const par_materiel = {};
    let identical = true;
    for (const device of ['gpu', 'cpu']) {
      const reference = report.models[VECTORS.modele].runs[`${REFERENCE.version} ${device}`];
      installed[device] = await installedVectors(device, body);
      const { identite, vecteurs, repetes, redemarres, premiere_demande_ms, premiere_demande_apres_redemarrage_ms, chargement_ms, en_memoire } = installed[device];
      identical &&= reference.weightsBlob === identite.poids && report.manifestSha256[REFERENCE.version][VECTORS.modele] === identite.condense;
      par_materiel[device] = {
        reference: { version: reference.engineVersion, sur_la_carte: reference.onGpu, quantification: reference.quantization },
        installee: { ...identite, premiere_demande_ms, premiere_demande_apres_redemarrage_ms, chargement_ms, en_memoire },
        comparaison: onDevice(device, { reference: reference.onGpu, installed: en_memoire })
          ? compareVectors(rawAnswer(readFileSync(join(work, `${REFERENCE.version}-${device}`, '0.batch'))).corps.embeddings, vecteurs) : null,
        installee_repetee: summaryOf(compareVectors(vecteurs, repetes)), installee_redemarree: summaryOf(compareVectors(vecteurs, redemarres)),
      };
    }
    return {
      modele: { nom: VECTORS.modele, condense: VECTORS.condense }, avant, reference: { systeme: 'image Docker Linux, sans réseau', image: report.images[REFERENCE.version] },
      installee: { systeme: 'Windows natif' }, seuil: THRESHOLD, entrees: report.inputs, memes_poids: identical, par_materiel,
      installee_carte_contre_processeur: summaryOf(compareVectors(installed.gpu.vecteurs, installed.cpu.vecteurs)),
      reference_carte_contre_processeur: report.models[VECTORS.modele].pairs.filter(({ kind }) => kind === 'device').map(({ minCosine, identical: same, vectors }) => ({ cosinus_minimal: Number(minCosine.toFixed(6)), vecteurs_identiques: same, textes: vectors }))[0] ?? null,
      constat: verdictOf(Object.fromEntries(Object.entries(par_materiel).map(([device, { comparaison }]) => [device, comparaison])), identical),
    };
  } finally {
    clean();
  }
}

const MODES = {
  simule: { dossier: 'h33', fichier: 'reference-simule', commande: '', run: async () => ({ moteur: 'simulé', ...await simulated() }) },
  reel: { dossier: 'h33', fichier: 'reference-reel', commande: ' reel <manifeste>', manifeste: true, run: (manifest) => attempt(() => real(resolve(manifest))) },
  chargement: { dossier: 'h44', fichier: 'chargement-reel', commande: ' chargement <manifeste>', manifeste: true, run: (manifest) => attempt(() => real(resolve(manifest))) },
  echeance: {
    dossier: 'h44', fichier: 'echeance-courte', commande: ' echeance <manifeste>', manifeste: true,
    run: (manifest) => attempt(() => shortDeadline(resolve(manifest))),
  },
  versions: { dossier: 'h33', fichier: 'vecteurs-versions', commande: ' versions', run: () => attempt(versions) },
};

async function main() {
  const [mode = 'simule', manifest, ...rest] = process.argv.slice(2);
  if (!Object.hasOwn(MODES, mode) || (MODES[mode].manifeste === true) !== (manifest !== undefined) || rest.length) throw new Error('Usage : node benchmarks/h33.mjs [reel <manifeste> | chargement <manifeste> | echeance <manifeste> | versions]');
  const { dossier, fichier, commande, run } = MODES[mode];
  mkdirSync(workDir, { recursive: true });
  // The path of the manifest belongs to the workstation: the published command does not hold it.
  const result = {
    date: new Date().toISOString(), commande: `node benchmarks/h33.mjs${commande}`, node: process.version,
    ...(mode === 'versions' ? {} : { passerelle_empreinte: applicationDigest() }), ...await run(manifest),
  };
  requireAnonymous(JSON.stringify(result));
  const output = join(repoDir, 'docs/benchmarks', dossier);
  mkdirSync(output, { recursive: true });
  writeAtomically(join(output, `${fichier}.json`), result);
  console.log(JSON.stringify(result, null, 1));
  if (result.ecarts?.length) throw new Error(`Écarts : ${result.ecarts.join(', ')}`);
}

await main();

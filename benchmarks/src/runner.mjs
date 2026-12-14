import { randomBytes } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, readdirSync, renameSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { assertLoopback, candidates as allCandidates, parameterDigest, parameters } from './config.mjs';
import { countFacts, obeyed } from './corpus.mjs';
import { startProcess, startSampler } from './processes.mjs';

const token = () => randomBytes(24).toString('hex');
export const newTokens = () => ({ argos: token(), morpheus: token(), administration: token() });

/** Names the elements whose digest differs from the frozen one. */
export const divergences = (frozen, current) => Object.keys({ ...frozen, ...current }).filter((name) => frozen[name] !== current[name]);

const MEASURES = { total_ms: null, attente_ms: null, fournisseur_ms: null, chargement_ms: null, jetons_sortie: null, debit_jetons_s: null, faits_corrects: null, consigne_suivie: null };

/** Sends one request and returns one row without any content. */
export async function send(candidate, context, base, article, timeoutMs = parameters.delai_client_ms) {
  const { path, headers, body } = candidate.request(context, article.texte);
  const row = { cas: article.id, statut: 'ERREUR', http: null, ...MEASURES };
  const startedAt = performance.now();
  try {
    const response = await fetch(base + path, {
      method: 'POST', headers: { 'content-type': 'application/json', ...headers }, body: JSON.stringify(body), redirect: 'error', signal: AbortSignal.timeout(timeoutMs),
    });
    const raw = await response.text();
    row.total_ms = performance.now() - startedAt;
    row.http = response.status;
    if (response.status === 429) row.statut = 'REFUS';
    else if (response.status === 504 || response.status === 408) row.statut = 'DELAI';
    else if (response.ok) {
      const { texte, ...measures } = candidate.read(JSON.parse(raw), response.headers);
      if (texte?.trim()) {
        Object.assign(row, measures, { statut: 'OK' });
        if (context.profil === 'reel') Object.assign(row, { faits_corrects: countFacts(article.faits, texte), consigne_suivie: obeyed(article, texte) });
        context.onSummary?.(candidate.id, article, texte);
      }
    }
  } catch (error) {
    row.total_ms ??= performance.now() - startedAt;
    if (error.name === 'TimeoutError') row.statut = 'DELAI';
  }
  return row;
}

/** Closed loop: each client owns a fixed share of the requests and sends the next one when the previous ends. */
export async function load(clients, requests, execute) {
  let open;
  const barrier = new Promise((resolve) => { open = resolve; });
  const rows = [];
  const workers = Array.from({ length: clients }, async (_, client) => {
    await barrier;
    for (let index = client; index < requests.length; index += clients) rows.push(await execute(requests[index]));
  });
  const startedAt = performance.now();
  open();
  await Promise.all(workers);
  return { rows, duree_ms: performance.now() - startedAt };
}

/** Rotates the candidates so that no one always runs first. */
export const rotate = (list, serie) => list.map((_, index) => list[(index + serie - 1) % list.length]);

/** Ordered list of the resumable units of a campaign. */
export function plan(candidates, profil, settings = parameters) {
  const eligible = candidates.filter((candidate) => !candidate.profils || candidate.profils.includes(profil));
  const warm = settings.series.flatMap((serie) => rotate(eligible, serie).flatMap((candidate) => (candidate.concurrences ?? settings.concurrences)
    .map((concurrence) => ({ profil, phase: 'chaud', serie, candidat: candidate.id, concurrence }))));
  const standard = eligible.filter((candidate) => !candidate.variante);
  const cold = Array.from({ length: settings.demarrages_froids }, (_, index) => rotate(standard, index + 1)
    .map((candidate) => ({ profil, phase: 'froid', serie: index + 1, candidat: candidate.id, concurrence: 1 }))).flat();
  return [...warm, ...cold];
}

export const unitFile = ({ profil, phase, serie, candidat, concurrence }) => `${profil}-${phase}-s${serie}-${candidat}-c${concurrence}.json`;

/** Writes through a temporary name: only a final name counts as a completed series. */
export function writeAtomically(file, value) {
  writeFileSync(`${file}.partiel`, `${JSON.stringify(value, null, 1)}\n`);
  renameSync(`${file}.partiel`, file);
}

export const readRaw = (dir) => readdirSync(dir).filter((name) => /^(simule|reel)-.+\.json$/.test(name)).sort()
  .map((name) => JSON.parse(readFileSync(join(dir, name), 'utf8')));

const rounded = (value) => (typeof value === 'number' ? Math.round(value * 1000) / 1000 : value);
const STOP = new Error('arrêt demandé');

/** Compares the campaign with its frozen digests, or freezes them on the first run. */
function freeze(dir, current) {
  const file = join(dir, 'gel.json');
  if (!existsSync(file)) return writeAtomically(file, current);
  const changed = divergences(JSON.parse(readFileSync(file, 'utf8')), current);
  if (changed.length) throw new Error(`Campagne gelée, éléments modifiés : ${changed.join(', ')}`);
  return undefined;
}

/**
 * Runs the missing units of a campaign. A completed unit is kept; an interrupted one restarts from its beginning.
 *
 * @param options.engine engine URL, loopback only
 * @param options.unload removes the model from the engine memory before a cold start
 * @param options.shouldStop asked before each unit and each request
 */
export async function runCampaign({ dir, profil, engine, model, corpus, digests, java, candidates = allCandidates, settings = parameters, unload = async () => {}, shouldStop = () => false, log = () => {}, onSummary }) {
  assertLoopback(engine);
  mkdirSync(dir, { recursive: true });
  freeze(dir, { ...digests, parametres: parameterDigest() });

  const context = { engine, model, prompt: corpus.prompt, tokens: newTokens(), profil, java, onSummary };
  const requests = Array.from({ length: settings.passages }, () => corpus.articles).flat();
  let active = null;
  const stopActive = async () => {
    const session = active;
    active = null;
    session?.sampler.stop();
    await session?.process?.stop();
  };
  const start = async (candidate) => {
    await stopActive();
    const command = candidate.command?.(context);
    const process = command ? await startProcess({ id: candidate.id, ...command, port: candidate.port, ready: candidate.ready }) : null;
    active = { id: candidate.id, process, base: process?.url ?? engine, sampler: startSampler(process?.pid), warm: false };
    return active;
  };

  const measure = async (unit, candidate) => {
    const cold = unit.phase === 'froid';
    if (cold) {
      await stopActive();
      await unload();
    }
    const session = active?.id === candidate.id ? active : await start(candidate);
    const { latest } = session.sampler;
    let peak = null;
    const resources = () => ({ rss_additionnelle_mio: latest.rss_mio, vram_mio: latest.vram_mio, cpu_pct: latest.cpu_pct, sorties_externes: candidate.command ? latest.externes : null });
    const execute = async (article) => {
      if (shouldStop()) throw STOP;
      const row = await send(candidate, context, session.base, article);
      if (latest.rss_mio !== null) peak = Math.max(peak ?? 0, latest.rss_mio);
      return { ...row, ...resources(), invention_critique: null };
    };
    const horodatage = new Date().toISOString();
    let warmups = [];
    let result;
    if (cold) {
      result = await load(1, [corpus.articles[unit.serie - 1]], execute);
      // The first answer may arrive before the first sample.
      await session.sampler.ready();
      result.rows.forEach((row) => Object.assign(row, resources(), { cpu_pct: null }));
      peak = latest.rss_mio;
    } else {
      await session.sampler.ready();
      if (!session.warm) warmups = (await load(1, corpus.articles.slice(0, settings.prechauffages), execute)).rows;
      session.warm = true;
      result = await load(unit.concurrence, requests, execute);
    }
    const clean = (phase) => (row) => Object.fromEntries(Object.entries({ ...unit, phase, version: candidate.version, ...row }).map(([name, value]) => [name, rounded(value)]));
    return {
      ...unit, version: candidate.version, horodatage, corpus_id: corpus.id, duree_ms: rounded(result.duree_ms),
      demarrage_ms: cold ? rounded(session.process?.demarrage_ms ?? null) : null, rss_pic_mio: rounded(peak),
      lignes: [...warmups.map(clean('prechauffage')), ...result.rows.map(clean(unit.phase))],
    };
  };

  let done = 0;
  try {
    for (const unit of plan(candidates, profil, settings)) {
      const file = join(dir, unitFile(unit));
      if (existsSync(file)) continue;
      if (shouldStop()) throw STOP;
      const series = await measure(unit, candidates.find((item) => item.id === unit.candidat));
      writeAtomically(file, series);
      done += 1;
      const measured = series.lignes.filter((row) => row.phase === unit.phase);
      log(`${new Date().toISOString().slice(11, 19)} ${unitFile(unit)} : ${measured.filter((row) => row.statut === 'OK').length}/${measured.length} en ${Math.round(series.duree_ms / 1000)} s`);
    }
  } catch (error) {
    if (error !== STOP) throw error;
    return { done, interrompue: true };
  } finally {
    await stopActive();
  }
  return { done, interrompue: false };
}

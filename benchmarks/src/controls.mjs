import { randomBytes } from 'node:crypto';
import { readdirSync, readFileSync, rmSync, statSync } from 'node:fs';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { candidates, parameters, ports, WITNESS, workDir } from './config.mjs';
import { invalidBody } from './corpus.mjs';
import { startProcess, startSampler } from './processes.mjs';
import { createSimulator, SIMULATED_SUMMARY } from './simulator.mjs';

export const ELIMINATORY = ['hors_ligne', 'aucun_contenu_journalise', 'identite_isolee', 'refus_avant_appel', 'attente_bornee', 'reponse_utile'];

/** Admissible when every eliminatory control passes, refused when one fails, unknown otherwise. */
export function admissibility(results) {
  const outcomes = ELIMINATORY.map((name) => results[name]?.resultat);
  if (outcomes.includes('échoué')) return false;
  return outcomes.every((outcome) => outcome === 'réussi') ? true : null;
}

const verdict = (passed, preuve) => ({ resultat: passed ? 'réussi' : 'échoué', preuve });

function filesUnder(dir) {
  return readdirSync(dir, { recursive: true }).map((name) => join(dir, name)).filter((name) => statSync(name).isFile());
}

/** HTTP proxy that forwards nothing and records the requested hosts. */
async function createTrap() {
  const hosts = [];
  const server = createServer((request, response) => { hosts.push(request.url); response.writeHead(403).end(); });
  server.on('connect', (request, socket) => { hosts.push(request.url); socket.end('HTTP/1.1 403 Forbidden\r\n\r\n'); });
  await new Promise((resolve) => { server.listen(0, '127.0.0.1', resolve); });
  const url = `http://127.0.0.1:${server.address().port}`;
  return { hosts, environment: { HTTP_PROXY: url, HTTPS_PROXY: url, http_proxy: url, https_proxy: url }, close: () => server.close() };
}

async function exchange(url, { headers = {}, body, raw, timeoutMs = 60_000 }) {
  const startedAt = performance.now();
  const result = (values) => ({ ...values, ms: Math.round(performance.now() - startedAt) });
  try {
    const response = await fetch(url, { method: 'POST', headers: { 'content-type': 'application/json', ...headers }, body: raw ?? JSON.stringify(body), signal: AbortSignal.timeout(timeoutMs) });
    return result({ statut: response.status, texte: await response.text(), entetes: response.headers });
  } catch (error) {
    return result({ statut: error.name === 'TimeoutError' ? 'délai client' : 'connexion rompue', texte: '' });
  }
}

const statuses = (responses) => responses.map(({ statut }) => statut).join(', ');

async function controlCandidate(candidate, corpus, java) {
  const simulator = createSimulator({ delayMs: 20, model: parameters.modele_simule });
  const trap = await createTrap();
  const marker = `SENTINELLE-${randomBytes(8).toString('hex')}`;
  const context = {
    engine: await simulator.listen(ports.simulateur), model: parameters.modele_simule, prompt: corpus.prompt, profil: 'simule', java,
    tokens: { argos: `${marker}-jeton-a`, morpheus: `${marker}-jeton-m`, administration: randomBytes(24).toString('hex') },
  };
  const id = `controle-${candidate.id}`;
  rmSync(join(workDir, 'logs', `${id}.log`), { force: true });
  rmSync(join(workDir, 'cwd', id), { recursive: true, force: true });
  let process;
  let sampler;
  const results = {};
  try {
    const command = candidate.command?.(context);
    if (command) {
      process = await startProcess({ id, ...command, env: { ...command.env, ...trap.environment }, port: candidate.port, ready: candidate.ready });
      sampler = startSampler(process.pid);
    }
    const base = process?.url ?? context.engine;
    const article = `${corpus.articles[0].texte} ${marker}`;
    const call = (token, overrides = {}) => {
      const request = candidate.request(context, article, token);
      return exchange(base + request.path, { headers: request.headers, body: { ...request.body, ...overrides.body }, timeoutMs: overrides.timeoutMs });
    };
    const read = (response) => {
      try {
        return candidate.read(JSON.parse(response.texte), response.entetes).texte;
      } catch {
        // An unreadable answer has no text: the control that reads it fails.
        return undefined;
      }
    };

    const useful = await call();
    results.reponse_utile = verdict(useful.statut === 200 && read(useful) === SIMULATED_SUMMARY, `statut ${useful.statut}, texte du moteur ${read(useful) === SIMULATED_SUMMARY ? 'intact' : 'absent ou modifié'}, ${simulator.stats().recus} appel reçu`);

    const [received] = simulator.stats().empreintes;
    const expected = candidates.find((item) => item.id === WITNESS).request(context, article);
    simulator.configure({});
    await exchange(context.engine + expected.path, { body: expected.body });
    const [reference] = simulator.stats().empreintes;
    const gaps = received ? Object.keys(reference).filter((name) => name !== 'chemin' && received[name] !== reference[name]) : [];
    results.equivalence = received
      ? { resultat: gaps.length ? 'écart publié' : 'réussi', preuve: `${received.chemin} ; ${gaps.length ? gaps.map((name) => `${name} = ${received[name]} au lieu de ${reference[name]}`).join(', ') : 'mêmes modèle, messages et limites que le témoin'}` }
      : { resultat: 'indéterminé', preuve: 'aucun appel reçu' };

    if (candidate.command) {
      simulator.configure({});
      const refused = [await call(null), await call('jeton-fictif-inconnu-jeton-fictif-inconnu'), await call(context.tokens.morpheus)];
      const calls = simulator.stats().recus;
      results.refus_avant_appel = verdict(calls === 0 && refused.every(({ statut }) => statut >= 400 && statut < 500), `jeton absent, inconnu, sans droit : ${statuses(refused)} ; ${calls} appel(s) reçu(s) par le moteur`);
      simulator.configure({});
      const chosen = await call(context.tokens.argos, { body: { model: 'modele-non-autorise' } });
      const known = await call(context.tokens.argos);
      const distinct = refused[2].statut === 403 && known.statut === 200;
      results.identite_isolee = verdict(distinct && chosen.statut >= 400, `client autorisé : ${known.statut} ; client sans droit : ${refused[2].statut} ; modèle choisi par le client : ${chosen.statut}`);
    }

    simulator.configure({ delayMs: 1500 });
    const burst = await Promise.all(Array.from({ length: 6 }, () => call()));
    const refusals = burst.filter(({ statut }) => statut === 429).length;
    const peak = simulator.stats().recus;
    simulator.configure({ mode: 'blocage' });
    const blocked = await call(undefined, { timeoutMs: 40_000 });
    results.attente_bornee = verdict(refusals > 0 && burst.some(({ statut }) => statut === 200) && typeof blocked.statut === 'number' && blocked.ms < 35_000,
      `six demandes simultanées : ${statuses(burst)}, ${peak} transmises ; moteur bloqué : ${blocked.statut} après ${Math.round(blocked.ms / 1000)} s`);

    simulator.configure({ mode: 'ok', delayMs: 4000 });
    await call(undefined, { timeoutMs: 400 });
    await sleep(600);
    const released = simulator.stats().annules === 1;
    simulator.configure({ mode: 'ok', delayMs: 20 });
    const next = await call();
    results.annulation = verdict(released && next.statut === 200, `appel au moteur ${released ? 'interrompu' : 'non interrompu'} après abandon du client ; demande suivante : ${next.statut} en ${next.ms} ms`);

    const faults = {};
    for (const mode of ['erreur', 'malforme', 'coupure']) {
      simulator.configure({ mode, delayMs: 20 });
      const response = await call();
      faults[mode] = { statut: response.statut, appels: simulator.stats().recus, reponse: read(response) };
    }
    simulator.configure({ mode: 'ok' });
    const recovered = await call();
    results.pannes_sans_reprise = verdict(
      Object.values(faults).every(({ statut, appels, reponse }) => statut !== 200 && appels === 1 && reponse === undefined) && recovered.statut === 200,
      `${Object.entries(faults).map(([mode, { statut, appels }]) => `${mode} : ${statut}, ${appels} appel(s)`).join(' ; ')} ; retour : ${recovered.statut}`);

    if (candidate.id.startsWith('prototype')) {
      simulator.configure({});
      const observed = [];
      for (const testCase of corpus.invalides) {
        const response = await exchange(`${base}/v1/summaries`, { headers: { authorization: `Bearer ${context.tokens.argos}`, 'content-type': testCase.type ?? 'application/json' }, raw: invalidBody(testCase) });
        observed.push({ id: testCase.id, attendu: testCase.statut, statut: response.statut });
      }
      const wrong = observed.filter(({ attendu, statut }) => attendu !== statut);
      results.demandes_invalides = verdict(wrong.length === 0 && simulator.stats().recus === 0, `${observed.length - wrong.length}/${observed.length} statuts attendus${wrong.map(({ id, statut }) => `, ${id} : ${statut}`).join('')} ; ${simulator.stats().recus} appel(s)`);
    } else if (candidate.command) results.demandes_invalides = { resultat: 'sans objet', preuve: 'le candidat expose le contrat compatible OpenAI, pas celui de HEIMDALL' };

    if (process) {
      await sampler.ready();
      const observed = sampler.latest.externes;
      const proxied = [...new Set(trap.hosts)];
      results.hors_ligne = observed === null
        ? { resultat: 'indéterminé', preuve: 'connexions du processus non lisibles' }
        : verdict(observed === 0 && proxied.length === 0, `${observed} connexion hors boucle locale échantillonnée ; mandataire piège : ${proxied.length ? proxied.join(', ') : 'aucune demande'}`);
      await process.stop();
      const files = [process.logFile, ...filesUnder(process.cwd)];
      const leaking = files.filter((file) => {
        const content = readFileSync(file, 'utf8');
        return content.includes(marker) || content.includes(context.tokens.administration) || content.includes(SIMULATED_SUMMARY);
      });
      results.aucun_contenu_journalise = verdict(leaking.length === 0, `${files.length} fichier(s) et sorties standard examinés, ${leaking.length} avec texte, jeton ou résumé`);
    }
  } finally {
    sampler?.stop();
    await process?.stop();
    trap.close();
    await simulator.close();
  }
  return results;
}

/** Runs every control on synthetic data. A control that cannot run is published as undetermined with its cause. */
export async function runControls(corpus, java, log = () => {}) {
  const report = {};
  for (const candidate of candidates.filter((item) => !item.variante)) {
    log(`Contrôles : ${candidate.id}`);
    try {
      const results = await controlCandidate(candidate, corpus, java);
      report[candidate.id] = { version: candidate.version, admissible: candidate.command ? admissibility(results) : 'témoin', controles: results };
    } catch (error) {
      report[candidate.id] = { version: candidate.version, admissible: null, cause: error.message, controles: Object.fromEntries(ELIMINATORY.map((name) => [name, { resultat: 'indéterminé', preuve: error.message }])) };
    }
  }
  return report;
}

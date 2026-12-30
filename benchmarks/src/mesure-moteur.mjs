// Durations one engine states for summaries and vectors, on synthetic text: the same program runs beside the engine in a
// container and on the workstation. Numbers only: no text and no answer is kept.
//   node mesure-moteur.mjs <url> <summary model> <vector model> <count>
import { pathToFileURL } from 'node:url';

const PARAGRAPH = 'Le magasin fictif de la rue des Lilas livre en trois jours. Un colis est arrivé avec un jour de retard. '
  + 'Le service client a proposé un remboursement partiel de douze euros. La cliente a accepté et garde son article. ';
const CONTEXT_TOKENS = 16_384;
const OUTPUT_TOKENS = 400;
const BATCH = 16;

const ms = (nanoseconds) => (nanoseconds === undefined ? null : Math.round(nanoseconds / 1e6));
const perSecond = (count, nanoseconds) => (count && nanoseconds ? Number((count / (nanoseconds / 1e9)).toFixed(1)) : null);

/** Reads the durations of one answer of `/api/chat`. */
export const chatDurations = (body) => ({
  chargement_ms: ms(body.load_duration), total_ms: ms(body.total_duration), jetons_entree: body.prompt_eval_count ?? null,
  jetons_sortie: body.eval_count ?? null, entree_jetons_s: perSecond(body.prompt_eval_count, body.prompt_eval_duration),
  sortie_jetons_s: perSecond(body.eval_count, body.eval_duration),
});

export async function measureEngine(url, { summary, vectors, count }) {
  const call = async (path, body) => {
    const response = await fetch(url + path, { method: body ? 'POST' : 'GET', body: body && JSON.stringify(body), signal: AbortSignal.timeout(600_000) });
    if (!response.ok) throw new Error(`Moteur : ${response.status} sur ${path}`);
    return response.json();
  };
  // Each request has its own first words, so that the engine does not reuse the reading of the previous one.
  const chat = (index) => call('/api/chat', {
    model: summary, stream: false, keep_alive: '10m',
    messages: [{ role: 'system', content: 'Résume en trois phrases.' }, { role: 'user', content: `Dossier ${index}. ${PARAGRAPH.repeat(10)}` }],
    options: { temperature: 0, seed: 42, num_ctx: CONTEXT_TOKENS, num_predict: OUTPUT_TOKENS },
  });
  const embed = (index) => call('/api/embed', {
    model: vectors, keep_alive: '10m', input: Array.from({ length: BATCH }, (_, item) => `Lot ${index}, texte ${item}. ${PARAGRAPH.repeat(3)}`),
  });
  const unload = async () => {
    await call('/api/generate', { model: summary, keep_alive: 0 });
    await call('/api/embed', { model: vectors, keep_alive: 0, input: 'fin' });
  };
  const loaded = async () => (await call('/api/ps')).models.map(({ name, size, size_vram: card, context_length: context }) => ({
    modele: name, taille_octets: size, sur_carte_octets: card, contexte: context ?? null,
  }));

  await unload();
  const { version } = await call('/api/version');
  const froid = chatDurations(await chat(0));
  const resumes = [];
  for (let index = 1; index <= count; index += 1) resumes.push(chatDurations(await chat(index)));
  const enMemoire = await loaded();
  const lots = [];
  for (let index = 0; index <= count; index += 1) {
    const body = await embed(index);
    lots.push({ chargement_ms: ms(body.load_duration), total_ms: ms(body.total_duration) });
  }
  const vecteursEnMemoire = await loaded();
  await unload();
  return { version, premier_resume: froid, resumes, premier_lot: lots[0], lots: lots.slice(1), en_memoire: { resume: enMemoire, vecteurs: vecteursEnMemoire } };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [url, summary, vectors, count] = process.argv.slice(2);
  console.log(JSON.stringify(await measureEngine(url, { summary, vectors, count: Number(count) })));
}

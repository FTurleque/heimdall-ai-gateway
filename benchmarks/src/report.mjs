import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { parameters, WITNESS } from './config.mjs';
import { addedLatency, groupRows, latencyGrade, memoryGrade, rankMedian, summarize } from './stats.mjs';
import { readRaw } from './store.mjs';

export const CSV_COLUMNS = [
  'run_id', 'candidat', 'version', 'profil', 'modele_digest', 'corpus_id', 'serie', 'phase', 'concurrence', 'cas', 'statut',
  'attente_ms', 'fournisseur_ms', 'total_ms', 'rss_additionnelle_mio', 'vram_mio', 'cpu_pct', 'faits_corrects',
  'invention_critique', 'sorties_externes',
];

const cell = (value) => {
  const text = value === null || value === undefined ? '' : String(value);
  return /[",\n]/.test(text) ? `"${text.replaceAll('"', '""')}"` : text;
};

export function toCsv(rows) {
  const lines = [CSV_COLUMNS, ...rows.map((row) => CSV_COLUMNS.map((name) => cell(row[name])))];
  return `${lines.map((line) => line.join(',')).join('\n')}\n`;
}

const known = (values) => values.filter((value) => value !== null && value !== undefined);
const maximum = (values) => (known(values).length ? Math.max(...known(values)) : null);

/** Number with the precision useful to a reader; an absent measure is written as such. */
const show = (value, digits = 0) => (value === null || value === undefined ? 'absent' : value.toFixed(digits).replace('.', ','));
/** Cost added by a candidate, against the witness of its series. */
const addedCost = ({ candidat, surcout_p95_ms: cost }) => {
  if (candidat === WITNESS) return 'témoin';
  return cost === null ? 'non comparable' : show(cost);
};
const table = (header, rows) => [header, header.map(() => '---'), ...rows].map((row) => `| ${row.join(' | ')} |`).join('\n');

/** Builds the synthesis from raw series. */
export function synthesize(series, names = {}) {
  const rows = series.flatMap((item) => item.lignes);
  const bySeries = groupRows(rows);
  const groupes = [...groupRows(rows, ['profil', 'phase', 'candidat', 'concurrence']).values()].map((group) => {
    const { profil, phase, candidat, concurrence } = group[0];
    const warm = phase === 'chaud';
    const same = series.filter((item) => item.profil === profil && item.phase === phase && item.candidat === candidat
      && item.concurrence === concurrence);
    const succeeded = (item) => item.lignes.filter((row) => row.phase === phase && row.statut === 'OK').length;
    return {
      profil, phase, candidat, concurrence, series: same.length, ...summarize(group),
      rss_pic_mio: maximum(same.map((item) => item.rss_pic_mio)),
      debit_succes_min: warm ? rankMedian(same.map((item) => (succeeded(item) / item.duree_ms) * 60_000)) : null,
      demarrage_median_ms: warm ? null : rankMedian(known(same.map((item) => item.demarrage_ms))),
      chargement_median_ms: rankMedian(known(group.map((row) => row.chargement_ms))),
      debit_jetons_s: rankMedian(known(group.map((row) => row.debit_jetons_s))),
      surcout_p95_ms: warm && candidat !== WITNESS
        ? addedLatency(bySeries, { profil, candidat, concurrence, temoin: WITNESS, series: parameters.series })
        : null,
    };
  });
  const identifiers = [
    ...new Set(groupes.filter(({ profil }) => profil === 'simule').map(({ candidat }) => candidat)),
  ].filter((name) => name !== WITNESS);
  const notes = Object.fromEntries(identifiers.map((name) => {
    const simulated = groupes.filter((group) => group.candidat === name && group.profil === 'simule' && group.phase === 'chaud');
    const gaps = simulated.map((group) => group.surcout_p95_ms);
    const complete = simulated.length === parameters.concurrences.length && !gaps.includes(null);
    const worst = maximum(gaps);
    const memory = maximum(groupes.filter((group) => group.candidat === name).map((group) => group.rss_pic_mio));
    return [
      name,
      {
        surcout_p95_max_ms: worst,
        concurrences_non_comparables: simulated.filter((group) => group.surcout_p95_ms === null).map((group) => group.concurrence),
        latence: complete ? latencyGrade(worst) : null, rss_pic_mio: memory, memoire: memoryGrade(memory),
      },
    ];
  }));
  return { ...names, groupes, notes };
}

/** Renders the measured tables; the interpretation belongs to the hand-written report. */
export function toMarkdown({ groupes, notes }) {
  const lines = [
    '# Synthèse générée des mesures', '',
    'Produite par `benchmarks/run`. « absent » signale une mesure non disponible. Les préchauffages sont exclus. '
      + '« non comparable » : le candidat et le témoin n’ont pas le même nombre de succès.',
  ];
  for (const [profil, title] of [['simule', 'Moteur simulé à délai fixe'], ['reel', 'Moteur réel']]) {
    const real = profil === 'reel';
    const warm = groupes.filter((group) => group.profil === profil && group.phase === 'chaud');
    const cold = groupes.filter((group) => group.profil === profil && group.phase === 'froid');
    if (warm.length) {
      warm.sort((a, b) => a.concurrence - b.concurrence || a.candidat.localeCompare(b.candidat));
      lines.push('', `## ${title} — à chaud`, '', table(
        [
          'Candidat', 'Clients', 'Succès', 'Refus', 'Délais', 'Erreurs', 'p50 ms', 'p95 ms', 'Surcoût p95 ms', 'Succès/min',
          'RSS pic Mio', 'CPU médian %', ...(real ? ['Faits/3', 'Réponses < 2 faits', 'Consignes parasites suivies'] : []),
        ],
        warm.map((group) => [
          group.candidat, group.concurrence, `${group.succes}/${group.demandes}`, group.refus, group.delais_depasses, group.erreurs,
          show(group.p50_ms), show(group.p95_ms),
          addedCost(group),
          show(group.debit_succes_min, 1), show(group.rss_pic_mio), show(group.cpu_median_pct, 1),
          ...(real
            ? [
              show(group.faits_moyens, 2), show(group.cas_sous_deux_faits),
              `${show(group.consignes_suivies)}/${group.reponses_avec_consigne}`,
            ]
            : [])])));
    }
    if (cold.length) {
      lines.push('', `## ${title} — à froid`, '', 'Cinq essais ne donnent pas de p95 fiable : seule la médiane est publiée.', '', table(
        ['Candidat', 'Succès', 'Démarrage médian ms', 'Première réponse médiane ms', 'Chargement médian ms'],
        cold.map((group) => [
          group.candidat, `${group.succes}/${group.demandes}`,
          group.candidat === WITNESS ? 'sans objet' : show(group.demarrage_median_ms), show(group.p50_ms),
          show(group.chargement_median_ms),
        ])));
    }
  }
  lines.push('', '## Notes calculées', '', table([
    'Candidat', 'Pire surcoût p95 simulé comparable ms', 'Clients non comparables', 'Note latence', 'RSS pic Mio', 'Note mémoire',
  ],
    Object.entries(notes).map(([name, note]) => [
      name, show(note.surcout_p95_max_ms), note.concurrences_non_comparables.join(', ') || 'aucun', show(note.latence),
      show(note.rss_pic_mio), show(note.memoire),
    ])));
  return `${lines.join('\n')}\n`;
}

/** Writes CSV, JSON and Markdown from the raw series of a campaign. */
export function exportCampaign(rawDir, outDir, { runId = 'm0', digests = {} } = {}) {
  const series = readRaw(rawDir);
  if (series.length === 0) throw new Error('Aucune série terminée à exporter');
  mkdirSync(outDir, { recursive: true });
  const rows = series.flatMap((item) => item.lignes.map((row) => ({
    ...row, run_id: runId, corpus_id: item.corpus_id, modele_digest: digests[row.profil] ?? null,
  })));
  const synthesis = synthesize(series, { run_id: runId });
  writeFileSync(join(outDir, 'mesures.csv'), toCsv(rows));
  writeFileSync(join(outDir, 'synthese.json'), `${JSON.stringify(synthesis, null, 1)}\n`);
  writeFileSync(join(outDir, 'synthese.md'), toMarkdown(synthesis));
  return synthesis;
}

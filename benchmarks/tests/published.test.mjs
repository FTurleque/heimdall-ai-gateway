import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { test } from 'node:test';
import { WITNESS, parameters, repoDir } from '../src/config.mjs';
import { addedLatency, groupRows, summarize } from '../src/stats.mjs';

const published = join(repoDir, 'docs/benchmarks/m0');
/** Fields the CSV cannot give back: followed trapped articles, and the peak that each series file holds. */
const NOT_IN_CSV = ['consignes_suivies', 'reponses_avec_consigne', 'rss_pic_mio'];
const TEXT_COLUMNS = ['run_id', 'candidat', 'version', 'profil', 'modele_digest', 'corpus_id', 'phase', 'cas', 'statut'];

/** Rows of the published CSV: an empty cell is an absent measure. */
function publishedRows() {
  const [header, ...lines] = readFileSync(join(published, 'mesures.csv'), 'utf8').trimEnd().split(/\r?\n/).map((line) => line.split(','));
  const read = (name, cell) => {
    if (TEXT_COLUMNS.includes(name)) return cell;
    return cell === '' ? null : Number(cell);
  };
  return lines.map((cells) => Object.fromEntries(header.map((name, index) => [name, read(name, cells[index])])));
}

test('les mesures publiées de M0 redonnent les chiffres publiés', () => {
  const { groupes } = JSON.parse(readFileSync(join(published, 'synthese.json'), 'utf8'));
  const rows = publishedRows();
  const groups = groupRows(rows, ['profil', 'phase', 'candidat', 'concurrence']);
  const bySeries = groupRows(rows);
  assert.equal(groups.size, groupes.length);
  for (const expected of groupes) {
    const { profil, phase, candidat, concurrence } = expected;
    const key = [profil, phase, candidat, concurrence].join('|');
    const summary = Object.entries(summarize(groups.get(key))).filter(([name]) => !NOT_IN_CSV.includes(name));
    for (const [name, value] of summary) assert.deepEqual(value, expected[name], `${key} : ${name}`);
    if (phase !== 'chaud' || candidat === WITNESS) continue;
    const added = addedLatency(bySeries, { profil, candidat, concurrence, temoin: WITNESS, series: parameters.series });
    assert.equal(added, expected.surcout_p95_ms, `${key} : surcoût`);
  }
});

// Results of a campaign on disk: one file per completed series.
import { readFileSync, readdirSync, renameSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

/** Writes through a temporary name: only a final name counts as a completed series. */
export function writeAtomically(file, value) {
  writeFileSync(`${file}.partiel`, `${JSON.stringify(value, null, 1)}\n`);
  renameSync(`${file}.partiel`, file);
}

export const readRaw = (dir) => readdirSync(dir).filter((name) => /^(simule|reel)-.+\.json$/.test(name)).sort()
  .map((name) => JSON.parse(readFileSync(join(dir, name), 'utf8')));

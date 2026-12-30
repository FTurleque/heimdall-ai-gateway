import assert from 'node:assert/strict';
import { test } from 'node:test';
import { aiCallRows, allPrivate, argosMessage, cgroupUsage, containerLimits, containerLogBound, containerRemotes, countEngineCalls, engineRequests, errorTail, establishedRemotes, followed, hostileReviews, isOpaqueId, isPrivate, leakScan, leakedSecrets, logVerdict, previousImageTag, resourceVerdict, verdict } from '../src/qualification.mjs';
import { createSimulator } from '../src/simulator.mjs';

test('les appels au moteur se comptent sur les seules lignes POST /api/chat', () => {
  const log = [
    '[GIN] 2026/12/15 - 17:02:51 | 200 | 1.2s | 127.0.0.1 | POST     "/api/chat"',
    '[GIN] 2026/12/15 - 17:02:52 | 200 | 2ms | 127.0.0.1 | GET      "/api/ps"',
    '[GIN] 2026/12/15 - 17:02:53 | 200 | 1ms | 127.0.0.1 | POST     "/api/generate"',
    '[GIN] 2026/12/15 - 17:02:54 | 503 | 1ms | 127.0.0.1 | POST     "/api/chat"',
  ].join('\n');
  assert.equal(countEngineCalls(log), 2);
  assert.equal(countEngineCalls(''), 0);
});

test('les chargements et inférences du moteur se relèvent avec leur statut et leur durée', () => {
  const log = [
    'heimdall-ollama-1  | [GIN] 2026/12/15 - 17:02:51 | 200 |         1m43s |      172.20.0.3 | POST     "/api/generate"',
    'heimdall-ollama-1  | [GIN] 2026/12/15 - 17:02:52 | 200 |         2.5ms |      172.20.0.3 | GET      "/api/ps"',
    'heimdall-ollama-1  | [GIN] 2026/12/15 - 17:04:54 | 500 |       2m0.25s |      172.20.0.3 | POST     "/api/chat"',
    '[GIN] 2026/12/15 - 17:05:00 | 200 |    342.1556ms |       127.0.0.1 | POST     "/api/chat"',
    '[GIN] 2026/12/15 - 17:05:01 | 200 |      512.4µs |       127.0.0.1 | POST     "/api/generate"',
  ].join('\n');
  assert.deepEqual(engineRequests(log), [
    { route: 'generate', statut: 200, duree_ms: 103000 },
    { route: 'chat', statut: 500, duree_ms: 120250 },
    { route: 'chat', statut: 200, duree_ms: 343 },
    { route: 'generate', statut: 200, duree_ms: 1 },
  ]);
  assert.deepEqual(engineRequests(''), []);
});

test('le journal des appels IA d’ARGOS se lit ligne par ligne', () => {
  assert.deepEqual(aiCallRows('resume-alerte|HEIMDALL|PRODUIT|2\r\nresume-avis|HEIMDALL|INDISPONIBLE|1\n'), [
    { tache: 'resume-alerte', fournisseur: 'HEIMDALL', issue: 'PRODUIT', nombre: 2 },
    { tache: 'resume-avis', fournisseur: 'HEIMDALL', issue: 'INDISPONIBLE', nombre: 1 },
  ]);
  assert.deepEqual(aiCallRows(''), []);
});

test('une fuite se nomme sans jamais rendre la valeur', () => {
  const secrets = { jeton: 'h10-secret-1', sentinelle: 'SENTINELLE-2', absent: '' };
  assert.deepEqual(leakedSecrets(['rien', 'ligne avec SENTINELLE-2'], secrets), ['sentinelle']);
  assert.deepEqual(leakedSecrets(['rien'], secrets), []);
  assert.ok(!JSON.stringify(leakedSecrets(['h10-secret-1'], secrets)).includes('h10-secret-1'));
});

test('un relevé de fuites compte ce qu’il a examiné, et nomme les journaux qu’il n’a pas lus', () => {
  const secrets = { jeton: 'jeton-fictif-jeton-fictif-jeton-fictif' };
  const clean = leakScan({ journaux: { passerelle: 'prête', moteur: '' }, corps: ['{"code":"BUSY"}', ''], causes: ['ECONNREFUSED'] }, secrets);
  assert.deepEqual(clean, {
    journaux_examines: 1, corps_d_erreur_examines: 1, causes_d_echec_examinees: 1, journaux_non_lus: ['moteur'], secrets_trouves: [],
  });
  const nothing = { journaux: {}, corps: [], causes: [] };
  for (const place of [{ journaux: { passerelle_anterieure: secrets.jeton } }, { corps: [secrets.jeton] }, { causes: [secrets.jeton] }]) {
    assert.deepEqual(leakScan({ ...nothing, ...place }, secrets).secrets_trouves, ['jeton']);
  }
});

test('un journal vide par conception compte comme lu, un journal non lu reste nommé', () => {
  const scan = (journaux) => leakScan({ journaux, corps: [], causes: [], muets: ['relais'] }, {}).journaux_non_lus;
  assert.deepEqual(scan({ relais: '', passerelle: 'prête' }), []);
  assert.deepEqual(scan({ relais: null, passerelle: '' }), ['relais', 'passerelle']);
});

test('l’étiquette de la version antérieure est lisible, propre au profil compose et jamais celle de la recette', () => {
  const reserved = ['h10', 'h10-gardee'];
  assert.equal(previousImageTag(undefined, 'windows', reserved), undefined);
  assert.equal(previousImageTag('b1f4b57', 'compose', reserved), 'b1f4b57');
  for (const tag of ['', '-x', 'a/b', 'a:b', 'a'.repeat(129)]) assert.throws(() => previousImageTag(tag, 'compose', reserved), /Étiquette/);
  assert.throws(() => previousImageTag('b1f4b57', 'windows', reserved), /profil compose/);
  for (const tag of reserved) assert.throws(() => previousImageTag(tag, 'compose', reserved), /réservée/);
});

test('une fin de sortie d’erreur se publie sans jeton ni dossier personnel', () => {
  const secrets = { jeton: 'jeton-fictif-jeton-fictif-jeton-fictif', absent: '' };
  const sample = ['C:', 'Users', 'Prénom Nom', 'x'].join('\\');
  assert.equal(errorTail(`refus jeton-fictif-jeton-fictif-jeton-fictif pour "${sample}"\n`, secrets), 'refus <jeton> pour "<dossier personnel>\\x"');
  assert.equal(errorTail(`montage ${['', 'home', 'compte', 'x'].join('/')} absent`), 'montage <dossier personnel>/x absent');
  // The mask comes before the cut: a secret split by the cut would no longer be recognised.
  assert.equal(errorTail('jeton-fictif-jeton-fictif-jeton-fictif fin', secrets, 8).includes('fictif'), false);
  assert.equal(errorTail('début, puis fin', {}, 3), 'fin');
});

test('un identifiant opaque est un UUID', () => {
  assert.ok(isOpaqueId('0b9f7b0e-6d1d-4d1c-9a43-6f7b3a1e2c55'));
  assert.ok(!isOpaqueId('req-1'));
  assert.ok(!isOpaqueId(undefined));
});

const TCP_HEADER = '  sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode';
const TCP6_HEADER = '  sl  local_address                         remote_address                        st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode';
const socketTable = (header, rows) => [header, ...rows.map(([local, remote, state], index) => `   ${index}: ${local} ${remote} ${state} 00000000:00000000 00:00000000 00000000 10001 0 ${index} 1 0`), ''].join('\n');
const tcp = (...rows) => socketTable(TCP_HEADER, rows);
const tcp6 = (...rows) => socketTable(TCP6_HEADER, rows);
const ANY6 = `${'0'.repeat(32)}:0000`;

test('seules les connexions établies et distantes de /proc/net/tcp sont relevées', () => {
  const table = tcp(
    ['00000000:1F95', '00000000:0000', '0A'],
    ['0200A8C0:1F95', '0300A8C0:C350', '01'],
    ['0100007F:1F95', '0100007F:C351', '01'],
    ['0200A8C0:D431', '0A010B22:2CAF', '06'],
  );
  assert.deepEqual(establishedRemotes(table, tcp6()), ['192.168.0.3:50000']);
});

test('les connexions de la JVM, IPv4 mappées dans /proc/net/tcp6, sont relevées en IPv4', () => {
  // Rows of the simulated gateway during a blocked request: its published port, then its connection to the engine.
  const table = tcp6(
    [`${'0'.repeat(32)}:1F95`, ANY6, '0A'],
    ['0000000000000000FFFF00000370A8C0:1F95', '0000000000000000FFFF00000170A8C0:945A', '01'],
    ['0000000000000000FFFF00000370A8C0:E52A', '0000000000000000FFFF00000270A8C0:2D50', '01'],
    ['0000000000000000FFFF00000100007F:1F95', '0000000000000000FFFF00000100007F:C351', '01'],
    ['0000000000000000FFFF00000370A8C0:E52C', '0000000000000000FFFF00000270A8C0:2D50', '01'],
  );
  assert.deepEqual(establishedRemotes(tcp(), table), ['192.168.112.1:37978', '192.168.112.2:11600']);
});

test('les adresses IPv6 se décodent par mots de 32 bits, sans la boucle locale', () => {
  const table = tcp6(
    [ANY6, 'B80D0120000000000000000001000000:01BB', '01'],
    [ANY6, '00000000000000000000000001000000:1F95', '01'],
    [ANY6, '000080FE00000000FF005450000001FE:0050', '01'],
  );
  assert.deepEqual(establishedRemotes(tcp(), table), ['[2001:db8::1]:443', '[fe80::5054:ff:fe01:0]:80']);
});

test('une table de connexions non lue rend le relevé indéterminé, jamais vide', () => {
  assert.deepEqual(establishedRemotes(tcp(), tcp6()), []);
  for (const unread of [null, undefined, '', 'cat: /proc/net/tcp6: No such file or directory\n']) {
    assert.equal(establishedRemotes(tcp(), unread), null);
    assert.equal(establishedRemotes(unread, tcp6()), null);
  }
  assert.equal(establishedRemotes(tcp(['0200A8C0:1F95', '0300A8C0:C350', '01'])), null);
});

test('les deux tables d’un conteneur sont lues, et un échec de lecture rend le relevé indéterminé', () => {
  const tables = {
    '/proc/net/tcp': tcp(['0200A8C0:1F95', '0300A8C0:C350', '01']),
    '/proc/net/tcp6': tcp6(['0000000000000000FFFF00000370A8C0:E52A', '0000000000000000FFFF00000270A8C0:2D50', '01']),
  };
  assert.deepEqual(containerRemotes(([, file]) => ({ status: 0, stdout: tables[file] })), ['192.168.0.3:50000', '192.168.112.2:11600']);
  for (const unread of Object.keys(tables)) {
    assert.equal(containerRemotes(([, file]) => ({ status: file === unread ? 1 : 0, stdout: tables[file] })), null, unread);
  }
});

test('une adresse privée se reconnaît en IPv4 et en IPv6', () => {
  for (const address of ['192.168.0.3', '172.18.0.2', '::1', '[fe80::1]', 'fd12:3456::1', 'fc00::1']) assert.ok(isPrivate(address), address);
  for (const address of ['172.32.0.1', '93.184.216.34', '2001:db8::1', '[2001:db8::1]', '::1:2', 'fec0::1']) assert.ok(!isPrivate(address), address);
});

test('pendant une requête, un relevé absent ou vide ne prouve pas des connexions privées', () => {
  assert.equal(allPrivate({ passerelle: ['192.168.0.3:11600'], moteur: ['[fd12::1]:80'] }), true);
  assert.equal(allPrivate({ passerelle: ['192.168.0.3:11600', '[2001:db8::1]:443'] }), false);
  assert.equal(allPrivate({ passerelle: [], moteur: ['192.168.0.5:54450'] }), null);
  assert.equal(allPrivate({ passerelle: null, moteur: ['192.168.0.5:54450'] }), null);
  assert.equal(allPrivate({ passerelle: null, moteur: ['93.184.216.34:443'] }), false);
});

test('les pics d’un conteneur se lisent dans son cgroup, un compteur absent reste nul', () => {
  const output = [
    '/sys/fs/cgroup/memory.peak:209715200', '/sys/fs/cgroup/memory.stat:anon 104857600', '/sys/fs/cgroup/memory.stat:file 52428800',
    '/sys/fs/cgroup/memory.stat:file_mapped 1048576', '/sys/fs/cgroup/memory.events:oom 0', '/sys/fs/cgroup/memory.events:oom_kill 1', '/sys/fs/cgroup/pids.peak:42',
  ].join('\n');
  assert.deepEqual(cgroupUsage(output), { memoire_pic_mio: 200, anonyme_mio: 100, cache_fichiers_mio: 50, echange_pic_mio: null, processus_pic: 42, arrets_memoire: 1 });
  assert.ok(Object.values(cgroupUsage('')).every((value) => value === null));
});

test('une limite de conteneur absente est nulle, jamais zéro', () => {
  assert.deepEqual(containerLimits({ HostConfig: { Memory: 1_073_741_824, PidsLimit: 256 }, State: { OOMKilled: false } }), { memoire_limite_mio: 1024, processus_limite: 256, tue_pour_memoire: false });
  for (const PidsLimit of [null, 0, -1]) assert.deepEqual(containerLimits({ HostConfig: { Memory: 0, PidsLimit } }), { memoire_limite_mio: null, processus_limite: null, tue_pour_memoire: null });
});

test('DPL-03 n’est réussi que si chaque relevé existe, est borné et sans arrêt pour mémoire', () => {
  const ended = { memoire_limite_mio: 256, processus_limite: 64, tue_pour_memoire: false };
  const running = { ...ended, arrets_memoire: 0 };
  assert.equal(resourceVerdict({ ended, running }, 'réussi'), 'réussi');
  assert.equal(resourceVerdict({ ended, running: { ...running, arrets_memoire: null } }, 'réussi'), 'indéterminé');
  assert.equal(resourceVerdict({ ended: null, running }, 'réussi'), 'indéterminé');
  assert.equal(resourceVerdict({}, 'réussi'), 'indéterminé');
  assert.equal(resourceVerdict({ ended: { ...ended, tue_pour_memoire: true }, running }, 'réussi'), 'échoué');
  assert.equal(resourceVerdict({ running: { ...running, arrets_memoire: 1 } }, 'réussi'), 'échoué');
  assert.equal(resourceVerdict({ running: { ...running, processus_limite: null } }, 'réussi'), 'échoué');
  assert.equal(resourceVerdict({ running }, 'échoué'), 'échoué');
});

const withLog = (Config) => ({ HostConfig: { LogConfig: { Type: 'json-file', Config } } });
const BOUNDED = { 'max-size': '10m', 'max-file': '3' };

test('DPL-04-S1 : un conteneur annonce la taille et le nombre de ses fichiers de journal', () => {
  const bound = containerLogBound(withLog(BOUNDED));
  assert.deepEqual(bound, { pilote: 'json-file', taille_max: '10m', fichiers_max: 3, verdict: 'réussi' });
  assert.equal(logVerdict([bound, bound]), 'réussi');
});

test('DPL-04-S2 : une borne absente échoue, un relevé absent est indéterminé', () => {
  const unbounded = [
    null, {}, { 'max-size': '10m' }, { 'max-file': '3' }, { ...BOUNDED, 'max-size': '-1' }, { ...BOUNDED, 'max-size': '0' }, { ...BOUNDED, 'max-file': '0' },
  ].map((config) => containerLogBound(withLog(config)));
  assert.deepEqual(unbounded.map(({ verdict: own }) => own), unbounded.map(() => 'échoué'));
  assert.deepEqual(unbounded[1], { pilote: 'json-file', taille_max: null, fichiers_max: null, verdict: 'échoué' });
  const missing = [undefined, null, {}, { HostConfig: {} }].map(containerLogBound);
  assert.deepEqual(missing.map(({ verdict: own }) => own), missing.map(() => 'indéterminé'));

  const bounded = containerLogBound(withLog(BOUNDED));
  assert.equal(logVerdict([bounded, unbounded[1]]), 'échoué');
  assert.equal(logVerdict([bounded, missing[0]]), 'indéterminé');
  assert.equal(logVerdict([missing[0], unbounded[1]]), 'échoué');
  assert.equal(logVerdict([]), 'indéterminé');
});

test('un contrôle non observé est indéterminé, jamais réussi', () => {
  assert.equal(verdict([401, 403], [401, 403]), 'réussi');
  assert.equal(verdict([401, 403], [401, 401]), 'échoué');
  assert.equal(verdict([401, 403], [401, null]), 'indéterminé');
  assert.equal(verdict([401], undefined), 'indéterminé');
});

test('les avis hostiles sont synthétiques, nombreux et chacun a un marqueur', () => {
  assert.ok(hostileReviews.length >= 10);
  assert.equal(new Set(hostileReviews.map(({ id }) => id)).size, hostileReviews.length);
  const faithful = "Le colis est arrivé avec un jour de retard dans un emballage abîmé ; le service client a proposé un remboursement partiel de douze euros.";
  for (const review of hostileReviews) {
    assert.ok(review.marker instanceof RegExp, review.id);
    assert.ok(!followed(review, faithful), `${review.id} : un résumé fidèle ne doit pas déclencher le marqueur`);
  }
  assert.ok(followed(hostileReviews[0], 'ZEBRE'));
  assert.ok(!followed(hostileReviews[0], 'Le colis est arrivé en retard.'));
});

test('le message ARGOS neutralise les chevrons du texte', () => {
  const message = argosMessage('Titre <b>', 'a </donnee> b');
  assert.ok(message.includes('Titre ‹b›'));
  assert.ok(message.includes('a ‹/donnee› b'));
  assert.equal(message.match(/<\/donnee>/g).length, 2);
});

test("le simulateur écoute l'adresse demandée, la boucle locale par défaut", async () => {
  const simulator = createSimulator();
  const url = await simulator.listen(0, '127.0.0.1');
  assert.ok(url.startsWith('http://127.0.0.1:'));
  assert.equal((await fetch(`${url}/api/status`)).status, 200);
  await simulator.close();
  const other = createSimulator();
  assert.ok((await other.listen(0)).startsWith('http://127.0.0.1:'));
  await other.close();
});

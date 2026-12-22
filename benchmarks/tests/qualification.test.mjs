import assert from 'node:assert/strict';
import { test } from 'node:test';
import { aiCallRows, argosMessage, cgroupUsage, containerLimits, countEngineCalls, engineRequests, establishedRemotes, followed, hostileReviews, isOpaqueId, isPrivate, leakedSecrets, resourceVerdict, verdict } from '../src/qualification.mjs';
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

test('un identifiant opaque est un UUID', () => {
  assert.ok(isOpaqueId('0b9f7b0e-6d1d-4d1c-9a43-6f7b3a1e2c55'));
  assert.ok(!isOpaqueId('req-1'));
  assert.ok(!isOpaqueId(undefined));
});

test('seules les connexions établies et distantes de /proc/net/tcp sont relevées', () => {
  const table = [
    '  sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode',
    '   0: 00000000:1F95 00000000:0000 0A 00000000:00000000 00:00000000 00000000 10001 0 1 1 0',
    '   1: 0200A8C0:1F95 0300A8C0:C350 01 00000000:00000000 00:00000000 00000000 10001 0 2 1 0',
    '   2: 0100007F:1F95 0100007F:C351 01 00000000:00000000 00:00000000 00000000 10001 0 3 1 0',
    '   3: 0200A8C0:D431 0A010B22:2CAF 06 00000000:00000000 00:00000000 00000000 10001 0 4 1 0',
  ].join('\n');
  assert.deepEqual(establishedRemotes(table), ['192.168.0.3:50000']);
  assert.ok(isPrivate('192.168.0.3'));
  assert.ok(isPrivate('172.18.0.2'));
  assert.ok(!isPrivate('172.32.0.1'));
  assert.ok(!isPrivate('93.184.216.34'));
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

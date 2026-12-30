// The relay of the Compose profile (ARCH-016): fixed destinations, bytes carried both ways, nothing kept nor written.
import assert from 'node:assert/strict';
import { connect, createServer } from 'node:net';
import { test } from 'node:test';
import { createRelay, routesOf } from '../../prototypes/quarkus-gateway/deploiement/relais.mjs';

const listen = (server) => new Promise((resolve) => { server.listen(0, '127.0.0.1', () => resolve(server.address().port)); });
const close = (server) => new Promise((resolve) => { server.close(resolve); });
const event = (emitter, name) => new Promise((resolve) => { emitter.once(name, resolve); });

test('les routes viennent des seuls arguments, par triplets', () => {
  assert.deepEqual(routesOf(['8085', 'heimdall', '8085']), [{ ecoute: 8085, hote: 'heimdall', port: 8085 }]);
  assert.equal(routesOf(['8086', 'heimdall-sim', '8085', '11600', 'simulateur', '11600']).length, 2);
  for (const invalid of [[], ['8085', 'heimdall'], ['0', 'heimdall', '8085'], ['8085', 'heimdall', '65536'], ['x', 'heimdall', '8085'], ['8085', 'a/b', '1']]) {
    assert.throws(() => routesOf(invalid), /Usage/, invalid.join(' '));
  }
});

test('le relais porte les octets dans les deux sens, au fil de l’eau, sans rien écrire', async (context) => {
  const written = context.mock.method(process.stdout, 'write');
  const destination = createServer((socket) => socket.on('data', (chunk) => socket.write(`écho:${chunk}`)));
  const relay = createRelay('127.0.0.1', await listen(destination));
  const client = connect(await listen(relay), '127.0.0.1');
  client.setEncoding('utf8');
  client.write('un');
  assert.equal(await event(client, 'data'), 'écho:un');
  // The second fragment comes on the same connection, before any end.
  client.write('deux');
  assert.equal(await event(client, 'data'), 'écho:deux');
  assert.equal(written.mock.calls.filter(({ arguments: [text] }) => String(text).includes('écho')).length, 0);
  client.destroy();
  await close(relay);
  await close(destination);
});

test('un client qui part ferme la connexion vers la destination', async () => {
  let gone;
  const left = new Promise((resolve) => { gone = resolve; });
  let closed = false;
  const destination = createServer((socket) => {
    socket.on('error', () => {}); socket.on('close', () => { closed = true; gone(); }); socket.resume(); socket.write('prêt');
  });
  const relay = createRelay('127.0.0.1', await listen(destination));
  const client = connect(await listen(relay), '127.0.0.1');
  await event(client, 'data');
  client.resetAndDestroy();
  await left;
  assert.equal(closed, true);
  await close(relay);
  await close(destination);
});

test('la fin de la réponse arrive entière au client avant la fermeture', async () => {
  const body = 'x'.repeat(2 * 1024 * 1024);
  const destination = createServer((socket) => { socket.on('error', () => {}); socket.end(body); });
  const relay = createRelay('127.0.0.1', await listen(destination));
  const client = connect(await listen(relay), '127.0.0.1');
  let received = 0;
  client.on('data', (chunk) => { received += chunk.length; });
  await event(client, 'end');
  assert.equal(received, body.length);
  await close(relay);
  await close(destination);
});

test('une destination absente ferme le client, et le relais sert le suivant', async () => {
  const gone = createServer();
  const port = await listen(gone);
  await close(gone);
  const relay = createRelay('127.0.0.1', port);
  const listening = await listen(relay);
  for (let attempt = 0; attempt < 2; attempt += 1) {
    const client = connect(listening, '127.0.0.1');
    client.on('error', () => {});
    await event(client, 'close');
    assert.equal(client.bytesRead, 0);
  }
  await close(relay);
});

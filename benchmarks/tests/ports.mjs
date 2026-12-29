import { createServer } from 'node:net';

/**
 * Below the ports that Linux (32768) and Windows (49152) give by themselves, to a server that asks for any port and to an
 * outgoing connection. A port just released among those can be the one the system gives to the call that checks it: the call
 * then reaches itself, and the port looks open.
 */
const FIRST_PORT = 20_000;
const BLOCK_SIZE = 64;
const BLOCKS = 199;

/** Server that holds a loopback port, or null for a port in use or refused by the system. */
const hold = (port) => new Promise((resolve) => {
  const server = createServer();
  server.once('error', () => resolve(null));
  server.listen(port, '127.0.0.1', () => resolve(server));
});

/**
 * Reserves a block of ports until this process ends: node --test runs each file in a process of its own, at the same time.
 * The first port of the block stays held, which tells the other processes that the block is taken.
 */
export async function reserveBlock(start = process.pid) {
  for (let offset = 0; offset < BLOCKS; offset += 1) {
    const first = FIRST_PORT + ((start + offset) % BLOCKS) * BLOCK_SIZE;
    const guard = await hold(first);
    if (guard) {
      guard.unref();
      return first;
    }
  }
  throw new Error('Aucun bloc de ports libre pour les tests');
}

let block;
let given = 0;

/** Free loopback port, given once, that no other test file listens on: it stays closed until the caller opens it. */
export async function reservedPort() {
  block ??= reserveBlock();
  const first = await block;
  while (given < BLOCK_SIZE - 1) {
    given += 1;
    const port = first + given;
    const probe = await hold(port);
    if (probe) {
      await new Promise((resolve) => { probe.close(resolve); });
      return port;
    }
  }
  throw new Error('Plus de port libre dans le bloc de ce fichier de test');
}

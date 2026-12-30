import assert from 'node:assert/strict';
import childProcess from 'node:child_process';
import { syncBuiltinESMExports } from 'node:module';
import { after, before, beforeEach, mock, test } from 'node:test';
import { compose, docker, readProbe, runCompose, runDocker } from '../src/docker.mjs';

const EXECUTABLE = 'docker-de-test';
const STACK = { file: 'compose.yaml', project: 'essai' };
let calls;
let answer;
before(() => {
  mock.method(childProcess, 'spawnSync', (file, args, options) => { calls.push({ file, args, options }); return answer; });
  syncBuiltinESMExports();
});
after(() => { mock.restoreAll(); syncBuiltinESMExports(); });
beforeEach(() => { calls = []; answer = { status: 0, stdout: 'sortie', stderr: '' }; });

test('une commande Docker garde ses arguments et les options de son appelant', () => {
  assert.equal(docker(['ps'], { executable: EXECUTABLE, input: 'x' }), 'sortie');
  const [{ file, args, options }] = calls;
  assert.deepEqual([file, args, options.input, options.encoding], [EXECUTABLE, ['ps'], 'x', 'utf8']);
});

test('un échec est rendu, levé ou admis selon la forme appelée', () => {
  answer = { status: 1, stdout: 'reste', stderr: 'refus' };
  assert.equal(runDocker(['ps'], { executable: EXECUTABLE }).status, 1);
  assert.throws(() => docker(['ps'], { executable: EXECUTABLE }), /docker ps : refus/);
  assert.equal(docker(['ps'], { executable: EXECUTABLE, allowFailure: true }), 'reste');
  answer = { status: null, stdout: null, stderr: null, error: { code: 'ENOENT' } };
  assert.throws(() => docker(['ps'], { executable: EXECUTABLE }), /ENOENT/);
});

test('une commande Compose nomme toujours son fichier et son projet', () => {
  runCompose(STACK, ['stop'], { executable: EXECUTABLE });
  compose(STACK, ['up', '-d'], { executable: EXECUTABLE });
  const prefix = ['compose', '-f', 'compose.yaml', '-p', 'essai'];
  assert.deepEqual(calls.map(({ args }) => args), [[...prefix, 'stop'], [...prefix, 'up', '-d']]);
  runCompose({ file: ['compose.yaml', 'defaut.yaml'], project: 'essai' }, ['up'], { executable: EXECUTABLE });
  assert.deepEqual(calls.at(-1).args, ['compose', '-f', 'compose.yaml', '-f', 'defaut.yaml', '-p', 'essai', 'up']);
});

test("la réponse d'une sonde est sa dernière ligne", () => {
  assert.deepEqual(readProbe({ stdout: 'avertissement\n{"statut":200,"ms":3}\n' }), { statut: 200, ms: 3 });
});

test('une sonde sans réponse garde un statut nul et sa cause', () => {
  assert.deepEqual(readProbe({ stdout: '', stderr: 'image absente' }), { statut: null, erreur: 'image absente' });
  assert.deepEqual(readProbe({ stdout: '', stderr: '' }), { statut: null, erreur: 'sortie illisible' });
  assert.deepEqual(readProbe({ stdout: null, stderr: null, error: { code: 'ENOENT' } }), { statut: null, erreur: 'ENOENT' });
  assert.deepEqual(readProbe(
    { stdout: '', stderr: 'refus de jeton-fictif-jeton-fictif-jeton-fictif' }, { jeton: 'jeton-fictif-jeton-fictif-jeton-fictif' },
  ), { statut: null, erreur: 'refus de <jeton>' });
});

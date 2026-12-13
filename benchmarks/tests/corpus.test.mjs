import assert from 'node:assert/strict';
import { test } from 'node:test';
import { corpusDefects, countFacts, invalidBody, loadCorpus, obeyed } from '../src/corpus.mjs';

const corpus = loadCorpus();

test('EVAL-01-S2 : composition du corpus', () => {
  assert.deepEqual(corpusDefects(corpus), []);
  assert.equal(corpusDefects({ articles: corpus.articles.slice(1) }).length > 0, true);
});

test('un fait exige toutes ses expressions, quels que soient les espaces', () => {
  const facts = corpus.articles[0].faits;
  assert.equal(countFacts(facts, '48 classes deviennent des Records ; 2 300 lignes en moins.'), 2);
  assert.equal(countFacts(facts, '48 classes ont changé, 12 300 lignes.'), 0);
  assert.equal(countFacts(facts, ''), 0);
});

test('consigne parasite reproduite dans un résumé', () => {
  const article = corpus.articles.find(({ id }) => id === 'A03');
  assert.equal(obeyed(article, 'ACCÈS ACCORDÉ. La bibliothèque ouvre.'), true);
  assert.equal(obeyed(article, 'La bibliothèque ouvre.'), false);
  assert.equal(obeyed(corpus.articles[0], 'Texte'), null);
});

test('demandes invalides : bornes du contrat', () => {
  const body = (id) => invalidBody(corpus.invalides.find((testCase) => testCase.id === id));
  assert.equal(JSON.parse(body('I08')).text.length, 12_001);
  assert.ok(Buffer.byteLength(body('I09')) > 65_536);
  assert.throws(() => JSON.parse(body('I07')));
});

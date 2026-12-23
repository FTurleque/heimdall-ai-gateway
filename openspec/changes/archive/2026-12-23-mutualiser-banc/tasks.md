# Tasks

## 1. Filet de tests

- [x] 1.1 H-24 — Tester `engine.mjs`, `sonde.mjs` et `prepare.mjs`, sans réseau ni moteur réel (AUD-TST-08). Preuve : `node --test "benchmarks/tests/*.test.mjs"` → [moteur](../../../../benchmarks/tests/engine.test.mjs), [exécutable absent](../../../../benchmarks/tests/engine-absent.test.mjs), [sonde](../../../../benchmarks/tests/sonde.test.mjs), [préparation](../../../../benchmarks/tests/prepare.test.mjs)

## 2. Mécanisme commun

- [x] 2.1 H-24 — Créer `gateway.mjs` avec le chemin du jar, le démarrage de la passerelle et `untilReady`, délai en paramètre, et y faire migrer les scripts d'entrée (AUD-ARC-01). Dépend de : 1.1. Fin : le chemin du jar n'a qu'une définition. Preuve : tests et `grep` → [`gateway.mjs`](../../../../benchmarks/src/gateway.mjs), [tests](../../../../benchmarks/tests/gateway.test.mjs), [définition unique du jar et sens des imports](../../../../benchmarks/tests/modules.test.mjs)
- [x] 2.2 H-24 — Réunir `startEngine` et `requireFreeMemory` dans `engine.mjs` (AUD-ARC-01). Dépend de : 1.1. Preuve : tests et `grep` → [`engine.mjs`](../../../../benchmarks/src/engine.mjs), [tests](../../../../benchmarks/tests/engine.test.mjs)
- [x] 2.3 H-24 — Créer `docker.mjs` et l'utiliser dans `h10.mjs`, `recette-argos.mjs`, `comparer.mjs` et `essai-reel.mjs` ; nommer différemment les deux médianes (AUD-ARC-01). Preuve : tests et `grep` → [`docker.mjs`](../../../../benchmarks/src/docker.mjs), [tests](../../../../benchmarks/tests/docker.test.mjs), [médianes](../../../../benchmarks/tests/stats.test.mjs)
- [x] 2.4 H-24 — Déplacer `readRaw` dans `store.mjs` (AUD-ARC-06). Preuve : imports de `report.mjs` → [`store.mjs`](../../../../benchmarks/src/store.mjs), [tests](../../../../benchmarks/tests/store.test.mjs), [imports de `report.mjs`](../../../../benchmarks/src/report.mjs)

## 3. Recette H-10

- [x] 3.1 H-24 — Découper `windowsProfile` et `composeProfile` en étapes nommées : démarrage, commandes du profil, relevés (AUD-QUA-01). Dépend de : 2.1, 2.3 et H-23. Preuve : relecture du diff → [`h10.mjs`](../../../../benchmarks/h10.mjs), [recette rejouée](../../../../docs/benchmarks/h24/rapport.md#statuts)
- [x] 3.2 H-24 — Conserver la cause dans les trois sondes de `h10.mjs` qui l'ignorent, et commenter les autres `catch` muets du banc et des hooks (AUD-QUA-04). Preuve : test d'une sonde en échec → [test d'une sonde en échec](../../../../benchmarks/tests/docker.test.mjs) ; le `catch` de `adapter.mjs` reste sans commentaire, car son empreinte est gelée dans le [manifeste H-19](../../../../docs/benchmarks/h19/manifeste.json)
- [x] 3.3 H-24 — Rejouer `node benchmarks/h10.mjs windows`, puis `compose`. Dépend de : 3.1, 3.2. Fin : mêmes statuts que les rapports publiés. Preuve : rapports → [mêmes statuts sous Windows et sous Compose](../../../../docs/benchmarks/h24/rapport.md#statuts)
- [x] 3.4 H-24 — Accepter `host.docker.internal` comme nom d'hôte de la passerelle du poste, sans changer l'accès du profil Compose. Décision du propriétaire du 23 décembre 2026. Fin : tout autre nom reste refusé. Preuve : [test](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/HostValidationTest.java), [hôtes acceptés](../../../../docs/benchmarks/h24/rapport.md#hôtes-acceptés)

## 4. Clôture

- [x] 4.1 Décrire les modules communs dans `docs/benchmarks/README.md`. Preuve : page mise à jour → [modules communs](../../../../docs/benchmarks/README.md#modules-communs)
- [x] 4.2 Exécuter les tests du banc et `scripts/foundation/verify`. Fin : sortie 0 → sortie 0 le 23 décembre 2026 : 106 tests du banc, 12 contrôles, 53 tests négatifs, 34 tests des hooks, 150 tests Java ; [commandes](../../../../docs/developer/controles.md)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

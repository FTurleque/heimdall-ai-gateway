# Tasks

## 1. Filet de tests

- [ ] 1.1 H-24 — Tester `engine.mjs`, `sonde.mjs` et `prepare.mjs`, sans réseau ni moteur réel (AUD-TST-08). Preuve : `node --test "benchmarks/tests/*.test.mjs"`

## 2. Mécanisme commun

- [ ] 2.1 H-24 — Créer `gateway.mjs` avec le chemin du jar, le démarrage de la passerelle et `untilReady`, délai en paramètre, et y faire migrer les scripts d'entrée (AUD-ARC-01). Dépend de : 1.1. Fin : le chemin du jar n'a qu'une définition. Preuve : tests et `grep`
- [ ] 2.2 H-24 — Réunir `startEngine` et `requireFreeMemory` dans `engine.mjs` (AUD-ARC-01). Dépend de : 1.1. Preuve : tests et `grep`
- [ ] 2.3 H-24 — Créer `docker.mjs` et l'utiliser dans `h10.mjs`, `recette-argos.mjs`, `comparer.mjs` et `essai-reel.mjs` ; nommer différemment les deux médianes (AUD-ARC-01). Preuve : tests et `grep`
- [ ] 2.4 H-24 — Déplacer `readRaw` dans `store.mjs` (AUD-ARC-06). Preuve : imports de `report.mjs`

## 3. Recette H-10

- [ ] 3.1 H-24 — Découper `windowsProfile` et `composeProfile` en étapes nommées : démarrage, commandes du profil, relevés (AUD-QUA-01). Dépend de : 2.1, 2.3 et H-23. Preuve : relecture du diff
- [ ] 3.2 H-24 — Conserver la cause dans les trois sondes de `h10.mjs` qui l'ignorent, et commenter les autres `catch` muets du banc et des hooks (AUD-QUA-04). Preuve : test d'une sonde en échec
- [ ] 3.3 H-24 — Rejouer `node benchmarks/h10.mjs windows`, puis `compose`. Dépend de : 3.1, 3.2. Fin : mêmes statuts que les rapports publiés. Preuve : rapports

## 4. Clôture

- [ ] 4.1 Décrire les modules communs dans `docs/benchmarks/README.md`. Preuve : page mise à jour
- [ ] 4.2 Exécuter les tests du banc et `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

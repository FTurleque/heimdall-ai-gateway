---
name: heimdall-correction-bug
description: Procédure de correction d'un bug de HEIMDALL — reproduire par un test, trouver la cause racine, corriger au plus petit, prouver la non-régression, mesurer l'impact sur contrat, politique locale et documentation. À utiliser pour un test rouge, une panne, un écart de contrat, une réponse 4xx/5xx inattendue ou un faux résultat du banc.
---

# Correction d'un bug

## 1. Cadrer

Symptôme observé (sortie, code HTTP, test), environnement (profil Windows ou Compose, JDK, Node), dernier état connu sain (`git log`, CI). Une donnée manquante est « non déterminée » : la chercher avant de supposer.

## 2. Reproduire

| Nature | Où écrire le test |
| --- | --- |
| Comportement de la passerelle | `prototypes/quarkus-gateway/src/test/` (JUnit ; ArchUnit pour une frontière) |
| Politique, admission, refus | idem, avec le test du refus ; PIT cible ces classes |
| Banc, calculs de mesure | `benchmarks/tests/*.test.mjs` |
| Scripts de fondation, contrôle de documentation | `scripts/foundation/tests/` |
| Hook ou garde-fou des assistants | `.claude/hooks/tests/` |

Le test doit échouer pour la raison observée avant tout changement du code de production.

## 3. Cause racine

Remonter au composant, à l'exigence OpenSpec (scénarios T01–T10 de `docs/etude/validation.md` quand ils s'appliquent) et à l'ADR concerné. Classer : défaut du code, du contrat (`docs/api/heimdall.yaml`), du test, de la mesure, de la configuration.

## 4. Corriger

Le plus petit changement qui rend le test vert. Pas de refactoring opportuniste. Un correctif qui modifie le comportement exigé passe d'abord par OpenSpec ; un arbitrage structurant devient un ADR `Proposé` (décision du propriétaire).

## 5. Prouver

Test de reproduction vert, contrôles de la portée verts (skill `heimdall-verification`), cas voisins testés (valeurs limites, erreur amont, annulation, expiration). Pour la sécurité : aucune fuite dans les sorties, aucune destination hors boucle locale, entrée non fiable toujours bornée.

## 6. Documenter

Mettre à jour ce que le défaut rendait faux : exigence ou scénario, arc42 (chapitre 6 ou 8), `STATUS.md` si un état publié change, registre des risques si une mesure confirme ou écarte un risque. Le message de commit dit le défaut et la cause : `fix(portée): corriger <défaut>`.

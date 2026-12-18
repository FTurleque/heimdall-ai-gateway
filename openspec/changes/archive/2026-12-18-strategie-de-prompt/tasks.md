# Tasks

## 1. Décision

- [x] 1.1 H-20 — Faire accepter ARCH-005 par le propriétaire. Fin : statut accepté. Preuve : [index des décisions](../../../../docs/architecture/arc42/09-decisions.md)
- [x] 1.2 H-20 — Publier `prompt_strategy` dans le contrat des manifestes de Watchtower (décision 0009 de Watchtower). Fin : manifeste d'Alfred déclaré `EMBEDDED`. Preuve : [`manifests/alfred/0.1.1.yaml`](https://github.com/FTurleque/jarvis-watchtower/blob/c36ff96/manifests/alfred/0.1.1.yaml), branche `phase1/alfred-0.1.0` de Watchtower

## 2. Non-régression

- [x] 2.1 H-20 — Enregistrer le corps de référence du résumé avant tout changement (PRS-06). Dépend de : fin de H-10. Preuve : `SummaryReferenceTest` et `prototypes/quarkus-gateway/src/test/resources/reference/`, enregistrés sur le code de `main` (`210046f`)
- [x] 2.2 H-20 — Écrire les tests de PRS-01 à PRS-05 et PRS-07 sur faux moteur, d'abord en échec. Dépend de : 2.1. Preuve : [`ManifestReaderTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestReaderTest.java), [`PromptStrategyTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/PromptStrategyTest.java), [`PromptStrategyContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/PromptStrategyContractTest.java), [`EmbeddedProfileContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbeddedProfileContractTest.java), écrits avant le code ; la compilation échouait avant la réalisation

## 3. Réalisation

- [x] 3.1 H-20 — Appliquer la stratégie dans `domain` et `ollama` (PRS-01 à PRS-05, PRS-07). Dépend de : 2.2. Fin : tous les tests passent, ArchUnit compris. Preuve : [job Prototype de la CI](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/50251115267/job/154986444636), PR 32
- [x] 3.2 H-20 — Vérifier sur moteur réel le remplacement du `SYSTEM` par un message `system`. Fin : hypothèse confirmée ou infirmée dans `docs/benchmarks/`. Preuve : [rapport H-20](../../../../docs/benchmarks/h20/rapport.md), hypothèse confirmée

## 4. Clôture

- [x] 4.1 Mettre à jour `docs/project/TRACEABILITY.md` ; chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md)
- [x] 4.2 Reporter les informations durables du design dans la page indiquée par `## Purpose`. Preuve : [arc42 §8.2](../../../../docs/architecture/arc42/08-concepts-transverses.md)
- [x] 4.3 Exécuter `scripts/foundation/verify` ; sortie 0. Preuve : [job Contrôles de `main` après la fusion de la PR 32](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/50253888993), fondations Windows et Linux

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

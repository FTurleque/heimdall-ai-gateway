# Tasks

## 1. État du projet

- [x] 1.1 H-52 — Dire l'état présent de chaque tâche dans `docs/project/STATUS.md` et `docs/etude/backlog.md`, ajouter la ligne H-31, corriger H-43, et scinder l'introduction de `docs/project/TRACEABILITY.md` en une ligne par capacité (AUD-DOC-21). Fin : « livraison par la campagne » n'apparaît plus ; chaque tâche livrée porte sa PR, sauf celles de la campagne en cours, dites réalisées et liées à leur archive, car leur PR n'est pas ouverte. Preuve : recherche dans les trois pages, `verify --only=links,traceability`. Constaté le 29 décembre 2026 : « livraison par la campagne » absent des trois pages ; pull requests relevées par `gh pr list` ; `verify --only=links,traceability` conforme
- [x] 1.2 H-52 — Relever, datés, les chiffres de la dernière exécution de `controles.yml` sur `main` et la version d'OpenSpec épinglée (AUD-DOC-29). Preuve : lien vers l'exécution, `tools/foundation/package.json`. Constaté le 29 décembre 2026 : [exécution du 27 décembre 2026](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/52187824559), commit `b1f4b57` ; OpenSpec 2.4.2
- [x] 1.3 H-52 — Aligner les tâches préalables de `openspec/changes/qualification-minos/` et `openspec/changes/qualification-jarvis/` : constats faits cochés avec leur preuve, seule la décision sur DATA-001 restant au propriétaire. Preuve : `verify --only=changes`. Constaté le 29 décembre 2026 : tâche 1.1 cochée dans les deux changements ; seul DATA-001 reste au propriétaire dans leur tâche 1.3 ; `verify --only=changes` conforme

## 2. Pages d'entrée et arc42

- [x] 2.1 H-52 — Présenter les opérations livrées, les compteurs et le client dans `README.md`, `docs/ROADMAP.md` et arc42 01 (AUD-DOC-23). Fin : chaque page renvoie à l'état du projet au lieu de le recopier. Preuve : relecture. Constaté le 29 décembre 2026 : relecture de l'auteur contre le contrat et le code ; relecture indépendante en 4.1
- [x] 2.2 H-52 — Corriger les passages d'arc42 03, 04, 05, 07, 08 et de `docs/etude/integration.md` (AUD-DOC-24, AUD-DOC-25). Dépend de : H-48, H-49, H-50. Fin : les trois opérations, l'ordre 401, 403 puis 503 et le quota commun sont dits partout ; version et date des en-têtes incrémentées. Preuve : `verify --only=links,mermaid` et relecture. Constaté le 29 décembre 2026 : `verify --only=links,mermaid` conforme ; relecture de l'auteur contre `EmbedUseCase`, `EngineModels` et `Admitter`
- [x] 2.3 H-52 — Corriger signatures, vue d'usage et liens d'archive de `docs/architecture/diagrams/` (AUD-DOC-26). Dépend de : H-50. Fin : chaque méthode citée existe dans le code. Preuve : recherche dans `prototypes/quarkus-gateway/src/main/java/`. Constaté le 29 décembre 2026 : noms et paramètres de chaque méthode des `classDiagram` comparés aux sources Java, aucun écart restant
- [x] 2.4 H-52 — Corriger la licence dans arc42 02 et `docs/etude/comparatif.md`, PIT dans `docs/etude/validation.md`, et le statut de DATA-001 dans les scénarios et le registre (AUD-DOC-27, AUD-DOC-31). Fin : DATA-001 est dit proposé à chaque citation hors de `docs/architecture/adr/`, qui ne change pas. Preuve : recherche dans `docs/`. Constaté le 29 décembre 2026 : chaque page qui cite DATA-001 le dit proposé, `docs/project/TRACEABILITY.md` par une note en tête ; arc42 02 donnait déjà la licence, sans changement

## 3. Contrat

- [x] 3.1 H-52 — Déclarer `Server-Timing` et la réponse 500 dans `docs/api/heimdall.yaml`, et corriger son titre (AUD-DOC-30). Parties : Réception HTTP. Fin : un test lit l'en-tête et le corps d'une erreur imprévue ; version du contrat selon `docs/developer/versions.md`, la même dans les deux `pom.xml` (ARCH-012). Preuve : test de contrat, `verify --only=openapi,versions`. Constaté le 29 décembre 2026 : `PublishedAnswersContractTest` et `UnexpectedErrorContractTest`, écrits avant le contrat ; corps relevé aussi sur le paquet lancé en mode normal, où `stack` est vide ; version 0.10.0 dans les trois fichiers ; `verify --only=openapi,versions` conforme

## 4. Clôture

- [x] 4.1 H-52 — Faire relire chaque page modifiée sans transmettre la conclusion de l'auteur. Preuve : écarts corrigés ou consignés. Constaté le 29 décembre 2026 : deux relectures indépendantes, `heimdall-relecteur` (contrat, code, arc42, `docs/etude/integration.md`) et `heimdall-auditeur` (projet, étude, bilan) ; aucun écart bloquant, treize écarts corrigés. Limite : les deux relecteurs avaient reçu le compte rendu de l'auteur, signalé non vérifié, et l'ont recoupé à la source
- [x] 4.2 H-52 — Publier dans `docs/project/STATUS.md` le bilan des 48 constats, ceux des tableaux « Why » de H-45 à H-52 : soldé, levé ou ouvert, avec le changement qui le porte. Preuve : tableau avec liens. Constaté le 29 décembre 2026 : « Bilan des 48 constats de l'audit » de `docs/project/STATUS.md` : 38 soldés, 1 levé, 9 ouverts
- [x] 4.3 H-52 — Exécuter `scripts/foundation/verify` et, pour la tâche 3.1, `mvnw verify` avec un JDK 21. Fin : sortie 0. Constaté le 29 décembre 2026, sur le poste, JDK 21.0.13.1 : `verify` conforme ; 1 047 tests de la passerelle, 136 du client dont 6 sautés (`LiveGatewayTest`), aucun échec ; mutation non exécutée

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

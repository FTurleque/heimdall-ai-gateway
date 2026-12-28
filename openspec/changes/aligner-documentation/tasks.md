# Tasks

## 1. État du projet

- [ ] 1.1 H-52 — Dire l'état présent de chaque tâche dans `docs/project/STATUS.md` et `docs/etude/backlog.md`, ajouter la ligne H-31, corriger H-43, et scinder l'introduction de `docs/project/TRACEABILITY.md` en une ligne par capacité (AUD-DOC-21). Fin : « livraison par la campagne » n'apparaît plus ; chaque tâche livrée porte sa PR, sauf celles de la campagne en cours, dites réalisées et liées à leur archive, car leur PR n'est pas ouverte. Preuve : recherche dans les trois pages, `verify --only=links,traceability`
- [ ] 1.2 H-52 — Relever, datés, les chiffres de la dernière exécution de `controles.yml` sur `main` et la version d'OpenSpec épinglée (AUD-DOC-29). Preuve : lien vers l'exécution, `tools/foundation/package.json`
- [ ] 1.3 H-52 — Aligner les tâches préalables de `openspec/changes/qualification-minos/` et `openspec/changes/qualification-jarvis/` : constats faits cochés avec leur preuve, seule la décision sur DATA-001 restant au propriétaire. Preuve : `verify --only=changes`

## 2. Pages d'entrée et arc42

- [ ] 2.1 H-52 — Présenter les opérations livrées, les compteurs et le client dans `README.md`, `docs/ROADMAP.md` et arc42 01 (AUD-DOC-23). Fin : chaque page renvoie à l'état du projet au lieu de le recopier. Preuve : relecture
- [ ] 2.2 H-52 — Corriger les passages d'arc42 03, 04, 05, 07, 08 et de `docs/etude/integration.md` (AUD-DOC-24, AUD-DOC-25). Dépend de : H-48, H-49, H-50. Fin : les trois opérations, l'ordre 401, 403 puis 503 et le quota commun sont dits partout ; version et date des en-têtes incrémentées. Preuve : `verify --only=links,mermaid` et relecture
- [ ] 2.3 H-52 — Corriger signatures, vue d'usage et liens d'archive de `docs/architecture/diagrams/` (AUD-DOC-26). Dépend de : H-50. Fin : chaque méthode citée existe dans le code. Preuve : recherche dans `prototypes/quarkus-gateway/src/main/java/`
- [ ] 2.4 H-52 — Corriger la licence dans arc42 02 et `docs/etude/comparatif.md`, PIT dans `docs/etude/validation.md`, et le statut de DATA-001 dans les scénarios et le registre (AUD-DOC-27, AUD-DOC-31). Fin : DATA-001 est dit proposé à chaque citation hors de `docs/architecture/adr/`, qui ne change pas. Preuve : recherche dans `docs/`

## 3. Contrat

- [ ] 3.1 H-52 — Déclarer `Server-Timing` et la réponse 500 dans `docs/api/heimdall.yaml`, et corriger son titre (AUD-DOC-30). Parties : Réception HTTP. Fin : un test lit l'en-tête et le corps d'une erreur imprévue ; version du contrat selon `docs/developer/versions.md`, la même dans les deux `pom.xml` (ARCH-012). Preuve : test de contrat, `verify --only=openapi,versions`

## 4. Clôture

- [ ] 4.1 H-52 — Faire relire chaque page modifiée sans transmettre la conclusion de l'auteur. Preuve : écarts corrigés ou consignés
- [ ] 4.2 H-52 — Publier dans `docs/project/STATUS.md` le bilan des 48 constats, ceux des tableaux « Why » de H-45 à H-52 : soldé, levé ou ouvert, avec le changement qui le porte. Preuve : tableau avec liens
- [ ] 4.3 H-52 — Exécuter `scripts/foundation/verify` et, pour la tâche 3.1, `mvnw verify` avec un JDK 21. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

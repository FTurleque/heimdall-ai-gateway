## 1. Prérequis et réalisation

H-01 à H-03 sont closes dans le changement archivé `m0-evaluation-passerelles`.

ARCH-003 ouvre les tâches 1.4 à 1.8 et 1.10. H-09 est suivie dans `openspec/changes/archive/2026-12-15-controles-ci/tasks.md`.

- [x] 1.1 H-01 — Inventorier versions, licences, corpus et ressources du PC. Manifeste reproductible, poids et prompt figés.
- [x] 1.2 H-02 — Construire le faux moteur et le banc de mesure. Mesures à froid et à chaud séparées, T01 et T05 simulables.
- [x] 1.3 H-03 — Mesurer les quatre chemins et statuer sur ARCH-001. Grille renseignée, échecs visibles, décision de poursuite ou arrêt.
- [x] 1.4 H-04 — Valider le contrat API et les exemples avec ARGOS. T01 et T03, refus des champs inconnus. Preuve : [contrat](../../../../docs/api/heimdall.yaml) et [exemples](../../../../docs/api/exemples.json) aux formes d'ARGOS, `SummaryContractTest`, résumés aux formes d'ARGOS sur [moteur réel](../../../../docs/benchmarks/m1/mesures-passerelle.md). Forme lue dans le code d'ARGOS ; son adaptateur relève de H-08.
- [x] 1.5 H-05 — Résoudre le client et appliquer la politique locale. T02 et T06, refus avant toute inférence. Preuve : `ClientPolicyTest`, `SummaryContractTest`, `EnginePolicyTest`, [T06 sur moteur réel](../../../../docs/benchmarks/m1/mesures-passerelle.md).
- [x] 1.6 H-06 — Borner la file, annuler les travaux expirés et exposer la santé. T04, aucun permis perdu. Preuve : `AdmissionGateTest`, `SummarizeUseCaseTest`, `SummaryContractTest`, [attente et disponibilité mesurées](../../../../docs/benchmarks/m1/mesures-passerelle.md).
- [x] 1.7 H-07 — Brancher le moteur retenu et normaliser les erreurs. T01 et T05 sur simulateur et moteur réel. Preuve : [mesures M1](../../../../docs/benchmarks/m1/mesures-passerelle.md).
- [x] 1.8 H-08 — Tester le fournisseur ARGOS sous option désactivée par défaut. T05 et T10, preuve de collecte et de retour. Preuve : [PR 324 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/324), fusionnée dans `main` d'ARGOS (`53a9cfa`) ; `ParcoursHeimdallTest` (T05), `RetourOllamaTest` et `FournisseurModeleParTacheTest` (T10), essai de compatibilité sur la passerelle de `777c898` et un faux moteur en boucle locale
- [x] 1.9 H-09 — Installer les contrôles CI adaptés à la pile retenue. Rapports bloquants sur PR, essai de défaut volontaire sur branche dédiée. Preuve : [changement archivé](../2026-12-15-controles-ci/tasks.md) et [contrôles](../../../../docs/developer/controles.md)
- [x] 1.10 H-10 — Qualifier Windows puis Compose. T01–T06 et T10, rapport par profil, ARCH-002 et SEC-001 revus. Preuve : [synthèse](../../../../docs/benchmarks/m1/qualification.md) ; [recette avec ARGOS](../../../../docs/benchmarks/m1/recette-argos.md) (T05 côté ARGOS, trois résumés sur modèle réel) ; première demande en 200 sous [Compose](../../../../docs/benchmarks/m1/qualification-compose.md#première-demande), moteur échauffé avant « prête » (RDY-02, `ModelKeeperTest`) ; [revue des ADR](../../../../docs/benchmarks/m1/revue-adr.md), acceptation laissée au propriétaire.

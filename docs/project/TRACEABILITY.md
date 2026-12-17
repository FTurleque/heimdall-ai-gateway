# Matrice de traçabilité

Une ligne par exigence, dans les changements OpenSpec ouverts et dans `openspec/specs/`. Contrôle : `verify --only=traceability`.

- **prouvé** : la preuve liée couvre tous les scénarios ; **partiel** : elle n'en couvre qu'une partie, ou seulement le prototype M0 ; **à faire** : aucune preuve.
- « — » : sans objet. Les exigences du banc (`gateway-evaluation`) ne dépendent d'aucune décision acceptée.
- Les exigences de `local-summary` visent M1. L’indisponibilité est prouvée avec une ARGOS d'essai ([recette](../benchmarks/m1/recette-argos.md)), pas avec l'installation du porteur.
- Les exigences des jalons M2 et M3 sont cadrées, pas lancées : ARCH-003 n'ouvre que le cadrage du contrat vectoriel.

| Capacité | Changement | Exigence | Scénario | arc42 | ADR | Tâche | Test | Preuve | Statut |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-01 — Corpus et paramètres figés | EVAL-01-S1, EVAL-01-S2 | 10 | — | H-01 | `corpus.test.mjs`, `runner.test.mjs` | [manifeste](../benchmarks/m0/manifest.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-02 — Manifeste anonymisé | EVAL-02-S1 | 8 | — | H-01 | `controls.test.mjs`, `verify --only=privacy` | [manifeste](../benchmarks/m0/manifest.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-03 — Simulateur déterministe | EVAL-03-S1, EVAL-03-S2 | 4 | — | H-02 | `simulator.test.mjs` | [test](../../benchmarks/tests/simulator.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-04 — Séparation des mesures | EVAL-04-S1 | 10 | ARCH-001 | H-02 | `stats.test.mjs` | [test](../../benchmarks/tests/stats.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-05 — Statistiques vérifiables | EVAL-05-S1, EVAL-05-S2 | 10 | ARCH-001 | H-02 | `stats.test.mjs` | [test](../../benchmarks/tests/stats.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-06 — Absence de contenu dans les sorties | EVAL-06-S1 | 8 | — | H-02 | `runner.test.mjs` | [test](../../benchmarks/tests/runner.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-07 — Arrêt et reprise par série | EVAL-07-S1 | 4 | — | H-02 | `runner.test.mjs` | [test](../../benchmarks/tests/runner.test.mjs) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-08 — Équivalence des demandes | EVAL-08-S1 | 5 | ARCH-001 | H-03 | `run controles` | [contrôles](../benchmarks/m0/controls.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-09 — Contrôles éliminatoires | EVAL-09-S1, EVAL-09-S2 | 4 | ARCH-001 | H-03 | `run controles`, `controls.test.mjs` | [contrôles](../benchmarks/m0/controls.json) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-10 — Classement conditionné aux preuves | EVAL-10-S1 | 10 | ARCH-001 | H-03 | `stats.test.mjs` | [rapport](../benchmarks/m0/rapport-m0.md) | prouvé |
| `gateway-evaluation` | m0-evaluation-passerelles | EVAL-11 — Exécution locale et gratuite | EVAL-11-S1 | 7 | SEC-001 | H-02, H-03 | `runner.test.mjs` | [test](../../benchmarks/tests/runner.test.mjs) | prouvé |
| `local-summary` | resume-local | Résumé local | T01 | 6 | ARCH-003, ARCH-002 | H-04, H-07 | `SummaryContractTest`, `benchmarks/m1.mjs` | [mesures M1](../benchmarks/m1/mesures-passerelle.md) | prouvé |
| `local-summary` | resume-local | Schéma de réponse facultatif | SCH-01, SCH-02, SCH-03 | 8 | ARCH-003 | H-04 | `OutputSchemaTest`, `SummaryContractTest` | [mesures M1](../benchmarks/m1/mesures-passerelle.md) | prouvé |
| `local-summary` | resume-local | Autorisation | T02 | 8 | SEC-001 | H-05 | `ClientPolicyTest`, `SummaryContractTest` | [mesures M1](../benchmarks/m1/mesures-passerelle.md) | prouvé |
| `local-summary` | resume-local | Validation | T03 | 5 | ARCH-002 | H-04 | `SummaryContractTest` | [mesures M1](../benchmarks/m1/mesures-passerelle.md) | prouvé |
| `local-summary` | resume-local | Admission | T04, ADM-01 | 6 | ARCH-003 | H-06 | `AdmissionGateTest`, `SummarizeUseCaseTest`, `SummaryContractTest` | [mesures M1](../benchmarks/m1/mesures-passerelle.md) | prouvé |
| `local-summary` | resume-local | Disponibilité | RDY-01, RDY-02 | 6 | ARCH-003 | H-06, H-10 | `SummaryContractTest`, `EnginePolicyTest`, `ModelKeeperTest` | [mesures M1](../benchmarks/m1/mesures-passerelle.md), [Compose](../benchmarks/m1/qualification-compose.md) | prouvé |
| `local-summary` | resume-local | Consignes parasites | INJ-01 | 8 | ARCH-003 | H-07 | `benchmarks/m1.mjs` | [mesures M1](../benchmarks/m1/mesures-passerelle.md) | prouvé |
| `local-summary` | resume-local | Indisponibilité | T05 | 6 | SEC-001 | H-07, H-08, H-10 | `SummaryContractTest`, `benchmarks/m1.mjs`, `benchmarks/h10.mjs`, `benchmarks/recette-argos.mjs` | [mesures M1](../benchmarks/m1/mesures-passerelle.md), [Windows](../benchmarks/m1/qualification-windows.md), [Compose](../benchmarks/m1/qualification-compose.md), [recette avec ARGOS](../benchmarks/m1/recette-argos.md) | prouvé |
| `local-summary` | resume-local | Confidentialité | T06, LOC-01, LOC-02 | 8 | SEC-001 | H-05 | `SummaryContractTest`, `EnginePolicyTest` | [mesures M1](../benchmarks/m1/mesures-passerelle.md) | prouvé |
| `local-summary` | resume-local | Réversibilité | T10 | 7 | ARCH-002 | H-08, H-10 | `RetourOllamaTest`, `FournisseurModeleParTacheTest` (ARGOS), `benchmarks/h10.mjs` | [PR 324 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/324), [Windows](../benchmarks/m1/qualification-windows.md), [Compose](../benchmarks/m1/qualification-compose.md) | partiel |
| `client-isolation` | isolation-clients | ISO-01 — Quota isolé par application | T07 | 8 | ARCH-002 | H-11 | — | — | à faire |
| `client-isolation` | isolation-clients | ISO-02 — Absence de famine | ISO-02-S1 | 8 | ARCH-002 | H-11 | — | — | à faire |
| `client-isolation` | isolation-clients | ISO-03 — File bornée par application | ISO-03-S1 | 8 | ARCH-002 | H-11 | — | — | à faire |
| `client-isolation` | isolation-clients | ISO-04 — Motif de refus distinct | ISO-04-S1 | 8 | ARCH-002 | H-11 | — | — | à faire |
| `local-embeddings` | contrat-vectoriel | VEC-01 — Lot complet et ordonné | VEC-01-S1 | 8 | DATA-001 | H-12 | — | — | à faire |
| `local-embeddings` | contrat-vectoriel | VEC-02 — Refus d'un résultat incomplet | VEC-02-S1 | 8 | DATA-001 | H-12 | — | — | à faire |
| `local-embeddings` | contrat-vectoriel | VEC-03 — Signature de l'espace | T08 | 8 | DATA-001 | H-12 | — | — | à faire |
| `local-embeddings` | contrat-vectoriel | VEC-04 — Texte trop long refusé | VEC-04-S1 | 8 | DATA-001 | H-12 | — | — | à faire |
| `local-embeddings` | contrat-vectoriel | VEC-05 — Modèle choisi par le serveur | VEC-05-S1 | 8 | DATA-001 | H-12 | — | — | à faire |
| `minos-embeddings` | qualification-minos | MIN-01 — Index initial protégé | T08 | 3 | DATA-001 | H-13 | — | — | à faire |
| `minos-embeddings` | qualification-minos | MIN-02 — Signature absente bloquante | MIN-02-S1 | 3 | DATA-001 | H-13 | — | — | à faire |
| `minos-embeddings` | qualification-minos | MIN-03 — Destination approuvée | MIN-03-S1 | 3 | DATA-001 | H-13 | — | — | à faire |
| `minos-embeddings` | qualification-minos | MIN-04 — Retour au fournisseur initial | T10 | 3 | DATA-001 | H-13 | — | — | à faire |
| `jarvis-embeddings` | qualification-jarvis | JAR-01 — Collection parallèle | T08 | 3 | DATA-001 | H-14 | — | — | à faire |
| `jarvis-embeddings` | qualification-jarvis | JAR-02 — Lot incomplet refusé | JAR-02-S1 | 3 | DATA-001 | H-14 | — | — | à faire |
| `jarvis-embeddings` | qualification-jarvis | JAR-03 — Génération de texte inchangée | JAR-03-S1 | 3 | DATA-001 | H-14 | — | — | à faire |
| `jarvis-embeddings` | qualification-jarvis | JAR-04 — Retour à la collection initiale | T10 | 3 | DATA-001 | H-14 | — | — | à faire |
| `budget-reservation` | acces-distant | BUD-01 — Réservation avant envoi | T09 | 8 | SEC-001 | H-16 | — | — | à faire |
| `budget-reservation` | acces-distant | BUD-02 — Régularisation unique | BUD-02-S1 | 8 | SEC-001 | H-16 | — | — | à faire |
| `budget-reservation` | acces-distant | BUD-03 — Issue inconnue conservée | BUD-03-S1 | 8 | SEC-001 | H-16 | — | — | à faire |
| `budget-reservation` | acces-distant | BUD-04 — Budget conservé au redémarrage | BUD-04-S1 | 8 | SEC-001 | H-16 | — | — | à faire |
| `remote-authorization` | acces-distant | DST-01 — Autorisation positive complète | DST-01-S1, DST-01-S2 | 8 | SEC-001 | H-16 | — | — | à faire |
| `remote-authorization` | acces-distant | DST-02 — Politique absente | T06 | 8 | SEC-001 | H-16 | — | — | à faire |
| `remote-authorization` | acces-distant | DST-03 — Aucun repli distant | DST-03-S1 | 8 | SEC-001 | H-16 | — | — | à faire |
| `remote-provider` | adaptateur-distant | RMT-01 — Tarif versionné | RMT-01-S1 | 8 | SEC-001 | H-17 | — | — | à faire |
| `remote-provider` | adaptateur-distant | RMT-02 — Tarif inconnu bloquant | RMT-02-S1 | 8 | SEC-001 | H-17 | — | — | à faire |
| `remote-provider` | adaptateur-distant | RMT-03 — Plafond de la demande | RMT-03-S1 | 8 | SEC-001 | H-17 | — | — | à faire |
| `remote-provider` | adaptateur-distant | RMT-04 — Rapprochement des dépenses | RMT-04-S1 | 8 | SEC-001 | H-17 | — | — | à faire |
| `remote-provider` | adaptateur-distant | RMT-05 — Secret du fournisseur protégé | RMT-05-S1 | 8 | SEC-001 | H-17 | — | — | à faire |
| `delegation-evaluation` | etude-delegation-locale | DEL-01 — Mêmes missions pour chaque chemin | DEL-01-S1, DEL-01-S2 | 10 | ARCH-003 | H-19 | `delegation.test.mjs` | [manifeste](../benchmarks/h19/manifeste.json), [résultats](../benchmarks/h19/resultats.json) | prouvé |
| `delegation-evaluation` | etude-delegation-locale | DEL-02 — Seuils fixés avant la mesure | DEL-02-S1 | 10 | ARCH-003 | H-19 | `delegation.test.mjs` | [manifeste](../benchmarks/h19/manifeste.json) | prouvé |
| `delegation-evaluation` | etude-delegation-locale | DEL-03 — Qualité jugée contre une référence | DEL-03-S1 | 10 | — | H-19 | `delegation.test.mjs` | [rapport](../benchmarks/h19/rapport.md#qualité) ; relecture humaine de C indéterminée | partiel |
| `delegation-evaluation` | etude-delegation-locale | DEL-04 — Contenu gardé sur le poste | DEL-04-S1 | 8 | SEC-001 | H-19 | `delegation.test.mjs` | [manifeste](../benchmarks/h19/manifeste.json) | prouvé |
| `delegation-evaluation` | etude-delegation-locale | DEL-05 — Rapport sans contenu | DEL-05-S1 | 8 | — | H-19 | `delegation.test.mjs` | [résultats](../benchmarks/h19/resultats.json), contrôle `privacy` | prouvé |
| `delegation-evaluation` | etude-delegation-locale | DEL-06 — Effet du partage sur ARGOS | DEL-06-S1 | 6 | ARCH-003 | H-19 | — | [charge mixte](../benchmarks/h19/charge-mixte.json), [rapport](../benchmarks/h19/rapport.md#partage-du-moteur-avec-argos-del-06) | prouvé |
| `prompt-strategy` | strategie-de-prompt | PRS-01 — Stratégie déclarée obligatoire | PRS-01-S1, PRS-01-S2 | 8 | ARCH-005 | H-20 | `ManifestReaderTest`, `PromptStrategyTest` | [`ManifestReaderTest`](../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestReaderTest.java), [`PromptStrategyTest`](../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/PromptStrategyTest.java) | prouvé |
| `prompt-strategy` | strategie-de-prompt | PRS-02 — Aucune instruction pour un profil EMBEDDED | PRS-02-S1 | 8 | ARCH-005 | H-20 | `PromptStrategyTest`, `EmbeddedProfileContractTest` | [rapport H-20](../benchmarks/h20/rapport.md) | prouvé |
| `prompt-strategy` | strategie-de-prompt | PRS-03 — Une seule instruction pour INJECTED | PRS-03-S1, PRS-03-S2 | 8 | ARCH-005 | H-20 | `PromptStrategyTest`, `PromptStrategyContractTest` | [rapport H-20](../benchmarks/h20/rapport.md) | prouvé |
| `prompt-strategy` | strategie-de-prompt | PRS-04 — Cumul refusé au démarrage | PRS-04-S1 | 8 | ARCH-005 | H-20 | `PromptStrategyTest` | [`PromptStrategyTest`](../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/PromptStrategyTest.java) | prouvé |
| `prompt-strategy` | strategie-de-prompt | PRS-05 — Stratégie tracée sans contenu | PRS-05-S1 | 8 | ARCH-005 | H-20 | `PromptStrategyContractTest`, `EmbeddedProfileContractTest` | [rapport H-20](../benchmarks/h20/rapport.md) | prouvé |
| `prompt-strategy` | strategie-de-prompt | PRS-06 — Résumé actuel inchangé | T01 | 8 | ARCH-005 | H-20 | `SummaryReferenceTest` | [`SummaryReferenceTest`](../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/SummaryReferenceTest.java), [corps de référence](../../prototypes/quarkus-gateway/src/test/resources/reference/summary-body.json) | prouvé |
| `prompt-strategy` | strategie-de-prompt | PRS-07 — Paramètres d'un profil EMBEDDED respectés | PRS-07-S1, PRS-07-S2 | 8 | ARCH-005 | H-20 | `PromptStrategyTest`, `EmbeddedProfileContractTest` | [`PromptStrategyTest`](../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/PromptStrategyTest.java), [`EmbeddedProfileContractTest`](../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbeddedProfileContractTest.java) | prouvé |

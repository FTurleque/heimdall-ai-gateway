# Tasks

## 1. Filet de sécurité

- [x] 1.1 H-50 — Ajouter des corps de référence pour la génération, la conversation et le flux, sur le modèle de `SummaryReferenceTest`. Parties : Moteur et disponibilité. Dépend de : H-48, H-49. Fin : une option ajoutée au corps fait échouer le test. Preuve : `GenerationReferenceTest`, `SummaryReferenceTest`, `OllamaAdapterTest` ; une option `top_k` ajoutée au corps d'une génération fait échouer sept tests, défaut retiré

## 2. Règles communes

- [x] 2.1 H-50 — Créer `SummaryPrompt` et refuser un gabarit sans balises (Consignes parasites, AUD-ARC-11, AUD-ARC-16). Parties : Résumé, Assemblage et configuration. Adapter `benchmarks/src/config.mjs` et les tests qui règlent le gabarit à `{text}` seul, et la règle du gabarit dans `docs/etude/exploitation.md`. Fin : INJ-02, INJ-05 et INJ-06 passent ; `<article></article>{text}<article></article>`, `<article><{text}</article>` et `<article>{text}></article>` sont refusés ; `docs/benchmarks/README.md` dit que le message du banc change et que les mesures M0 ne s'y comparent pas ; la mutation qui retire le refus est tuée ; la classe de test figure dans `targetTests`. Preuve : `SummaryPromptTest`, `GatewayFactoryTest`, `SummaryTemplateStartupTest`, `SummaryTemplateContractTest`, `docs/benchmarks/h50/rapport.md` pour la mutation
- [x] 2.2 H-50 — Réunir la borne de sortie et les contrôles de sortie dans `domain`, et comparer la borne au contrat (AUD-ARC-11). Parties : Résumé, Moteur et disponibilité. Dépend de : 1.1. Fin : 4 000 n'apparaît qu'une fois dans `src/main/java`. Preuve : `ContractBoundsTest`, `OutputCheckTest`
- [x] 2.3 H-50 — Créer `RuntimeRule` et `ChatBody` (AUD-ARC-12). Parties : Profils et instruction, Moteur et disponibilité. Dépend de : 1.1. Fin : corps de référence identiques. Preuve : tests de 1.1, `RuntimeRuleTest`

## 3. Assemblage et noms

- [x] 3.1 H-50 — Sortir `ClientSettings` et `UsageSettings` de `GatewayFactory` (AUD-ARC-13). Parties : Assemblage et configuration. Fin : mêmes refus et mêmes messages ; `GatewayFactory` ne lit plus aucun client ; chaque classe nouvelle est mutée ou exclue avec sa raison. Preuve : `ClientSettingsTest`, `GenerationSettingsTest`, `VectorSettingsTest`, `MutationScopeTest`
- [x] 3.2 H-50 — Déplacer la borne du schéma dans `HttpSupport` et renommer le composant d'`Answer.Text` (AUD-ARC-14). Parties : Réception HTTP, Résumé. Fin : aucune dépendance vers `SummaryResource` hors du résumé ; réponses HTTP identiques. Preuve : `ContractBoundsTest`, tests de contrat
- [x] 3.3 H-50 — Corriger la Javadoc et les noms de variables communs qui disent encore « résumé » (AUD-ARC-14). Dépend de : 3.2. Fin : `InferencePort` garde son nom. Preuve : revue

## 4. Mesure

- [x] 4.1 H-50 — Mesurer les lectures qui précèdent l'inférence, par opération, avec et sans profil (AUD-PER-11). Parties : Banc de mesure. Fin : nombre de lectures vérifié sur moteur simulé ; durées sur Ollama réel, ou indéterminées. Preuve : `docs/benchmarks/h50/rapport.md`, `benchmarks/tests/lectures.test.mjs`

## 5. Documentation et clôture

- [x] 5.1 H-50 — Reporter chaque ligne de « Vues du changement » à sa destination. Fin : version et date de chaque en-tête arc42 incrémentées, mêmes noms de blocs partout. Preuve : `verify --only=mermaid,links`
- [x] 5.2 H-50 — Mettre à jour `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=traceability,links`
- [x] 5.3 H-50 — Exécuter `mvnw verify -Pmutation` avec un JDK 21, les tests du banc et `scripts/foundation/verify`. Fin : sortie 0. Preuve : `docs/benchmarks/h50/rapport.md` pour la mutation ; la CI rejoue les trois sur la PR

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

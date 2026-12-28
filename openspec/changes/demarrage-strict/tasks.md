# Tasks

## 1. Configuration

- [ ] 1.1 H-48 — Refuser une durée nulle ou négative (CFG-01). Parties : Assemblage et configuration. Fin : CFG-01-S1 à S3 passent pour chaque clé ; retirer le contrôle fait échouer un test. Preuve : `LifecycleTest`, `GenerationSettingsTest` pour la durée totale d'un usage
- [ ] 1.2 H-48 — Refuser une opération inconnue (CFG-02). Parties : Assemblage et configuration, Identité et admission. Fin : CFG-02-S1 à S3 passent ; une opération ajoutée au code sans l'être à l'ensemble échoue ; une application sans clé garde un ensemble vide, `none` cesse d'être la valeur par défaut et devient une opération inconnue. Preuve : `ClientSettingsTest`, `ClientPolicyTest`
- [ ] 1.3 H-48 — Allonger les jetons fictifs : tests Java des deux modules, `LiveGatewayTest` et `TrialGateway` compris, banc, dont `benchmarks/h10.mjs`, `benchmarks/src/reference.mjs` et `benchmarks/essai-application.mjs`, exemples de `docs/etude/exploitation.md` et de `docs/benchmarks/essai-application.md`. Valeurs répétitives, que Gitleaks ne prend pas pour des clés. Parties : Banc de mesure, Assemblage et configuration. Fin : aucun jeton fictif sous 32 caractères ; `verify --only=privacy` conforme. Preuve : tests du banc, `mvnw verify` et Gitleaks, ou Gitleaks publié indéterminé
- [ ] 1.4 H-48 — Refuser un jeton de moins de 32 caractères (JET-05). Parties : Identité et admission. Dépend de : 1.3. Fin : JET-05-S1 à S3 passent ; le message ne contient pas le jeton. Preuve : `ClientPolicyTest`, `NextTokenStartupTest`
- [ ] 1.5 H-48 — Garder l'écriture exacte de la version d'un manifeste (PID-06). Parties : Profils et instruction. Écrire d'abord le test de `1.10` : la lecture en décimal de Jackson peut retirer le zéro final. Fin : PID-06-S1 à S3 passent, pour un profil de génération et un profil de vecteurs. Preuve : `ManifestReaderTest`, `GenerationContractTest`

## 2. Sorties et état du moteur

- [ ] 2.1 H-48 — Refuser un nombre non fini (SCH-06, GNR-02). Parties : Résumé. Fin : `1e400` rend 502, le plus grand double rend 200 ; la règle vaut aussi pour une propriété non déclarée et un tableau sans `items`. Preuve : `OutputSchemaTest`, `SummaryContractTest`, `GenerationContractTest`
- [ ] 2.2 H-48 — Traduire un état illisible en `UNAVAILABLE` (LOC-03, PAN-01). Parties : Moteur et disponibilité. Fin : JSON illisible et état au-delà de la taille admise rendent 503, `TIMEOUT` reste 504 ; les trois `anyOf` sur 502 et 503 deviennent un code exact ; le moteur simulé ne reçoit aucun texte, et en reçoit un quand l'état est lisible. Preuve : `SummaryContractTest`, `VectorContractTest`, `GenerationContractTest`

## 3. Documentation

- [ ] 3.1 H-48 — Écrire dans `docs/etude/exploitation.md` les refus de démarrage, la commande qui tire un jeton de 32 octets et le remplacement préalable d'un jeton court. Preuve : `verify --only=links,configuration`
- [ ] 3.2 H-48 — Reporter les vues du design dans `docs/architecture/arc42/05-vue-blocs.md`, `docs/architecture/arc42/06-vue-execution.md` et `docs/architecture/arc42/08-concepts-transverses.md`. Fin : version et date de chaque en-tête incrémentées. Preuve : `verify --only=mermaid,links`

## 4. Clôture

- [ ] 4.1 H-48 — Écrire dans `docs/project/STATUS.md` le préalable de mise à jour du propriétaire : relever la longueur des jetons en service et remplacer les jetons courts. Citer `startup-configuration` dans `openspec/config.yaml`. Preuve : `verify --only=links,traceability`
- [ ] 4.2 H-48 — Mettre à jour `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=traceability,links`
- [ ] 4.3 H-48 — Exécuter `mvnw verify -Pmutation` avec un JDK 21, les tests du banc et `scripts/foundation/verify`. Fin : sortie 0, chaque refus ajouté tué par un test

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

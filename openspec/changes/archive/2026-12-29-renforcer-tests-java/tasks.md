# Tasks

## 1. Tests manquants

- [x] 1.1 H-47 — Écrire `EngineLinesTest` (AUD-TST-12). Parties : Moteur et disponibilité. Fin : réponse à la borne exacte lue, fins de ligne comprises ; un octet de plus, même réparti sur plusieurs lignes, rend `BAD_RESPONSE` ; aucune borne par ligne ne s'ajoute ; la classe figure dans `targetTests`. Preuve : le test et `MutationScopeTest`. Fait : [`EngineLinesTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ollama/EngineLinesTest.java), listé dans `targetTests` et contrôlé par [`MutationScopeTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MutationScopeTest.java)
- [x] 1.2 H-47 — Donner une application synthétique à `InteractiveGenerationContractTest` et remplacer son `anyOf` par un code exact (AUD-TST-16). Parties : Réception HTTP. Fin : les deux classes passent dans les deux ordres. Jeton synthétique de 32 caractères au moins. Preuve : deux exécutions, dont le journal montre l'ordre inversé, ou chaque classe exécutée seule puis après l'autre. Fait : application `dione` de [`application.properties`](../../../../prototypes/quarkus-gateway/src/test/resources/application.properties), code 200 exact ; 61 tests réussis dans chacun des deux ordres, [relevé](../../../../docs/benchmarks/h47/rapport.md#ordre-des-classes-de-contrat)

## 2. Périmètre et seuils

- [x] 2.1 H-47 — Relever la mutation et la couverture de `rest` et `ollama`, sans seuil (AUD-TST-11). Parties : Contrôles et CI. Dépend de : H-45. Fin : mutants survivants lus, classes exclues nommées. Preuve : `target/pit-reports/` et `target/site/jacoco/` du poste, décomptes dans `docs/developer/controles.md`. Fait : relevé de départ et `GatewayConfig` exclue, [rapport H-47](../../../../docs/benchmarks/h47/rapport.md) ; décomptes dans les [contrôles](../../../../docs/developer/controles.md#périmètre-de-la-mutation)
- [x] 2.2 H-47 — Écrire les tests sans Quarkus des refus non couverts (AUD-TST-11). Parties : Réception HTTP, Moteur et disponibilité. Dépend de : 2.1. Fin : aucun mutant survivant ne supprime un refus. Preuve : `target/pit-reports/` du poste. Fait : survivants lus un par un, [rapport H-47](../../../../docs/benchmarks/h47/rapport.md)
- [x] 2.3 H-47 — Ajouter les deux paquets à `targetClasses` et aux règles par paquet de JaCoCo, et faire contrôler les exclusions par `MutationScopeTest`. Parties : Contrôles et CI. Dépend de : 2.2. Fin : une classe absente des deux listes échoue. Preuve : `MutationScopeTest` et défaut volontaire. Fait : [`MutationScopeTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/MutationScopeTest.java) et défauts volontaires, [rapport H-47](../../../../docs/benchmarks/h47/rapport.md)
- [x] 2.4 H-47 — Relever `mutationThreshold` à 90 % dans les deux modules (AUD-TST-18). Parties : Contrôles et CI, Client de référence. Dépend de : 2.3. Fin : les deux profils passent, ou la valeur retenue porte sa raison. Preuve : `mvnw verify -Pmutation` des deux modules sur le poste. Fait : 1 052 mutants sur 1 096 et 218 sur 220, [rapport H-47](../../../../docs/benchmarks/h47/rapport.md)

## 3. Clôture

- [x] 3.1 H-47 — Mettre à jour « Périmètre de la mutation » de `docs/developer/controles.md`, avec les deux vues du design. Preuve : `verify --only=links,mermaid`. Fait : [contrôles](../../../../docs/developer/controles.md#périmètre-de-la-mutation), `verify --only=links,mermaid` conforme
- [x] 3.2 H-47 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : `verify --only=links`. Fait : [état du projet](../../../../docs/project/STATUS.md) et [backlog](../../../../docs/etude/backlog.md), `verify --only=links` conforme
- [x] 3.3 H-47 — Exécuter `mvnw verify -Pmutation` des deux modules avec un JDK 21 et `scripts/foundation/verify`. Fin : sortie 0. Fait : sortie 0 des trois commandes sur le poste, le 28 décembre 2026, [rapport H-47](../../../../docs/benchmarks/h47/rapport.md). Durée du job « Mutation » : indéterminée avant la fusion

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

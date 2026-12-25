# Tasks

## 1. Préalable

- [x] 1.1 H-34 — Constater que H-32 est livré et qu'ARCH-009 est accepté. Fin : GNR-01 à GNR-10 prouvées ; `local-generation` en vigueur dans `openspec/specs/`. Preuve : `docs/project/TRACEABILITY.md` et `docs/architecture/arc42/09-decisions.md`. Constat du 25 décembre 2026 : [PR 91](https://github.com/FTurleque/heimdall-ai-gateway/pull/91) fusionnée, changement archivé dans `openspec/changes/archive/2026-12-25-generation-locale/`, [spécification en vigueur](../../../specs/local-generation/spec.md), GNR-01 à GNR-10 « prouvé » dans la [matrice](../../../../docs/project/TRACEABILITY.md), ARCH-009 « Accepté » dans le [registre](../../../../docs/architecture/arc42/09-decisions.md)
- [x] 1.2 H-34 — Écrire le delta `MODIFIED` de GNR-01 et de GNR-03 pour le champ `messages`, blocs repris en entier depuis `openspec/specs/local-generation/spec.md`. Dépend de : 1.1. Preuve : `openspec validate generation-interactive --strict`. Fait : [delta](specs/local-generation/spec.md), étendu à GNR-02, GNR-06, GNR-07 et GNR-09 pour le flux et la conversation ; validation stricte réussie le 25 décembre 2026
- [x] 1.3 H-34 — Vérifier dans la documentation de l'extension REST déclarée l'écriture d'un flux d'événements. Fin : mécanisme retenu écrit dans la décision D7 du design ; la détection du départ du client, que la documentation ne décrit pas, se prouve par le test de 3.3. Preuve : [décision D7](design.md#decisions), source citée
- [x] 1.4 H-34 — **(manuelle, propriétaire)** Nommer l'application et l'usage qui demandent la conversation ou le flux. Preuve : décision du 25 décembre 2026 dans [l'état du projet](../../../../docs/project/STATUS.md#blocages-et-points-ouverts) : « approfondir » de JARVIS

## 2. Contrat

- [x] 2.1 H-34 — Décrire `messages`, la réponse en flux et ses trois événements dans `docs/api/heimdall.yaml`, avec des exemples valides et invalides dans `docs/api/exemples.json` (DLG-01, DLG-02, DLG-04, DLG-06). Parties : Réception HTTP. Preuve : `verify --only=openapi,rules`. Fait : [contrat](../../../../docs/api/heimdall.yaml) en version 0.6.0, [exemples](../../../../docs/api/exemples.json) ; « contrat et 112 exemples », « 8 règles exécutées »

## 3. Passerelle

- [x] 3.1 H-34 — Porter une conversation dans `GenerationRequest` et ses contrôles dans le domaine (DLG-01, DLG-02, DLG-03). Parties : Génération. Fin : chaque refus a son test et le cas accepté aussi ; le corps reçu par le moteur simulé porte les messages dans l'ordre et une seule instruction. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify`, classes de test vues par `MutationScopeTest`. Fait : [`ConversationTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ConversationTest.java), [`InteractiveGenerationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InteractiveGenerationContractTest.java) ; `ConversationTest` et `GenerateStreamUseCaseTest` figurent dans `<targetTests>` de `prototypes/quarkus-gateway/pom.xml`, ce que contrôle `MutationScopeTest`
- [x] 3.2 H-34 — Ajouter la sortie par fragments à `GenerationPort` et à `OllamaAdapter` (DLG-04, DLG-07). Parties : Moteur et disponibilité. Fin : arrêt normal, arrêt à la longueur, panne après un fragment et échéance ont chacun un test sur moteur simulé. Preuve : même commande. Fait : [`GenerateStreamUseCaseTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateStreamUseCaseTest.java), [`InteractiveGenerationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InteractiveGenerationContractTest.java) (DLG-04-S1 à S3, DLG-07-S1)
- [x] 3.3 H-34 — Écrire le flux dans `GenerationResource` et rendre la place à chaque issue (DLG-04, DLG-05, DLG-06, DLG-07, DLG-08). Parties : Réception HTTP, Identité et admission. Fin : un test lit le flux événement par événement ; un refus avant l'inférence rend une réponse ordinaire ; un client qui part libère la place ; un marqueur synthétique est absent du journal, qui contient la ligne de la demande. Preuve : même commande, et `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`. Fait : [`InteractiveGenerationContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/InteractiveGenerationContractTest.java), [`StreamDepartureTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/StreamDepartureTest.java) (départ du client en HTTP/1.1, sur flux ouvert et avant le premier fragment), [`GenerationStreamTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationStreamTest.java) (génération qui échoue hors du contrat)
- [x] 3.4 H-34 — Vérifier l'union des parties touchées : résumés, vecteurs, isolation et génération entière gardent leurs tests verts. Preuve : décomptes des deux commandes. Fait le 25 décembre 2026 : `verify`, 373 tests, 0 échec ; `verify -Pmutation`, 396 mutations, 375 tuées (95 %), seuil de 75 %

## 4. Mesure

- [x] 4.1 H-34 — Mesurer sur Ollama réel la durée jusqu'au premier fragment et la durée totale d'un flux, seul puis sous charge mixte. Parties : Banc de mesure. Fin : durées publiées sans contenu ; ce qui n'est pas exécuté est publié indéterminé ; l'échéance de 30 s est confirmée ou signalée au propriétaire dans le rapport. Preuve : `node --test "benchmarks/tests/*.test.mjs"` et rapport dans `docs/benchmarks/h34/`. Fait : [rapport H-34](../../../../docs/benchmarks/h34/rapport.md), 131 tests du banc ; échéance de 30 s suffisante pour la série mesurée, indéterminée au-delà

## 5. Documentation

- [x] 5.1 H-34 — Reporter les vues Composants et Séquence dans `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/arc42/06-vue-execution.md`. Fin : version et date de chaque en-tête incrémentées. Preuve : `verify --only=mermaid,links`. Fait : [chapitre 5](../../../../docs/architecture/arc42/05-vue-blocs.md#générations), [chapitre 6.10](../../../../docs/architecture/arc42/06-vue-execution.md#610-générer-au-fil-de-leau)
- [x] 5.2 H-34 — Reporter les vues Classes, États et Activité dans `docs/architecture/diagrams/local-generation.md`. Preuve : `verify --only=mermaid,links`. Fait : [vues de la génération](../../../../docs/architecture/diagrams/local-generation.md#états-dun-flux)
- [x] 5.3 H-34 — Décrire dans `docs/etude/integration.md` ce qu'un client doit faire d'un flux : attendre l'événement final, ne pas agir sur un flux tronqué, renvoyer la conversation. Preuve : `verify --only=links`. Fait : [guide d'intégration](../../../../docs/etude/integration.md#réponse-au-fil-de-leau)

## 6. Clôture

- [x] 6.1 H-34 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence DLG a sa preuve ou la nomme manquante. Preuve : `verify --only=traceability`. Fait : [matrice](../../../../docs/project/TRACEABILITY.md)
- [x] 6.2 H-34 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : liens vers les rapports. Fait : [état du projet](../../../../docs/project/STATUS.md), [backlog](../../../../docs/etude/backlog.md#suivi-openspec)
- [x] 6.3 H-34 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Fait le 25 décembre 2026 : « Fondations conformes »

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

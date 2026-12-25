# Tasks

## 1. Préalable

- [x] 1.1 H-39 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail et sur l'attente qu'un usage long peut imposer aux autres (design, D2). Preuve : [ARCH-010](../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md), accepté par le propriétaire le 25 décembre 2026
- [x] 1.2 H-39 — Mesurer sur Ollama réel la durée et la longueur des sorties de `jarvis-brainiac:0.1.0` par un usage de génération, aux bornes actuelles. Fin : nombre de refus `TIMEOUT` et `BAD_RESPONSE` relevé, sans texte, ou essai publié indéterminé avec sa raison si le runtime est absent du moteur. Preuve : rapport dans `docs/benchmarks/`. Réalisé : [rapport H-39](../../../docs/benchmarks/h39/rapport.md#les-deux-séries) : 10 `TIMEOUT`, aucun `BAD_RESPONSE` et 2 succès sur 12 aux bornes communes, avec un manifeste d'essai ; avec le manifeste publié, 12 `CONTEXT_LIMIT` avant inférence, cause établie. Le runtime du poste n'a pas le condensé que Watchtower déclare

## 2. Domaine

- [x] 2.1 H-39 — Porter l'échéance et la longueur de sortie dans `GenerationRoute`, avec la règle du plafond (BRN-03). Parties : Identité et admission. Fin : BRN-03-S1 à S3 passent sans moteur ; tout ce qui construit une `GenerationRoute` est mis à jour, tests et banc compris ; la mutation qui supprime chaque refus est détectée. Preuve : `GenerationRouteTest`, `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`. Réalisé : [`GenerationRouteTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerationRouteTest.java) ; `verify -Pmutation` réussi le 25 décembre 2026 sur le poste

## 3. Admission, moteur et configuration

- [x] 3.1 H-39 — Passer l'échéance de la route à `Admitter` depuis `GenerateUseCase` (BRN-01). Dépend de : 2.1. Fin : BRN-01-S1 à S3 passent, flux compris ; un cas passant prouve que le faux moteur reçoit un appel. Preuve : `GenerateUseCaseTest`, `GenerationContractTest`. Réalisé : [`GenerateUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateUseCaseTest.java), [`GenerateStreamUseCaseTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/GenerateStreamUseCaseTest.java) et [`UsageBoundsContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/UsageBoundsContractTest.java), qui remplace `GenerationContractTest` : ces scénarios demandent leurs propres plafonds
- [x] 3.2 H-39 — Comparer la sortie à la longueur de la route dans `OllamaAdapter`, en réponse complète et en flux (BRN-02). Parties : Moteur et disponibilité. Dépend de : 2.1. Fin : BRN-02-S1 à S3 passent à la longueur exacte et à un point de code de plus. Preuve : tests de contrat. Réalisé : [`UsageBoundsContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/UsageBoundsContractTest.java), à la longueur exacte et un point de code de plus, entier et flux ; borne d'octets du moteur dans [`EngineBytesTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ollama/EngineBytesTest.java)
- [x] 3.3 H-39 — Ajouter les clés d'usage et les plafonds à `GatewayConfig`, `GatewayFactory` et `Lifecycle` (BRN-03). Parties : Assemblage et configuration. Fin : le démarrage échoue en nommant les clés ; un cas passant prouve qu'il réussit au plafond. Preuve : `GenerationSettingsTest`, `GenerationStartupTest`. Réalisé : [`GenerationSettingsTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/GenerationSettingsTest.java), [`UsageBoundsStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/UsageBoundsStartupTest.java) et [`CeilingStartupTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/CeilingStartupTest.java) ; le cas passant au plafond est [`UsageBoundsContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/UsageBoundsContractTest.java)
- [x] 3.4 H-39 — Ajouter les exemples invalides de BRN-04 au contrat et mettre à jour la description de la borne de sortie. Parties : Réception HTTP. Preuve : `verify --only=openapi`. Réalisé : [contrat](../../../docs/api/heimdall.yaml) 0.8.0 et [exemples](../../../docs/api/exemples.json) ; `verify --only=openapi` conforme le 25 décembre 2026

## 4. Documentation et essai

- [x] 4.1 H-39 — Décrire les clés dans `docs/etude/exploitation.md` et la règle de délai du client par usage dans `docs/etude/integration.md`. Preuve : `verify --only=configuration,links`. Réalisé : [bornes d'un usage](../../../docs/etude/exploitation.md#bornes-dun-usage), [délai du client](../../../docs/etude/integration.md#délai-du-client-par-usage) ; `verify --only=configuration,links` conforme le 25 décembre 2026
- [x] 4.2 H-39 — Rejouer l'essai de 1.2 avec des bornes réglées pour l'usage. Fin : les refus de 1.2 ont disparu, leur cause est établie, ou l'essai reste indéterminé avec sa raison. Preuve : même rapport. Réalisé : [rapport H-39](../../../docs/benchmarks/h39/rapport.md#les-deux-séries) : aucun `TIMEOUT`, 10 succès sur 12 ; les 2 `BAD_RESPONSE` viennent de la borne de jetons du profil
- [x] 4.3 H-39 — Consigner dans le rapport les bornes qui ont servi à l'essai, sans changer les valeurs par défaut de la passerelle. Fin : le rapport dit que le choix des bornes d'un usage réel revient au propriétaire. Preuve : même rapport. Réalisé : [rapport H-39](../../../docs/benchmarks/h39/rapport.md) : 240 s et 8 000 points de code, choix d'un usage réel laissé au propriétaire ; valeurs par défaut inchangées

## 5. Clôture

- [x] 5.1 H-39 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`. Réalisé : [matrice](../../../docs/project/TRACEABILITY.md), BRN-01 à BRN-04 ; `verify --only=traceability` conforme le 25 décembre 2026
- [x] 5.2 H-39 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/diagrams/local-generation.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`. Réalisé : [chapitre 5](../../../docs/architecture/arc42/05-vue-blocs.md#générations) 1.15.0, [vues de la génération](../../../docs/architecture/diagrams/local-generation.md) 1.2.0 ; `verify --only=mermaid,links` conforme le 25 décembre 2026
- [x] 5.3 H-39 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Réalisé : sortie 0 le 25 décembre 2026 sur le poste, 13 contrôles conformes

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

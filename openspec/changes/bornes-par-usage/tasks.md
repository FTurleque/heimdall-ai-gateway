# Tasks

## 1. Préalable

- [x] 1.1 H-39 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail et sur l'attente qu'un usage long peut imposer aux autres (design, D2). Preuve : [ARCH-010](../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md), accepté par le propriétaire le 25 décembre 2026
- [ ] 1.2 H-39 — Mesurer sur Ollama réel la durée et la longueur des sorties de `jarvis-brainiac:0.1.0` par un usage de génération, aux bornes actuelles. Fin : nombre de refus `TIMEOUT` et `BAD_RESPONSE` relevé, sans texte, ou essai publié indéterminé avec sa raison si le runtime est absent du moteur. Preuve : rapport dans `docs/benchmarks/`

## 2. Domaine

- [ ] 2.1 H-39 — Porter l'échéance et la longueur de sortie dans `GenerationRoute`, avec la règle du plafond (BRN-03). Parties : Identité et admission. Fin : BRN-03-S1 à S3 passent sans moteur ; tout ce qui construit une `GenerationRoute` est mis à jour, tests et banc compris ; la mutation qui supprime chaque refus est détectée. Preuve : `GenerationRouteTest`, `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`

## 3. Admission, moteur et configuration

- [ ] 3.1 H-39 — Passer l'échéance de la route à `Admitter` depuis `GenerateUseCase` (BRN-01). Dépend de : 2.1. Fin : BRN-01-S1 à S3 passent, flux compris ; un cas passant prouve que le faux moteur reçoit un appel. Preuve : `GenerateUseCaseTest`, `GenerationContractTest`
- [ ] 3.2 H-39 — Comparer la sortie à la longueur de la route dans `OllamaAdapter`, en réponse complète et en flux (BRN-02). Parties : Moteur et disponibilité. Dépend de : 2.1. Fin : BRN-02-S1 à S3 passent à la longueur exacte et à un point de code de plus. Preuve : tests de contrat
- [ ] 3.3 H-39 — Ajouter les clés d'usage et les plafonds à `GatewayConfig`, `GatewayFactory` et `Lifecycle` (BRN-03). Parties : Assemblage et configuration. Fin : le démarrage échoue en nommant les clés ; un cas passant prouve qu'il réussit au plafond. Preuve : `GenerationSettingsTest`, `GenerationStartupTest`
- [ ] 3.4 H-39 — Ajouter les exemples invalides de BRN-04 au contrat et mettre à jour la description de la borne de sortie. Parties : Réception HTTP. Preuve : `verify --only=openapi`

## 4. Documentation et essai

- [ ] 4.1 H-39 — Décrire les clés dans `docs/etude/exploitation.md` et la règle de délai du client par usage dans `docs/etude/integration.md`. Preuve : `verify --only=configuration,links`
- [ ] 4.2 H-39 — Rejouer l'essai de 1.2 avec des bornes réglées pour l'usage. Fin : les refus de 1.2 ont disparu, leur cause est établie, ou l'essai reste indéterminé avec sa raison. Preuve : même rapport
- [ ] 4.3 H-39 — Consigner dans le rapport les bornes qui ont servi à l'essai, sans changer les valeurs par défaut de la passerelle. Fin : le rapport dit que le choix des bornes d'un usage réel revient au propriétaire. Preuve : même rapport

## 5. Clôture

- [ ] 5.1 H-39 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`
- [ ] 5.2 H-39 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/diagrams/local-generation.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 5.3 H-39 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

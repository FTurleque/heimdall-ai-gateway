# Tasks

## 1. Préalable

- [x] 1.1 H-32 — **(manuelle, propriétaire)** Statuer sur ARCH-009. Fin : statut et date dans `docs/architecture/adr/ARCH-009-moteur-mutualise-et-generation.md` et dans `docs/architecture/arc42/09-decisions.md`. Preuve : ARCH-009 accepté le 25 décembre 2026, [index des décisions](../../../docs/architecture/arc42/09-decisions.md), `verify --only=registry`
- [ ] 1.2 H-32 — Relever dans ARGOS et JARVIS la plus longue consigne et le plus long texte envoyés au moteur, en points de code, sans en copier le contenu. Dépend de : 1.1. Fin : chaque usage tient dans la borne de GNR-01, ou l'écart est nommé et soumis au propriétaire. Preuve : tableau de compteurs dans `docs/etude/integration.md`

## 2. Contrat

- [ ] 2.1 H-32 — Décrire `POST /v1/generations`, `GenerationInput` et `GenerationResult` dans `docs/api/heimdall.yaml`, avec des exemples valides et invalides dans `docs/api/exemples.json` (GNR-01, GNR-02, GNR-03). Parties : Réception HTTP. Fin : le schéma d'entrée refuse toute propriété inconnue et fixe la forme d'un nom d'usage ; `GenerationInput` figure dans la liste des schémas que contrôle `docs/architecture/adr/ARCH-002-frontiere-entre-metier-et-inference.rules.ts`, et un champ `model` ajouté par défaut volontaire fait échouer la règle. Preuve : `archgate check --verbose`, règle `contract-exposes-no-routing-choice`, et `verify --only=openapi,rules`

## 3. Passerelle

- [ ] 3.1 H-32 — Ajouter `GenerationRequest`, `GenerationRoute` et `GenerationPort` au domaine, avec leurs tests (GNR-01, GNR-05, GNR-06). Parties : Génération, Profils et instruction. Fin : chaque refus de `GenerationRoute.accept` a un test, et le cas accepté aussi. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify`, classe de test ajoutée à `targetTests` et vue par `MutationScopeTest`
- [ ] 3.2 H-32 — Ajouter le droit `generation` et la lecture des usages d'un client, une route par usage (GNR-03, GNR-04). Parties : Identité et admission, Assemblage et configuration. Fin : une route incomplète arrête le démarrage ; deux usages d'un même client mènent à deux modèles ; un usage non déclaré reçoit 403, avec la même réponse qu'un usage inexistant. Preuve : test de configuration, sur le modèle de `ClientPolicyTest`
- [ ] 3.3 H-32 — Réaliser `GenerationPort` dans `OllamaAdapter` (GNR-02, GNR-05, GNR-07, GNR-09). Parties : Moteur et disponibilité. Fin : le corps envoyé au moteur simulé porte une seule instruction en `INJECTED` et aucune en `EMBEDDED` ; un arrêt à la longueur rend 502. Preuve : tests qui lisent le corps reçu par le moteur simulé
- [ ] 3.4 H-32 — Ajouter `GenerateUseCase` et `GenerationResource` (GNR-01, GNR-04, GNR-08, GNR-10). Parties : Réception HTTP, Génération. Fin : chaque scénario de la spec a un test de contrat ; un marqueur synthétique placé dans la consigne est absent du journal, et le journal contient la ligne de la demande. Preuve : `GenerationContractTest`, sur le modèle de `SummaryContractTest`
- [ ] 3.5 H-32 — Vérifier l'union des parties touchées : résumés, vecteurs et isolation gardent leurs tests verts. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify` et `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`, avec leurs décomptes

## 4. Mesure

- [ ] 4.1 H-32 — Ajouter au banc une série de générations sur moteur simulé, puis sur l'Ollama natif du poste avec le corpus synthétique et les modèles déjà installés, sans téléchargement. Parties : Banc de mesure. Fin : durées et issues publiées, sans consigne ni sortie ; ce qui n'est pas exécuté est publié indéterminé. Preuve : `node --test "benchmarks/tests/*.test.mjs"` et rapport dans `docs/benchmarks/h32/`

## 5. Documentation

- [ ] 5.1 H-32 — Reporter les vues Composants et Séquence dans `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/arc42/06-vue-execution.md`, et le concept de consigne du client dans `docs/architecture/arc42/08-concepts-transverses.md`. Fin : version et date de chaque en-tête incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 5.2 H-32 — Créer `docs/architecture/diagrams/local-generation.md` avec les vues Classes, Activité et Cas d'utilisation. Preuve : `verify --only=mermaid,links`
- [ ] 5.3 H-32 — Décrire l'opération et la route d'un client dans `docs/etude/integration.md` et dans la référence de configuration de `docs/etude/exploitation.md`. Preuve : `verify --only=links`

## 6. Clôture

- [ ] 6.1 H-32 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence GNR a sa preuve ou la nomme manquante. Preuve : `verify --only=traceability`
- [ ] 6.2 H-32 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : liens vers les rapports
- [ ] 6.3 H-32 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

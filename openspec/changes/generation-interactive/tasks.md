# Tasks

## 1. Préalable

- [ ] 1.1 H-34 — Constater que H-32 est livré et qu'ARCH-009 est accepté. Fin : GNR-01 à GNR-10 prouvées ; `local-generation` en vigueur dans `openspec/specs/`. Preuve : `docs/project/TRACEABILITY.md` et `docs/architecture/arc42/09-decisions.md`
- [ ] 1.2 H-34 — Écrire le delta `MODIFIED` de GNR-01 et de GNR-03 pour le champ `messages`, blocs repris en entier depuis `openspec/specs/local-generation/spec.md`. Dépend de : 1.1. Preuve : `openspec validate generation-interactive --strict`
- [x] 1.3 H-34 — Vérifier dans la documentation de l'extension REST déclarée l'écriture d'un flux d'événements. Fin : mécanisme retenu écrit dans la décision D7 du design ; la détection du départ du client, que la documentation ne décrit pas, se prouve par le test de 3.3. Preuve : [décision D7](design.md#decisions), source citée
- [x] 1.4 H-34 — **(manuelle, propriétaire)** Nommer l'application et l'usage qui demandent la conversation ou le flux. Preuve : décision du 25 décembre 2026 dans [l'état du projet](../../../docs/project/STATUS.md#blocages-et-points-ouverts) : « approfondir » de JARVIS

## 2. Contrat

- [ ] 2.1 H-34 — Décrire `messages`, la réponse en flux et ses trois événements dans `docs/api/heimdall.yaml`, avec des exemples valides et invalides dans `docs/api/exemples.json` (DLG-01, DLG-02, DLG-04, DLG-06). Parties : Réception HTTP. Preuve : `verify --only=openapi,rules`

## 3. Passerelle

- [ ] 3.1 H-34 — Porter une conversation dans `GenerationRequest` et ses contrôles dans le domaine (DLG-01, DLG-02, DLG-03). Parties : Génération. Fin : chaque refus a son test et le cas accepté aussi ; le corps reçu par le moteur simulé porte les messages dans l'ordre et une seule instruction. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify`, classes de test vues par `MutationScopeTest`
- [ ] 3.2 H-34 — Ajouter la sortie par fragments à `GenerationPort` et à `OllamaAdapter` (DLG-04, DLG-07). Parties : Moteur et disponibilité. Fin : arrêt normal, arrêt à la longueur, panne après un fragment et échéance ont chacun un test sur moteur simulé. Preuve : même commande
- [ ] 3.3 H-34 — Écrire le flux dans `GenerationResource` et rendre la place à chaque issue (DLG-04, DLG-05, DLG-06, DLG-07, DLG-08). Parties : Réception HTTP, Identité et admission. Fin : un test lit le flux événement par événement ; un refus avant l'inférence rend une réponse ordinaire ; un client qui part libère la place ; un marqueur synthétique est absent du journal, qui contient la ligne de la demande. Preuve : même commande, et `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`
- [ ] 3.4 H-34 — Vérifier l'union des parties touchées : résumés, vecteurs, isolation et génération entière gardent leurs tests verts. Preuve : décomptes des deux commandes

## 4. Mesure

- [ ] 4.1 H-34 — Mesurer sur Ollama réel la durée jusqu'au premier fragment et la durée totale d'un flux, seul puis sous charge mixte. Parties : Banc de mesure. Fin : durées publiées sans contenu ; ce qui n'est pas exécuté est publié indéterminé ; l'échéance de 30 s est confirmée ou signalée au propriétaire dans le rapport. Preuve : `node --test "benchmarks/tests/*.test.mjs"` et rapport dans `docs/benchmarks/h34/`

## 5. Documentation

- [ ] 5.1 H-34 — Reporter les vues Composants et Séquence dans `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/arc42/06-vue-execution.md`. Fin : version et date de chaque en-tête incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 5.2 H-34 — Reporter les vues Classes, États et Activité dans `docs/architecture/diagrams/local-generation.md`. Preuve : `verify --only=mermaid,links`
- [ ] 5.3 H-34 — Décrire dans `docs/etude/integration.md` ce qu'un client doit faire d'un flux : attendre l'événement final, ne pas agir sur un flux tronqué, renvoyer la conversation. Preuve : `verify --only=links`

## 6. Clôture

- [ ] 6.1 H-34 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence DLG a sa preuve ou la nomme manquante. Preuve : `verify --only=traceability`
- [ ] 6.2 H-34 — Mettre à jour `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : liens vers les rapports
- [ ] 6.3 H-34 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

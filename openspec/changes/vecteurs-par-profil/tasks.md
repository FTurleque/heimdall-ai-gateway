# Tasks

## 1. Préalable

- [ ] 1.1 H-36 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail et sur celui qui étend ARCH-006 aux manifestes `embedding`. Preuve : statuts et dates dans `docs/architecture/adr/`
- [ ] 1.2 H-36 — Relever dans Watchtower le champ qui déclare la dimension d'un profil `embedding`, une fois son changement `profil-cerebro` livré. Preuve : section de `docs/etude/integration.md`, avec le commit

## 2. Domaine

- [ ] 2.1 H-36 — Porter la dimension déclarée dans `VectorPolicy` et la contrôler dans `VectorBatch` (VEC-10). Parties : Vecteurs. Fin : VEC-10-S1 à S3 passent sans moteur ; tout ce qui construit une `VectorPolicy` est mis à jour, tests et banc compris ; la mutation qui supprime le refus est détectée. Preuve : `VectorBatchTest`, `EmbedUseCaseTest`, `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`

## 3. Lecture et configuration

- [ ] 3.1 H-36 — Lire un manifeste de type `embedding` dans `ManifestReader` (VEC-11). Parties : Profils et instruction. Dépend de : 1.2. Fin : le cas `embedding-sans-generation` du jeu de contrat de Watchtower est accepté ; un manifeste sans dimension est refusé avec son champ. Preuve : `ManifestReaderTest`
- [ ] 3.2 H-36 — Ajouter `heimdall.vectors.profile-manifest` à `GatewayConfig` et `GatewayFactory` (VEC-11). Parties : Assemblage et configuration. Dépend de : 2.1, 3.1. Fin : VEC-11-S1 à S4 passent ; un cas passant prouve que le démarrage réussit avec un manifeste valide. Preuve : `VectorContractTest`, test de démarrage de même nature que `GenerationStartupTest`
- [ ] 3.3 H-36 — Mettre à jour la référence de configuration. Parties : Déploiement. Preuve : `verify --only=configuration,links`

## 4. Essai sur moteur réel

- [ ] 4.1 H-36 — Servir le même lot par la clé du modèle, puis par un manifeste qui désigne ce modèle, sur Ollama réel. Fin : les deux `signature.id` sont égaux, ou leur écart est expliqué. Preuve : rapport dans `docs/benchmarks/`, sans texte ni vecteur
- [ ] 4.2 H-36 — **(manuelle, propriétaire)** Valider le rapport. Preuve : décision datée dans le rapport

## 5. Clôture

- [ ] 5.1 H-36 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`
- [ ] 5.2 H-36 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/diagrams/local-embeddings.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 5.3 H-36 — Mettre à jour `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 5.4 H-36 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

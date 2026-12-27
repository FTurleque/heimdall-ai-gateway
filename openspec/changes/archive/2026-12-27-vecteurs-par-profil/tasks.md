# Tasks

## 1. Préalable

- [x] 1.1 H-36 — **(manuelle, propriétaire)** Statuer sur ARCH-013. Preuve : ARCH-013 accepté le 27 décembre 2026, l'[index des décisions](../../../../docs/architecture/arc42/09-decisions.md)
- [x] 1.2 H-36 — Consigner le champ qui déclare la dimension d'un profil `embedding` : `vector_dimension`, à la racine, lu dans le jeu de contrat copié sous `prototypes/quarkus-gateway/src/test/resources/contract/`, et l'état de Cerebro (non publié, Watchtower `1302b00`). Preuve : [profil d'embeddings](../../../../docs/etude/integration.md#profil-dembeddings)

## 2. Domaine

- [x] 2.1 H-36 — Porter la dimension déclarée dans `VectorPolicy` et la contrôler dans `VectorBatch` (VEC-10). Parties : Vecteurs. Fin : VEC-10-S1 à S3 passent sans moteur ; tout ce qui construit une `VectorPolicy` est mis à jour, tests et banc compris ; la mutation qui supprime le refus est détectée. Preuve : [`VectorBatchTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorBatchTest.java), [`EmbedUseCaseTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbedUseCaseTest.java), `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`

## 3. Lecture et configuration

- [x] 3.1 H-36 — Lire un manifeste de type `embedding` dans `ManifestReader` (VEC-11). Parties : Profils et instruction. Dépend de : 1.2. Fin : le cas `embedding-sans-generation` du jeu de contrat est accepté par la lecture sans condensé exigé ; un manifeste sans dimension est refusé avec son champ. Preuve : [`ManifestReaderTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ManifestReaderTest.java)
- [x] 3.2 H-36 — Ajouter `heimdall.vectors.profile-manifest` à `GatewayConfig` et `GatewayFactory` (VEC-11). Parties : Assemblage et configuration. Dépend de : 2.1, 3.1. Fin : VEC-11-S1 à S4 passent ; un cas passant prouve que le démarrage réussit avec un manifeste valide. Preuve : [`VectorProfileContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorProfileContractTest.java), [`VectorSettingsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/VectorSettingsTest.java), démarrage refusé : [`VectorProfileStartupTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorProfileStartupTest.java)
- [x] 3.4 H-36 — Appliquer au manifeste `embedding` le statut admis, le condensé et la version minimale (VEC-12). Parties : Vecteurs, Assemblage et configuration. Dépend de : 3.2. Fin : VEC-12-S1 à S4 passent ; aucune inférence n'est comptée par le faux moteur sur un refus. Preuve : [`VectorProfileContractTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/VectorProfileContractTest.java), [`VectorSettingsTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/rest/VectorSettingsTest.java), [`EmbedUseCaseTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/EmbedUseCaseTest.java), [`AvailabilityTest`](../../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AvailabilityTest.java)
- [x] 3.3 H-36 — Mettre à jour la référence de configuration. Parties : Déploiement. Preuve : [exploitation](../../../../docs/etude/exploitation.md#profil-dembeddings), `verify --only=configuration,links`

## 4. Essai sur moteur réel

- [x] 4.1 H-36 — Servir le même lot par la clé du modèle, puis par un manifeste qui désigne ce modèle, sur un Ollama lancé par le banc. Le manifeste est synthétique, écrit hors du dépôt suivi par Git, avec le condensé lu dans le moteur. Fin : les deux `signature.id` sont égaux, ou leur écart est expliqué ; un condensé faux rend 503. Preuve : [rapport H-36](../../../../docs/benchmarks/h36/rapport.md), sans texte ni vecteur

## 5. Clôture

- [x] 5.1 H-36 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), `verify --only=traceability`
- [x] 5.2 H-36 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/diagrams/local-embeddings.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : [vue des blocs](../../../../docs/architecture/arc42/05-vue-blocs.md), [vues des vecteurs](../../../../docs/architecture/diagrams/local-embeddings.md), `verify --only=mermaid,links`
- [x] 5.3 H-36 — Mettre à jour `docs/etude/integration.md`. Preuve : [intégration](../../../../docs/etude/integration.md#profil-dembeddings)
- [x] 5.4 H-36 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : sortie 0 le 27 décembre 2026, quatorze contrôles, [liste des contrôles](../../../../docs/developer/controles.md)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

# Tasks

## 1. Préalable

- [x] 1.1 H-14 — Constater que H-11 et H-12 sont terminés. Preuve : `openspec/changes/archive/2026-12-25-isolation-clients/tasks.md` et `openspec/changes/archive/2026-12-23-contrat-vectoriel/tasks.md`. Constaté le 29 décembre 2026 : les deux changements sont archivés, toutes leurs tâches cochées ; T07 par `ClientIsolationContractTest`, signature de T08 par `VectorContractTest`, sur moteur simulé
- [ ] 1.2 H-14 — Relever la signature de la collection Qdrant, en lecture seule. Reprend les données « Non déterminé » de `docs/benchmarks/m2/releve-partage.md`. Preuve : tableau dans `docs/etude/integration.md`
- [ ] 1.3 H-14 — **(manuelle, propriétaire)** Statuer sur DATA-001, proposé. ARCH-009 est accepté depuis le 25 décembre 2026. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.5 H-14 — Relever, en lecture seule, l'usage des modèles de vision présents dans le moteur de JARVIS. Fin : usage nommé, ou « aucun appel dans le code » avec la recherche faite. Preuve : ligne de `docs/benchmarks/m2/releve-partage.md`, section 2
- [ ] 1.4 H-14 — Configurer la politique vectorielle et un client `vectors` dans le profil d'essai, et qualifier la version d'Ollama déployée. Dépend de : 1.3. Parties : Déploiement. Fin : `POST /v1/vectors` rend 200 et la signature attendue ; sans le droit, 403. Preuve : rapport dans `docs/benchmarks/`

## 2. Intégration, dans le dépôt JARVIS

- [ ] 2.1 H-14 — Faire échouer un lot incomplet (JAR-02). Fin : un lot complet reste écrit en entier. Preuve : PR et test dans JARVIS
- [ ] 2.2 H-14 — Ajouter l'option de vecteurs vers une collection parallèle signée (JAR-01, JAR-03). Fin : T08 réussi. Preuve : PR et tests dans JARVIS
- [ ] 2.3 H-14 — Comparer les signatures avant lecture et écriture (JAR-05). Fin : une signature égale laisse lire et écrire. Preuve : PR et tests dans JARVIS
- [ ] 2.4 H-14 — Envoyer de vrais lots bornés et refuser une page trop longue (JAR-07). Fin : aucun lot au-delà de 32 textes ni de 262 144 octets ; une page de 12 001 points de code échoue explicitement. Preuve : PR et tests dans JARVIS
- [ ] 2.5 H-14 — Laisser en attente un document refusé par 429 ou 503 (JAR-08). Fin : un test par code passager et un test de refus définitif. Preuve : PR et tests dans JARVIS
- [ ] 2.6 H-14 — Ajouter l'option de génération vers `POST /v1/generations` (JAR-03, JAR-06). Dépend de : H-32. Fin : JAR-03-S2 et JAR-06-S1 réussis ; la sonde lit `GET /health/ready`. Preuve : PR et tests dans JARVIS
- [ ] 2.7 H-14 — Retirer du Compose de JARVIS la publication du port 11434 et rendre facultative la dépendance de ses services à son moteur. Fin : JARVIS démarre sans son conteneur Ollama quand les deux options sont actives. Preuve : PR dans JARVIS

## 3. Qualification

- [ ] 3.1 H-14 — Comparer les réponses à des questions de référence entre les deux collections. Fin : mêmes sources, ou écart expliqué. Preuve : rapport dans `docs/benchmarks/`
- [ ] 3.2 H-14 — Relever la charge de JARVIS pendant la réindexation de la collection parallèle et des questions : textes par lot, longueur des textes, lots par heure, attente en file, refus `BUSY` et `QUOTA_EXHAUSTED`. Compteurs et durées seulement, aucun texte. Dépend de : 3.1. Fin : la ligne JARVIS de `docs/benchmarks/m2/releve-partage.md`, section 5, est renseignée ou reste « Non déterminé » avec sa raison ; la révision des valeurs 4 et 600 d'ARCH-008 et l'échéance de R-01 sont soumises au propriétaire. Preuve : relevé et rapport dans `docs/benchmarks/`
- [ ] 3.3 H-14 — Désactiver l'option (JAR-04). Fin : T10 réussi. Preuve : même rapport
- [ ] 3.4 H-14 — Comparer les sources citées par « Approfondir » sur des questions de référence, moteur direct puis passerelle, et rejouer avec la passerelle arrêtée (JAR-06). Dépend de : 2.6. Fin : mêmes sources, ou écart expliqué ; T05 réussi. Preuve : même rapport

## 4. Clôture

- [ ] 4.1 H-14 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 H-14 — Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 4.3 H-14 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/etude/integration.md`, `docs/architecture/diagrams/local-embeddings.md`, arc42 07, documentation de JARVIS. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-14 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

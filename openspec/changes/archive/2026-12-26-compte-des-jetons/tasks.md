# Tasks

## 1. Préalables

- [x] 1.1 H-43 — **(manuelle, propriétaire)** Autoriser l'implémentation et accepter que la première demande d'un usage à longue instruction reçoive 503 (design, D4 et D5). Preuve : décision datée dans `docs/project/STATUS.md`
- [x] 1.2 H-43 — Vérifier sur Ollama réel que `prompt_eval_count` est rendu entier quand l'instruction est déjà en cache, et ce qu'il vaut quand elle dépasse le contexte (PRS-08). Dépend de : 1.1. Parties : Banc de mesure. Fin : comptes relevés sans texte, ou essai publié indéterminé avec sa raison ; un compte incomplet arrête le changement et revient au propriétaire. Preuve : [rapport](../../../../docs/benchmarks/h43/rapport.md) ; compte incomplet au-delà du contexte
- [x] 1.3 H-43 — **(manuelle, propriétaire)** Retenir ou écarter la parade D7. Dépend de : 1.2. Aucun code avant cette décision. Preuve : décision datée dans `docs/project/STATUS.md`

## 2. Règle de la borne

- [x] 2.1 H-43 — Écrire `InputBound` et l'appliquer au résumé et à la génération (PRS-07, PRS-08, PRS-09). Dépend de : 1.3. Parties : Identité et admission. Fin : la borne exacte passe, un octet de plus est refusé, un compte absent rend « mesure requise » ; un modèle `INJECTED` garde son calcul ; la mutation qui supprime chaque refus est détectée. Preuve : `InputBoundTest`, `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`

## 3. Mesure

- [x] 3.1 H-43 — Écrire `OllamaInstructionProbe` : texte fixe, aucune option, condensé comparé avant et après (PRS-08). Dépend de : 1.3. Parties : Moteur et disponibilité. Fin : PRS-08-S3 et S4 passent sur moteur simulé ; un compte absent, nul ou illisible est un échec. Preuve : `OllamaInstructionProbeTest`, `InstructionCountContractTest`
- [x] 3.2 H-43 — Écrire `InstructionMeter` : une mesure à la fois, dans la place active, interrompue à l'arrêt (PRS-09). Dépend de : 3.1. Parties : Identité et admission, Moteur et disponibilité. Fin : PRS-09-S1 et S3 passent sans attente fixe ; la place est rendue après un succès, un échec et une interruption. Preuve : `InstructionMeterTest`
- [x] 3.3 H-43 — Mesurer le profil des résumés quand son préchauffage le demande, puis assembler le tout (PRS-08). Dépend de : 2.1, 3.2. Parties : Moteur et disponibilité, Assemblage et configuration. Fin : la passerelle devient prête avec un profil de résumé à longue instruction ; PRS-08-S1, S2, PRS-09-S2 et S4 passent, en réponse complète et en flux. Preuve : `ModelKeeperTest`, `OllamaInstructionProbeTest`, `InstructionCountContractTest`
- [x] 3.4 H-43 — Inscrire les classes de test sans `@QuarkusTest` dans `targetTests` de `prototypes/quarkus-gateway/pom.xml`. Dépend de : 2.1, 3.2. Preuve : `MutationScopeTest`

## 4. Essai et documentation

- [x] 4.1 H-43 — Essayer sur Ollama réel un usage servi par Brainiac avec un contexte déclaré de 8 192 (PRS-08, PRS-09). Dépend de : 3.3. Parties : Banc de mesure. Fin : compte mesuré, nombre de 503 avant la mesure et de 200 après, condensé réel du runtime ; aucun texte. Preuve : [rapport](../../../../docs/benchmarks/h43/rapport.md#par-la-passerelle)
- [x] 4.2 H-43 — Décrire la mesure, sa ligne de journal et la première réponse 503 dans `docs/etude/exploitation.md` et `docs/etude/integration.md`. Dépend de : 3.3. Preuve : `verify --only=links,privacy`
- [x] 4.3 H-43 — Mettre à jour R-18 dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md` d'après 4.1. Fin : état fondé sur la mesure, jamais sur le seul moteur simulé. Preuve : rapport de 4.1

## 5. Clôture

- [x] 5.1 H-43 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a sa preuve ou son manque nommé. Preuve : `verify --only=traceability`
- [x] 5.2 H-43 — Reporter chaque ligne de « Vues du changement » à sa destination. Fin : version et date des en-têtes incrémentées. Preuve : `verify --only=mermaid,links`
- [x] 5.3 H-43 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

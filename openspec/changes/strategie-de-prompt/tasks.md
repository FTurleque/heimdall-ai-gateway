# Tasks

## 1. Décision

- [x] 1.1 H-20 — Faire accepter ARCH-005 par le propriétaire. Fin : statut accepté. Preuve : [index des décisions](../../../docs/architecture/arc42/09-decisions.md)
- [ ] 1.2 H-20 — Publier `prompt_strategy` dans le contrat des manifestes de Watchtower (décision 0009 de Watchtower). Fin : manifeste d'Alfred déclaré `EMBEDDED`

## 2. Non-régression

- [x] 2.1 H-20 — Enregistrer le corps de référence du résumé avant tout changement (PRS-06). Dépend de : fin de H-10. Preuve : `SummaryReferenceTest` et `prototypes/quarkus-gateway/src/test/resources/reference/`, enregistrés sur le code de `main` (`210046f`)
- [ ] 2.2 H-20 — Écrire les tests de PRS-01 à PRS-05 et PRS-07 sur faux moteur, d'abord en échec. Dépend de : 2.1. Preuve : rapport Surefire

## 3. Réalisation

- [ ] 3.1 H-20 — Appliquer la stratégie dans `domain` et `ollama` (PRS-01 à PRS-05, PRS-07). Dépend de : 2.2. Fin : tous les tests passent, ArchUnit compris
- [ ] 3.2 H-20 — Vérifier sur moteur réel le remplacement du `SYSTEM` par un message `system`. Fin : hypothèse confirmée ou infirmée dans `docs/benchmarks/`

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md` ; chaque exigence a une ligne, les preuves manquantes sont nommées
- [ ] 4.2 Reporter les informations durables du design dans la page indiquée par `## Purpose`
- [ ] 4.3 Exécuter `scripts/foundation/verify` ; sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

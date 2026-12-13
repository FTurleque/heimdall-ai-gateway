## 1. Prérequis et réalisation

H-01 à H-03 sont suivies dans `openspec/changes/m0-evaluation-passerelles/tasks.md`. Cocher 1.1 à 1.3 ici seulement quand les tâches correspondantes y sont closes.

**Suspendu** : ARCH-001 garde Ollama direct. Les tâches 1.4 à 1.8 et 1.10 ne se lancent qu'après un nouvel ADR accepté. H-09 est suivie dans `openspec/changes/controles-ci/tasks.md` : cocher 1.9 quand ce changement est clos.

- [x] 1.1 H-01 — Inventorier versions, licences, corpus et ressources du PC. Manifeste reproductible, poids et prompt figés.
- [x] 1.2 H-02 — Construire le faux moteur et le banc de mesure. Mesures à froid et à chaud séparées, T01 et T05 simulables.
- [x] 1.3 H-03 — Mesurer les quatre chemins et statuer sur ARCH-001. Grille renseignée, échecs visibles, décision de poursuite ou arrêt.
- [ ] 1.4 H-04 — Valider le contrat API et les exemples avec ARGOS. T01 et T03, refus des champs inconnus.
- [ ] 1.5 H-05 — Résoudre le client et appliquer la politique locale. T02 et T06, refus avant toute inférence.
- [ ] 1.6 H-06 — Borner la file, annuler les travaux expirés et exposer la santé. T04, aucun permis perdu.
- [ ] 1.7 H-07 — Brancher le moteur retenu et normaliser les erreurs. T01 et T05 sur simulateur et moteur réel.
- [ ] 1.8 H-08 — Tester le fournisseur ARGOS sous option désactivée par défaut. T05 et T10, preuve de collecte et de retour.
- [ ] 1.9 H-09 — Installer les contrôles CI adaptés à la pile retenue. Rapports bloquants sur PR, essai de défaut volontaire sur branche dédiée.
- [ ] 1.10 H-10 — Qualifier Windows puis Compose. T01–T06 et T10, rapport par profil, ARCH-002 et SEC-001 revus.

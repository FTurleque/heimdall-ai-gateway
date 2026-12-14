# Tasks

## 1. Préalable

- [ ] 1.1 H-12 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui remplace ARCH-001. Fin : deux applications utilisent un même moteur, relevé à l'appui. Preuve : statut et date dans `docs/architecture/adr/`
- [x] 1.2 H-12 — Comparer les vecteurs de deux versions d'Ollama, à modèle égal, sur le corpus synthétique. Fin : composition de la signature tranchée. Preuve : [rapport](../../../docs/benchmarks/m2/signature-vectorielle.md)
- [ ] 1.3 H-12 — **(manuelle, propriétaire)** Réviser DATA-001. Dépend de : 1.2. Texte proposé : `design.md`, « Révision proposée de DATA-001 ». Preuve : statut et date dans l'ADR

## 2. Contrat

- [ ] 2.1 H-12 — Décrire l'opération, la signature et les erreurs dans `docs/api/heimdall.yaml`, avec exemples valides et invalides (VEC-01 à VEC-05). Dépend de : H-04. Source à fusionner : `contrat/vectors.yaml` et `contrat/exemples.json`. Preuve : `verify --only=openapi`

## 3. Réalisation

- [ ] 3.1 H-12 — Étendre le moteur simulé aux vecteurs : vecteur manquant, valeur non finie, mauvaise dimension (VEC-02). Preuve : `benchmarks/tests/`
- [ ] 3.2 H-12 — Réaliser l'opération derrière l'admission existante (VEC-01, VEC-02, VEC-04, VEC-05). Preuve : tests de contrat
- [ ] 3.3 H-12 — Calculer la signature et la joindre à chaque réponse (VEC-03). Fin : T08 réussi. Preuve : test avec deux empreintes de même dimension

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

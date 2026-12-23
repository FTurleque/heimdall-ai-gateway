# Tasks

## 1. Préalable

- [ ] 1.1 H-14 — Livrer H-11 et H-12. Preuve : tâches closes de `isolation-clients` et `contrat-vectoriel`
- [ ] 1.2 H-14 — Relever la signature de la collection Qdrant, en lecture seule. Reprend les données « Non déterminé » de `docs/benchmarks/m2/releve-partage.md`. Preuve : tableau dans `docs/etude/integration.md`

## 2. Intégration, dans le dépôt JARVIS

- [ ] 2.1 H-14 — Faire échouer un lot incomplet (JAR-02). Preuve : PR et test dans JARVIS
- [ ] 2.2 H-14 — Ajouter l'option de vecteurs vers une collection parallèle signée (JAR-01, JAR-03). Fin : T08 réussi. Preuve : PR et tests dans JARVIS

## 3. Qualification

- [ ] 3.1 H-14 — Comparer les réponses à des questions de référence entre les deux collections. Fin : mêmes sources, ou écart expliqué. Preuve : rapport dans `docs/benchmarks/`
- [ ] 3.2 H-14 — Désactiver l'option (JAR-04). Fin : T10 réussi. Preuve : même rapport

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 Reporter les informations durables du design dans `docs/etude/integration.md`. Preuve : page mise à jour
- [ ] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

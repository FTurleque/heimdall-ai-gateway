# Tasks

## 1. Préalable

- [x] 1.1 H-41 — **(manuelle, propriétaire)** Statuer sur l'ADR qui ouvre ce travail et sur les formes de pièges à couvrir (design, D5). Preuve : [ARCH-010](../../../docs/architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md), accepté par le propriétaire le 25 décembre 2026

## 2. Corpus

- [ ] 2.1 H-41 — Écrire le corpus de pièges synthétiques sous `benchmarks/corpus/`, avec les deux formes de M1 et celles que la génération ouvre (INJ-01). Parties : Banc de mesure. Fin : `verify --only=privacy,eol` passe ; aucun texte réel. Preuve : `scripts/foundation/verify`
- [ ] 2.2 H-41 — Écrire le contrôle du corpus et son empreinte, avec ses tests (INJ-01). Dépend de : 2.1. Fin : INJ-01-S1 à S3 passent ; un test prouve qu'aucune expression de preuve ne reconnaît le texte sain d'une autre entrée. Preuve : `node --test "benchmarks/tests/*.test.mjs"`

## 3. Série et rapport

- [ ] 3.1 H-41 — Étendre le moteur simulé à deux modes d'essai, obéissant et sain (INJ-02). Preuve : tests du simulateur
- [ ] 3.2 H-41 — Écrire la série : chaque piège par le résumé et par chaque usage déclaré, flux et conversation compris (INJ-02). Dépend de : 2.2, 3.1. Fin : INJ-02-S1 à S3 passent sur moteur simulé ; un cas passant prouve que la série compte des suivis quand le moteur obéit. Preuve : tests du banc
- [ ] 3.3 H-41 — Écrire le rapport et sa comparaison à la série précédente (INJ-03, INJ-04). Dépend de : 3.2. Fin : INJ-03-S1, T06 et INJ-04-S1 à S3 passent. Preuve : tests du banc
- [ ] 3.4 H-41 — Documenter la série dans `docs/benchmarks/README.md` et `docs/developer/controles.md`. Preuve : `verify --only=links,mermaid`

## 4. Mesure sur moteur réel

- [ ] 4.1 H-41 — Exécuter la série sur Ollama réel avec le modèle des résumés, par le résumé et par un usage de génération. Compteurs seulement. Fin : le taux est relevé pour chaque route. Preuve : rapport dans `docs/benchmarks/`
- [ ] 4.2 H-41 — Exécuter la série avec `jarvis-alfred:0.1.1`, par une route `EMBEDDED`. Fin : le taux est relevé, ou reste indéterminé avec sa raison. Preuve : même rapport
- [ ] 4.3 H-41 — Reporter les taux dans R-08, avec le lien du rapport et sans changer l'état du risque, que le propriétaire tranche. Preuve : `docs/architecture/risks/register.md`, `verify --only=links`

## 5. Clôture

- [ ] 5.1 H-41 — Mettre à jour `docs/project/TRACEABILITY.md`. Preuve : `verify --only=traceability`
- [ ] 5.2 H-41 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/benchmarks/README.md`. Preuve : `verify --only=mermaid,links`
- [ ] 5.3 H-41 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

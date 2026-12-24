# Tasks

## 1. Préalable

- [ ] 1.1 H-11 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui ouvre H-11 et complète ARCH-003. Fin : l'ADR nomme le besoin démontré et son relevé d'usage. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.2 H-11 — Relever l'usage de chaque application et fixer quotas et files. Dépend de : 1.1. Reprend les données « Non déterminé » de `docs/benchmarks/m2/releve-partage.md`. Preuve : valeurs et source dans `docs/benchmarks/`
- [ ] 1.3 H-11 — Écrire les deltas `MODIFIED` de `local-summary` › Admission et de `local-embeddings` › VEC-09 avec ces valeurs, scénarios conservés. Dépend de : 1.2. Preuve : `verify --only=changes,traceability`

## 2. Réalisation

- [ ] 2.1 H-11 — Ajouter le code de quota épuisé au contrat et à ses exemples (ISO-04). Preuve : `verify --only=openapi`
- [ ] 2.2 H-11 — Appliquer le quota par application avant l'attente (ISO-01). Parties : Identité et admission, Assemblage et configuration. Fin : T07 réussi, la seconde application servie, et aucune place prise par le refus. Preuve : test de contrat et mutation du refus détectée
- [ ] 2.3 H-11 — Remplacer la file commune par une file bornée par application, servie à tour de rôle (ISO-02, ISO-03). Parties : Identité et admission. Fin : `QueueCancellationTest` et `ModelKeeperTest` restent verts. Preuve : tests d'admission et rapport PIT

## 3. Qualification

- [ ] 3.1 H-11 — Mesurer une charge mixte avec le banc : un client saturant, un client occasionnel. Fin : le second est servi au tour suivant. Preuve : rapport dans `docs/benchmarks/`

## 4. Clôture

- [ ] 4.1 H-11 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 H-11 — Reporter les informations durables du design dans `docs/architecture/arc42/08-concepts-transverses.md`. Preuve : page mise à jour
- [ ] 4.3 H-11 — Reporter chaque ligne de « Vues du changement » à sa destination : arc42 05, 06 et 08, `docs/architecture/diagrams/local-summary.md`. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-11 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

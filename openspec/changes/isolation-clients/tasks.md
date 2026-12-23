# Tasks

## 1. Préalable

- [ ] 1.1 H-11 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui remplace ARCH-001. Fin : deux applications utilisent un même moteur, relevé à l'appui. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.2 H-11 — Relever l'usage de chaque application et fixer quotas et files. Dépend de : 1.1 et de H-10 (`resume-local`). Reprend les données « Non déterminé » de `docs/benchmarks/m2/releve-partage.md`. Preuve : valeurs et source dans `docs/benchmarks/`

## 2. Réalisation

- [ ] 2.1 H-11 — Ajouter le code de quota épuisé au contrat et à ses exemples (ISO-04). Preuve : `verify --only=openapi`
- [ ] 2.2 H-11 — Appliquer le quota par application avant l'attente (ISO-01). Fin : T07 réussi. Preuve : test de contrat
- [ ] 2.3 H-11 — Remplacer la file commune par une file bornée par application, servie à tour de rôle (ISO-02, ISO-03). Preuve : tests d'admission et rapport PIT

## 3. Qualification

- [ ] 3.1 H-11 — Mesurer une charge mixte avec le banc : un client saturant, un client occasionnel. Fin : le second est servi au tour suivant. Preuve : rapport dans `docs/benchmarks/`

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 Reporter les informations durables du design dans `docs/architecture/arc42/08-concepts-transverses.md`. Preuve : page mise à jour
- [ ] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

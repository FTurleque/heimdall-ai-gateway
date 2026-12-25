# Tasks

## 1. Préalable

- [x] 1.1 H-11 — **(manuelle, propriétaire)** Accepter ARCH-008, qui ouvre H-11 et complète ARCH-003. Fin : l'ADR nomme le besoin et son relevé d'usage. Preuve : [ARCH-008](../../../docs/architecture/adr/ARCH-008-isolation-des-applications.md), Accepté le 25 décembre 2026
- [ ] 1.2 H-11 — Consigner dans `docs/benchmarks/m2/releve-partage.md` les valeurs fixées par ARCH-008 et leur source. Dépend de : 1.1. Fin : la charge non relevée reste « Non déterminé », attribuée à H-13 et à H-14. Preuve : page mise à jour
- [ ] 1.3 H-11 — Vérifier que les deltas `MODIFIED` de `local-summary` › Admission et de `local-embeddings` › VEC-09 portent ces valeurs, scénarios conservés. Dépend de : 1.2. Preuve : `verify --only=changes,traceability`

## 2. Réalisation

- [ ] 2.1 H-11 — Ajouter le code `QUOTA_EXHAUSTED` au contrat et à ses exemples (ISO-04). Preuve : `verify --only=openapi`
- [ ] 2.2 H-11 — Appliquer le quota par application avant l'attente (ISO-01). Parties : Identité et admission, Assemblage et configuration. Fin : T07 réussi, la seconde application servie, et aucune place prise par le refus. Preuve : test de contrat et mutation du refus détectée
- [ ] 2.3 H-11 — Remplacer la file commune par une file bornée par application, servie à tour de rôle (ISO-02, ISO-03). Parties : Identité et admission. Fin : `QueueCancellationTest` et `ModelKeeperTest` restent verts. Preuve : tests d'admission et rapport PIT

## 3. Qualification

- [ ] 3.1 H-11 — Mesurer une charge mixte avec le banc, sur moteur simulé et en boucle locale : un client saturant, un client occasionnel. Fin : le second est servi au tour suivant ; la mesure sur moteur réel est publiée comme indéterminée. Preuve : rapport dans `docs/benchmarks/`

## 4. Clôture

- [ ] 4.1 H-11 — Mettre à jour `docs/project/TRACEABILITY.md`, l'état de R-06 dans `docs/architecture/risks/register.md`, `docs/project/STATUS.md`, `docs/ROADMAP.md`, `docs/etude/backlog.md` et `docs/etude/integration.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 H-11 — Reporter les informations durables du design dans `docs/architecture/arc42/08-concepts-transverses.md`. Preuve : page mise à jour
- [ ] 4.3 H-11 — Reporter chaque ligne de « Vues du changement » à sa destination : arc42 05, 06 et 08, `docs/architecture/diagrams/local-summary.md`. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-11 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

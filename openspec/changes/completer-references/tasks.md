# Tasks

## 1. Décisions

- [ ] 1.1 H-27 — Rédiger un nouvel ADR (préfixe GEN) au statut « Proposé », avec l'exception `gabarit/`, et l'ajouter à l'index (AUD-DOC-05). Preuve : `verify --only=registry,rules,links`
- [ ] 1.2 H-27 — **(manuelle, propriétaire)** Accepter le nouvel ADR et passer GEN-001 à « Remplacé par » son identifiant (AUD-DOC-05). Dépend de : 1.1. Preuve : statuts et dates
- [ ] 1.3 H-27 — Transférer les règles de GEN-001 au nouvel ADR et citer `gabarit/` dans `docs/developer/archgate.md` et `.claude/rules/arc42-architecture.md` (AUD-DOC-05). Dépend de : 1.2. Preuve : `verify --only=registry,rules,types`
- [ ] 1.4 H-27 — Ajouter à l'index la note sur les statuts cités par un ADR figé et corriger le commentaire d'`application.properties` (AUD-DOC-06). Preuve : `docs/architecture/arc42/09-decisions.md`

## 2. Références d'usage

- [ ] 2.1 H-27 — Écrire la référence de configuration dans `docs/etude/exploitation.md` : clés, variables, défauts, fichier des clients, renvoi au contrat pour les codes d'erreur (AUD-DOC-12). Dépend de : H-23, H-25. Preuve : test de couverture des variables
- [ ] 2.2 H-27 — Renommer `docs/benchmarks/README.md` « Banc de mesure », y décrire les scripts de `m2/`, et corriger le libellé du guide du développeur (AUD-DOC-13). Preuve : `verify --only=links`
- [ ] 2.3 H-27 — Retirer la plage de numéros des quatre libellés du backlog (AUD-DOC-11). Preuve : aucune occurrence de « H-01 à H-18 »

## 3. Outillage

- [ ] 3.1 H-27 — Réécrire `.archgate/lint/README.md` en français, sans fichier absent (AUD-DOC-14). Preuve : page mise à jour
- [ ] 3.2 H-27 — Dire dans `.claude/README.md` que `agent-memory/archgate-developer/` appartient à l'agent du plugin Archgate (AUD-DOC-14). Preuve : page mise à jour
- [ ] 3.3 H-27 — **(manuelle)** Constater le rendu des cinq vues C4 sur GitHub et dater le constat dans `docs/architecture/README.md` (AUD-DOC-14). Preuve : page mise à jour

## 4. Clôture

- [ ] 4.1 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

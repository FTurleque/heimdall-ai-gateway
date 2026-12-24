# Tasks

## 1. Préalable

- [ ] 1.1 H-15 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui ouvre H-15 et complète ARCH-003. Fin : l'ADR nomme le besoin démontré. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.2 H-15 — **(manuelle, propriétaire)** Autoriser l'essai et fixer un créneau. Preuve : accord consigné dans le rapport
- [ ] 1.3 H-15 — Relever mémoire, processeur, architecture et espace libre du NAS. Preuve : manifeste anonymisé

## 2. Mesures

- [ ] 2.1 H-15 — Mesurer la passerelle avec moteur simulé. Preuve : rapport dans `docs/benchmarks/`
- [ ] 2.2 H-15 — Mesurer un petit modèle sous mémoire bornée, PC éteint. Dépend de : 2.1. Fin : impact sur les services du NAS consigné. Preuve : même rapport

## 3. Conclusion

- [ ] 3.1 H-15 — Conclure : garder ou abandonner, avec les chiffres. Preuve : rapport
- [ ] 3.2 H-15 — Retirer du NAS tout ce que l'essai a ajouté. Preuve : inventaire avant et après

## 4. Clôture

- [ ] 4.1 H-15 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : aucune ligne ajoutée, ce changement n'a pas d'exigence. Preuve : `verify --only=traceability`
- [ ] 4.2 H-15 — Reporter les informations durables du design dans `docs/etude/exploitation.md`. Preuve : page mise à jour
- [ ] 4.3 H-15 — Reporter chaque ligne de « Vues du changement » à sa destination : rapport de `docs/benchmarks/`, `docs/etude/exploitation.md`, et arc42 07 si le profil est retenu. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-15 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

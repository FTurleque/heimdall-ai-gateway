# Tasks

## 1. Préalable

- [ ] 1.1 H-15 — **(manuelle, propriétaire)** Accepter un nouvel ADR qui remplace ARCH-001. Fin : deux applications utilisent un même moteur, relevé à l'appui. Preuve : statut et date dans `docs/architecture/adr/`
- [ ] 1.2 H-15 — **(manuelle, propriétaire)** Autoriser l'essai et fixer un créneau. Preuve : accord consigné dans le rapport
- [ ] 1.3 H-15 — Relever mémoire, processeur, architecture et espace libre du NAS. Preuve : manifeste anonymisé

## 2. Mesures

- [ ] 2.1 H-15 — Mesurer la passerelle avec moteur simulé. Dépend de : H-10 (`resume-local`). Preuve : rapport dans `docs/benchmarks/`
- [ ] 2.2 H-15 — Mesurer un petit modèle sous mémoire bornée, PC éteint. Dépend de : 2.1. Fin : impact sur les services du NAS consigné. Preuve : même rapport

## 3. Conclusion

- [ ] 3.1 H-15 — Conclure : garder ou abandonner, avec les chiffres. Preuve : rapport
- [ ] 3.2 H-15 — Retirer du NAS tout ce que l'essai a ajouté. Preuve : inventaire avant et après

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 Reporter les informations durables du design dans `docs/etude/exploitation.md`. Preuve : page mise à jour
- [ ] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

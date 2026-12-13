# Tasks

## 1. Préalable

- [ ] 1.1 H-17 — Livrer H-16. Fin : T06 et T09 réussis. Preuve : tâches closes d'`acces-distant`
- [ ] 1.2 H-17 — Comparer les fournisseurs et proposer un ADR. Fin : conditions de conservation et plafonds relevés avec leur date. Preuve : ADR dans `docs/architecture/adr/`
- [ ] 1.3 H-17 — **(manuelle, propriétaire)** Choisir le fournisseur, créer le compte, fixer son plafond et le montant de la campagne. Preuve : décision dans l'ADR

## 2. Réalisation

- [ ] 2.1 H-17 — Écrire l'adaptateur et le tarif versionné (RMT-01, RMT-02, RMT-03). Preuve : tests sur fournisseur simulé
- [ ] 2.2 H-17 — Vérifier l'absence de la clé dans toutes les sorties (RMT-05). Preuve : test à clé sentinelle
- [ ] 2.3 H-17 — Écrire la commande de rapprochement (RMT-04). Preuve : test avec un écart volontaire

## 3. Qualification

- [ ] 3.1 H-17 — **(manuelle, propriétaire)** Lancer la campagne réelle sur corpus synthétique. Fin : dépense inférieure au montant fixé. Preuve : rapport dans `docs/benchmarks/`
- [ ] 3.2 H-17 — Rapprocher la campagne du relevé. Fin : écart nul ou expliqué. Preuve : même rapport

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 Reporter les informations durables du design dans `docs/etude/exploitation.md`. Preuve : page mise à jour
- [ ] 4.3 Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

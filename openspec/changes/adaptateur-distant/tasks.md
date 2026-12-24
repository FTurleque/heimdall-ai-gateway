# Tasks

## 1. Préalable

- [ ] 1.1 H-17 — Livrer H-16. Fin : T06 et T09 réussis, partie M3 de SEC-001 acceptée. Preuve : tâches closes d'`acces-distant`
- [ ] 1.2 H-17 — Comparer les fournisseurs et proposer un ADR. Fin : conditions de conservation et plafonds relevés avec leur date. Preuve : ADR dans `docs/architecture/adr/`
- [ ] 1.3 H-17 — **(manuelle, propriétaire)** Choisir le fournisseur, créer le compte, fixer son plafond et le montant de la campagne. Preuve : décision dans l'ADR

## 2. Réalisation

- [ ] 2.1 H-17 — Écrire l'adaptateur et le tarif versionné (RMT-01, RMT-02, RMT-03). Parties : Moteur et disponibilité, Assemblage et configuration. Fin : un modèle avec tarif part une fois, un modèle sans tarif jamais. Preuve : tests sur fournisseur simulé et `ArchitectureTest` étendu
- [ ] 2.2 H-17 — Vérifier l'absence de la clé dans toutes les sorties (RMT-05). Fin : le fournisseur simulé a bien reçu la clé, aucune sortie ne la contient. Preuve : test à clé sentinelle
- [ ] 2.3 H-17 — Écrire la commande de rapprochement (RMT-04). Preuve : test avec un écart volontaire, puis sans écart

## 3. Qualification

- [ ] 3.1 H-17 — **(manuelle, propriétaire)** Lancer la campagne réelle sur corpus synthétique. Fin : dépense inférieure au montant fixé. Preuve : rapport dans `docs/benchmarks/`
- [ ] 3.2 H-17 — Rapprocher la campagne du relevé. Fin : écart nul ou expliqué. Preuve : même rapport

## 4. Clôture

- [ ] 4.1 H-17 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence a une ligne, les preuves manquantes sont nommées. Preuve : `verify --only=traceability`
- [ ] 4.2 H-17 — Reporter les informations durables du design dans `docs/etude/exploitation.md`. Preuve : page mise à jour
- [ ] 4.3 H-17 — Reporter chaque ligne de « Vues du changement » à sa destination : arc42 03, 05, 06 et 07, `docs/architecture/diagrams/remote-provider.md`. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.4 H-17 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

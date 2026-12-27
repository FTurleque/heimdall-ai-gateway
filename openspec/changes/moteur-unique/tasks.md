# Tasks

## 1. Préalable

- [x] 1.1 H-33 — **(manuelle, propriétaire)** Statuer sur ARCH-009. Preuve : ARCH-009 accepté le 25 décembre 2026, [index des décisions](../../../docs/architecture/arc42/09-decisions.md)
- [x] 1.2 H-33 — Livrer `profil-de-reference` : version du moteur, clients, profil partagé et charge synthétique. Preuve : MOT-02, MOT-06 et MOT-07 dans la [matrice](../../../docs/project/TRACEABILITY.md), [rapport](../../../docs/benchmarks/h33/rapport.md)

## 3. Qualification commune

- [ ] 3.1 H-33 — Suivre la PR d'ARGOS qui route ses sept tâches et retire le repli vers son moteur (MOT-03). Fin : tests d'ARGOS verts ; recette avec passerelle et modèle réels. Preuve : PR dans le dépôt d'ARGOS et rapport dans `docs/benchmarks/h33/`
- [ ] 3.2 H-33 — Rejouer la charge mixte de MOT-07 avec les demandes de référence des trois applications. Dépend de : 3.1, H-13, H-14. Fin : attente et refus publiés par application, comparés au relevé synthétique. Preuve : rapport dans `docs/benchmarks/h33/`
- [ ] 3.4 H-33 — Rejouer T05 pour les trois applications, passerelle arrêtée (MOT-04). Dépend de : 3.1, H-13, H-14. Fin : chaque application continue sans IA ; une application non essayée est publiée indéterminée. Preuve : même rapport
- [ ] 3.5 H-33 — Rejouer T10 pour une application pendant que les deux autres restent servies (MOT-05). Dépend de : 3.4. Preuve : même rapport

## 4. Retrait des moteurs embarqués

- [ ] 4.1 H-33 — **(manuelle, propriétaire)** Décider, application par application, le retrait de son moteur embarqué, selon la vue « Le moteur embarqué peut-il être retiré ? ». Preuve : décision dans le dépôt de l'application
- [ ] 4.2 H-33 — Relever de nouveau les moteurs du poste (MOT-01). Dépend de : 4.1. Fin : un seul processus Ollama ; une application non retirée est nommée avec sa raison. Preuve : relevé daté dans `docs/benchmarks/h33/`

## 5. Documentation

- [ ] 5.1 H-33 — Reporter les vues Contexte et Déploiement dans `docs/architecture/arc42/03-contexte-perimetre.md` et `docs/architecture/arc42/07-vue-deploiement.md`. Fin : version et date de chaque en-tête incrémentées ; mêmes noms d'éléments qu'en §5 et §6. Preuve : `verify --only=mermaid,links`
- [ ] 5.2 H-33 — Reporter les vues Composants, Séquence, États et Activité dans `docs/etude/integration.md` et `docs/etude/exploitation.md`. Preuve : `verify --only=mermaid,links`
- [ ] 5.3 H-33 — Mettre à jour `docs/architecture/arc42/11-risques-dette.md` et `docs/architecture/risks/register.md` : point de passage unique, mémoire du GPU, R-01 et R-11. Preuve : `verify --only=links`

## 6. Clôture

- [ ] 6.1 H-33 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence de ce changement, MOT-01, MOT-03, MOT-04 et MOT-05, a sa preuve ou la nomme manquante. Preuve : `verify --only=traceability`
- [ ] 6.2 H-33 — Mettre à jour `docs/project/STATUS.md`, `docs/ROADMAP.md` et `docs/etude/backlog.md`. Preuve : liens vers les rapports
- [ ] 6.3 H-33 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

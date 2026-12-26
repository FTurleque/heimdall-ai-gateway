# Tasks

## 1. Préalable

- [x] 1.1 H-33 — **(manuelle, propriétaire)** Statuer sur ARCH-009. Preuve : ARCH-009 accepté le 25 décembre 2026, [index des décisions](../../../docs/architecture/arc42/09-decisions.md)
- [ ] 1.2 H-33 — Livrer H-32 (`generation-locale`). Fin : GNR-01 à GNR-10 prouvées sur moteur simulé. Preuve : tâches closes de `generation-locale`
- [ ] 1.3 H-33 — Relever, en lecture seule, les moteurs en service sur le poste : processus, version, modèles installés, port publié, application appelante. Fin : chaque moteur a une ligne ; une donnée absente se lit « Non déterminé ». Preuve : relevé daté dans `docs/benchmarks/h33/`

## 2. Moteur et passerelle

- [ ] 2.1 H-33 — **(manuelle, propriétaire)** Choisir la version d'Ollama unique et autoriser l'installation des modèles requis. Preuve : décision datée dans le relevé de 1.3
- [ ] 2.2 H-33 — Qualifier la version choisie sur les témoins vectoriels (DATA-001, proposé). Dépend de : 2.1. Fin : cosinus minimal publié pour chaque texte ; version déclarée équivalente ou non. Preuve : rapport dans `docs/benchmarks/h33/`
- [ ] 2.3 H-33 — Décrire le profil de référence et son fichier des clients dans `docs/etude/exploitation.md`, jetons fictifs, avec le statut admis `experimental` (MOT-01, MOT-02 ; design, D8). Parties : Déploiement. Fin : les trois clients y figurent avec leurs seules opérations. Preuve : `verify --only=links,privacy`
- [ ] 2.4 H-33 — Essayer, depuis un conteneur, l'accès direct au moteur natif par `host.docker.internal`, puis l'accès à la passerelle. Fin : la passerelle répond ; l'issue de l'accès direct est publiée, réussie, refusée ou indéterminée, et reportée dans `docs/architecture/risks/register.md` si elle réussit. Preuve : rapport dans `docs/benchmarks/h33/`
- [ ] 2.6 H-33 — Installer une fois dans le moteur unique le profil publié par Watchtower, puis le désigner par les routes de deux applications (MOT-06). Dépend de : 1.2, 2.1. Parties : Déploiement, Banc de mesure. Fin : deux jetons servis par le même profil ; le moteur en liste un seul exemplaire, à la version du manifeste ; une route vers un profil absent rend 503 sans gêner les autres. Preuve : rapport dans `docs/benchmarks/h33/`
- [ ] 2.5 H-33 — Rejouer avec les trois jetons une opération permise et une opération interdite (MOT-02). Parties : Banc de mesure. Fin : 200 pour la première, 403 pour la seconde, pour chaque application. Preuve : `node --test "benchmarks/tests/*.test.mjs"` et rapport

## 3. Qualification commune

- [ ] 3.1 H-33 — Suivre la PR d'ARGOS qui route ses sept tâches et retire le repli vers son moteur (MOT-03). Fin : tests d'ARGOS verts ; recette avec passerelle et modèle réels. Preuve : PR dans le dépôt d'ARGOS et rapport dans `docs/benchmarks/h33/`
- [ ] 3.2 H-33 — Mesurer la charge mixte sur le moteur réel : résumés d'ARGOS, lots de vecteurs et générations en même temps. Fin : attente en file et refus publiés par application ; la révision des valeurs 4 et 600 d'ARCH-008 est soumise au propriétaire. Preuve : rapport dans `docs/benchmarks/h33/`
- [ ] 3.3 H-33 — Mesurer la durée d'un changement de modèle entre résumé, vecteurs et génération, et la mémoire occupée. Fin : durées publiées, à froid et à chaud ; dépassement de l'échéance de 30 s signalé. Preuve : même rapport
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

- [ ] 6.1 H-33 — Mettre à jour `docs/project/TRACEABILITY.md`. Fin : chaque exigence MOT, de MOT-01 à MOT-06, a sa preuve ou la nomme manquante. Preuve : `verify --only=traceability`
- [ ] 6.2 H-33 — Mettre à jour `docs/project/STATUS.md`, `docs/ROADMAP.md` et `docs/etude/backlog.md`. Preuve : liens vers les rapports
- [ ] 6.3 H-33 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

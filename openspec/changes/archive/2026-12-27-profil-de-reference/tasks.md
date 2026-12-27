# Tasks

## 1. Relevé du poste

- [x] 1.1 H-33 — Relever, en lecture seule, les moteurs en service sur le poste : version, modèles, port publié, application appelante. Parties : Déploiement. Fin : chaque moteur a une ligne ; une donnée absente se lit « Non déterminé ». Preuve : [relevé](../../../../docs/benchmarks/h33/releve-moteurs.md)
- [x] 1.2 H-33 — Comparer les vecteurs témoins de `nomic-embed-text` entre l'Ollama installé et l'image 0.40.21 déjà présente. Parties : Banc de mesure. Fin : cosinus minimal publié pour chaque texte, différence de système nommée ; sans le modèle, résultat indéterminé. Preuve : [vecteurs selon la version](../../../../docs/benchmarks/h33/rapport.md#vecteurs-selon-la-version)

## 2. Profil de référence

- [x] 2.1 H-33 — Décrire le profil et son fichier des clients dans `docs/etude/exploitation.md`, jetons fictifs, statut admis `experimental`, `OLLAMA_NO_CLOUD=1` (MOT-02). Parties : Déploiement. Fin : les trois clients y figurent avec leurs seules opérations. Preuve : [clients du profil](../../../../docs/etude/exploitation.md#clients-du-profil-de-référence), `verify --only=links,privacy,configuration`

## 3. Essais

- [x] 3.1 H-33 — Écrire `benchmarks/h33.mjs`, ses fonctions réutilisables dans `benchmarks/src/` et leurs tests sur moteur simulé. Parties : Banc de mesure. Fin : un modèle ou un manifeste absent donne un résultat indéterminé, sans téléchargement. Preuve : [`reference.test.mjs`](../../../../benchmarks/tests/reference.test.mjs), [`equivalence.test.mjs`](../../../../benchmarks/tests/equivalence.test.mjs), 225 tests du banc sur 225
- [x] 3.2 H-33 — Rejouer avec les trois jetons une opération permise et une opération interdite (MOT-02). Dépend de : 3.1. Fin : 200 pour la première, 403 pour la seconde, pour chaque client. Preuve : [droits](../../../../docs/benchmarks/h33/rapport.md#droits)
- [x] 3.3 H-33 — Servir un même profil de Watchtower par les routes de deux clients, puis une route vers un profil absent (MOT-06). Dépend de : 3.1. Fin : deux 200, un seul exemplaire dans la liste du moteur, 503 pour le profil absent sans gêner les autres. Preuve : [profil partagé](../../../../docs/benchmarks/h33/rapport.md#profil-partagé)
- [x] 3.4 H-33 — Essayer, depuis un conteneur éphémère d'une image déjà présente, l'accès à la passerelle puis au moteur par `host.docker.internal`. Dépend de : 3.1. Fin : chaque issue est publiée, réussie, refusée ou indéterminée ; un accès direct réussi est reporté dans `docs/architecture/risks/register.md`. Preuve : [accès depuis un conteneur](../../../../docs/benchmarks/h33/rapport.md#accès-depuis-un-conteneur), [R-19](../../../../docs/architecture/risks/register.md#r-19)
- [x] 3.5 H-33 — Mesurer la charge commune des trois clients sur moteur réel (MOT-07). Dépend de : 3.1. Fin : MOT-07-S1 observé. Preuve : [charge commune](../../../../docs/benchmarks/h33/rapport.md#charge-commune)
- [x] 3.6 H-33 — Mesurer le changement de modèle entre résumé, vecteurs et génération, à froid et à chaud, et la mémoire occupée (MOT-07). Dépend de : 3.1. Fin : MOT-07-S2 observé. Preuve : [changements de modèle](../../../../docs/benchmarks/h33/rapport.md#changements-de-modèle)

## 4. Documentation et clôture

- [x] 4.1 H-33 — Reporter les vues à leur destination : `docs/architecture/arc42/07-vue-deploiement.md` et `docs/etude/exploitation.md`. Fin : version et date de l'en-tête arc42 incrémentées. Preuve : [vue de déploiement](../../../../docs/architecture/arc42/07-vue-deploiement.md#profil-de-référence-partagé), [exploitation](../../../../docs/etude/exploitation.md#clients-du-profil-de-référence), `verify --only=mermaid,links`
- [x] 4.2 H-33 — Mettre à jour R-11, R-16 et R-17 dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md` avec les mesures, sans clore un risque. Preuve : [registre](../../../../docs/architecture/risks/register.md#r-11), `verify --only=links`
- [x] 4.3 H-33 — Mettre à jour `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Preuve : [matrice](../../../../docs/project/TRACEABILITY.md), [état](../../../../docs/project/STATUS.md), [backlog](../../../../docs/etude/backlog.md), `verify --only=traceability,links`
- [x] 4.4 H-33 — Exécuter `scripts/foundation/verify`. Fin : sortie 0. Preuve : sortie 0 le 27 décembre 2026, quatorze contrôles, [liste des contrôles](../../../../docs/developer/controles.md)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

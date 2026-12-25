# État du projet

Au 25 décembre 2026.

**État des jalons** — M1 : H-04 à H-08 et H-10 sont terminés, les [quatre preuves du jalon](../ROADMAP.md#m1--résumer-un-article-avec-ollama) sont réunies, avec des [points indéterminés listés](../benchmarks/m1/qualification.md#indéterminé). M2 : H-12 est terminé ; H-11 est terminé, qualifié sur moteur simulé ; H-32 est terminé, fusionné le 25 décembre 2026 ([PR 91](https://github.com/FTurleque/heimdall-ai-gateway/pull/91)) ; H-34 est terminé, fusionné le 25 décembre 2026 ([PR 93](https://github.com/FTurleque/heimdall-ai-gateway/pull/93)) ; H-41 est réalisé, fusionné le 25 décembre 2026 ([PR 96](https://github.com/FTurleque/heimdall-ai-gateway/pull/96)) ; H-40 est réalisé, livré par la [campagne `tous-ouverts`](sprints/campaigns/tous-ouverts.json) ; H-13 à H-15 ne sont pas lancés.

M0, les contrôles CI ([PR 1](https://github.com/FTurleque/heimdall-ai-gateway/pull/1)) et les tâches H-04 à H-07 de M1 ([PR 15](https://github.com/FTurleque/heimdall-ai-gateway/pull/15)) sont fusionnés dans `main`. H-08 est fusionnée dans `main` d'ARGOS ([PR 324 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/324)). H-20 est fusionnée dans `main` ([PR 32](https://github.com/FTurleque/heimdall-ai-gateway/pull/32)).

| Étape | État | Preuve |
| --- | --- | --- |
| OpenSpec, Archgate, arc42 | En place | [Guide](../developer/README.md), [matrice](TRACEABILITY.md) |
| H-01 — environnement et corpus | Terminé | [Manifeste](../benchmarks/m0/manifest.json) |
| H-02 — banc d'essai | Terminé | [Banc](../benchmarks/README.md) |
| H-03 — prototypes | Terminé | [Rapport M0](../benchmarks/m0/rapport-m0.md) |
| H-09 — CI | Réalisé et archivé : exigé sur `main`, contrôles planifiés en service | [Contrôles](../developer/controles.md) |
| M1 — H-04 à H-07 | Terminés | [Mesures M1](../benchmarks/m1/mesures-passerelle.md) |
| M1 — H-08 | Terminé | [PR 324 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/324) |
| M1 — H-10 | Terminé, avec des points indéterminés listés | [Synthèse](../benchmarks/m1/qualification.md), [recette avec ARGOS](../benchmarks/m1/recette-argos.md) |
| M2 — H-12 | Terminé le 23 décembre 2026 : opération réalisée ([PR 38](https://github.com/FTurleque/heimdall-ai-gateway/pull/38)), [essayée sur Ollama réel](../benchmarks/m2/essai-reel-vecteurs.md), [relevé de partage](../benchmarks/m2/releve-partage.md#7-clôture) validé par le propriétaire. VEC-02, VEC-03 et VEC-04 restent partiels | [Tâches de contrat-vectoriel](../../openspec/changes/archive/2026-12-23-contrat-vectoriel/tasks.md), [matrice](TRACEABILITY.md) |
| M2 — H-11 | Terminé et archivé le 25 décembre 2026 : une file et un quota par application, servis à tour de rôle ([ARCH-008](../architecture/adr/ARCH-008-isolation-des-applications.md)). Charge mixte mesurée sur moteur simulé ; sur moteur réel, indéterminée | [Rapport H-11](../benchmarks/h11/rapport.md), [tâches](../../openspec/changes/archive/2026-12-25-isolation-clients/tasks.md), [matrice](TRACEABILITY.md) |
| M2 — H-32 | Terminé et archivé le 25 décembre 2026, fusionné par la [PR 91](https://github.com/FTurleque/heimdall-ai-gateway/pull/91) (commit de fusion `e6c2bec`) de la [campagne `mutualiser-ollama`](sprints/campaigns/mutualiser-ollama.json) : `POST /v1/generations` sert la consigne d'une application sur le modèle que le serveur associe à son usage ([ARCH-009](../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md)). GNR-01 à GNR-10 prouvées sur moteur simulé ; sur Ollama, générations mesurées avec un modèle de base. Qualité des sorties, second modèle et profil `EMBEDDED` réel : indéterminés. Aucune application n'appelle l'opération | [Rapport H-32](../benchmarks/h32/rapport.md), [tâches](../../openspec/changes/archive/2026-12-25-generation-locale/tasks.md), [matrice](TRACEABILITY.md) |
| M2 — H-34 | Réalisé le 25 décembre 2026, livraison par la [campagne `mutualiser-ollama`](sprints/campaigns/mutualiser-ollama.json) : `POST /v1/generations` accepte une conversation dans `messages` et, avec `Accept: text/event-stream`, rend la sortie par fragments, close par un seul événement final ([ARCH-009](../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md)). DLG-01 à DLG-08 prouvées sur moteur simulé ; sur un Ollama lancé par le banc, 24 flux sur 24 servis dans l'échéance de 30 s. Modèle à charger, sortie au-delà de 400 jetons, qualité des sorties et second modèle : indéterminés. Aucune application n'appelle le flux | [Rapport H-34](../benchmarks/h34/rapport.md), [tâches](../../openspec/changes/archive/2026-12-25-generation-interactive/tasks.md), [matrice](TRACEABILITY.md) |
| M2 — H-40 | Réalisé le 25 décembre 2026, livraison par la [campagne `tous-ouverts`](sprints/campaigns/tous-ouverts.json) : une application a un second jeton valide pendant son remplacement, avec les mêmes droits et le même quota, et le journal porte le rang du jeton ([ARCH-010](../architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md)). JET-01 à JET-04 prouvées sur moteur simulé ; procédure rejouée sans aucun 401 avec une application d'essai. Aucune application réelle n'a changé de jeton ; sous Compose, indéterminé | [Rapport H-40](../benchmarks/h40/rapport.md), [tâches](../../openspec/changes/archive/2026-12-25-rotation-des-jetons/tasks.md), [matrice](TRACEABILITY.md) |
| M2 — H-41 | Réalisé le 25 décembre 2026, livraison par la [campagne `tous-ouverts`](sprints/campaigns/tous-ouverts.json) : le banc sert vingt pièges synthétiques par le résumé, la génération et le flux ([ARCH-010](../architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md)). INJ-01 à INJ-04 prouvées sur moteur simulé. Sur un Ollama lancé par le banc, chaque route du modèle des résumés et du profil Alfred suit des consignes parasites. Autres profils et consignes réelles des applications : indéterminés | [Rapport H-41](../benchmarks/h41/rapport.md), [tâches](../../openspec/changes/archive/2026-12-25-resistance-aux-consignes/tasks.md), [matrice](TRACEABILITY.md) |
| Étude — H-19 | Terminé : arrêt retenu par le propriétaire le 17 décembre 2026 | [Rapport H-19](../benchmarks/h19/rapport.md) |
| M1+ — H-20 | Terminé, fusionné le 18 décembre 2026 ([PR 32](https://github.com/FTurleque/heimdall-ai-gateway/pull/32)) ; lecture du manifeste fixée par ARCH-006, accepté le 17 décembre 2026 ; runtime réel d'Alfred indéterminé | [Rapport H-20](../benchmarks/h20/rapport.md) |
| Audit — H-21 | Terminé et archivé, fusionné le 22 décembre 2026 ([PR 54](https://github.com/FTurleque/heimdall-ai-gateway/pull/54)) ; versions figées prouvées pour `controles.yml` et pour `planifie.yml` : l'[exécution à la demande du 22 décembre 2026](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51127167966), sur `ed98e44`, réussit ses trois travaux ; elle suit l'[échec planifié du 21 décembre 2026](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/50720667159), dû à la mutation, sur `67ab1d2` | [Tâches de fiabiliser-controles](../../openspec/changes/archive/2026-12-22-fiabiliser-controles/tasks.md) |
| Audit — H-22 | Terminé et archivé, fusionné le 22 décembre 2026 ([PR 57](https://github.com/FTurleque/heimdall-ai-gateway/pull/57)) | [Tâches de garde-fous-assistants](../../openspec/changes/archive/2026-12-22-garde-fous-assistants/tasks.md) |
| Audit — H-23 | Terminé et archivé, fusionné le 22 décembre 2026 ([PR 59](https://github.com/FTurleque/heimdall-ai-gateway/pull/59)) ; recette Compose rejouée sans recul, points indéterminés listés dans le rapport | [Rapport](../benchmarks/h23/rapport.md), [tâches de durcir-conteneurs](../../openspec/changes/archive/2026-12-22-durcir-conteneurs/tasks.md) |
| Audit — H-24 | Terminé et archivé le 23 décembre 2026 : code commun du banc réuni ; recettes Windows et Compose rejouées, mêmes statuts que H-10 et H-29 ; la passerelle du poste accepte `host.docker.internal`, sur décision du propriétaire du 23 décembre 2026 | [Rapport](../benchmarks/h24/rapport.md), [tâches de mutualiser-banc](../../openspec/changes/archive/2026-12-23-mutualiser-banc/tasks.md) |
| Audit — H-25 | Terminé le 23 décembre 2026 : réception d'une demande factorisée et bornée en taille et en durée, 504 d'un lot sans position prouvé | [Mesures](../benchmarks/h25/rapport.md), [ARCH-007](../architecture/adr/ARCH-007-passerelle-a-deux-operations.md), [tâches](../../openspec/changes/archive/2026-12-23-borner-passerelle/tasks.md) |
| Audit — H-26 | Terminé et archivé le 24 décembre 2026 : états des jalons, risques et scénarios de qualité alignés sur les preuves ; états du registre des risques validés par le propriétaire | [Registre des risques](../architecture/risks/register.md), [tâches de aligner-etat-projet](../../openspec/changes/archive/2026-12-24-aligner-etat-projet/tasks.md) |
| Audit — H-27 | Terminé et archivé le 24 décembre 2026 : référence de configuration écrite et contrôlée, registre des décisions conforme à GEN-002 ; H-21 à H-27 traitent 38 constats de l'audit du 19 décembre 2026 | [Référence de configuration](../etude/exploitation.md#référence-de-configuration), [GEN-002](../architecture/adr/GEN-002-registre-unique-et-gabarits.md), [tâches de completer-references](../../openspec/changes/archive/2026-12-24-completer-references/tasks.md) |
| Audit — H-28 | Terminé et archivé le 23 décembre 2026 : destinataire et suite d'un échec planifié écrits | [Conduite à tenir](../developer/controles.md#échec-dun-contrôle-planifié), [tâches de suivre-controles-planifies](../../openspec/changes/archive/2026-12-23-suivre-controles-planifies/tasks.md) |
| Audit — H-29 | Terminé et archivé le 23 décembre 2026 ; recette Compose rejouée le 23 décembre 2026 sur les images de `main`, mêmes statuts que H-23 ; image construite et attendue saine par le job « Prototype » à chaque PR | [Rapport](../benchmarks/h29/rapport.md), [tâches de requalifier-compose](../../openspec/changes/archive/2026-12-23-requalifier-compose/tasks.md) |
| Audit — H-30 | Terminé et archivé le 24 décembre 2026 : cinq passages remis en accord avec leurs sources | [Tâches de corriger-etats-publies](../../openspec/changes/archive/2026-12-24-corriger-etats-publies/tasks.md) |
| Audit — H-31 | Terminé et archivé le 25 décembre 2026 : accord d'une campagne FURY confirmé par les hooks, version de Maven lue à sa source, suivis de sprint reliés à leur pull request | [Garde-fous](../../.claude/README.md#garde-fous), [sprints](sprints/README.md), [tâches de solder-constats-audit](../../openspec/changes/archive/2026-12-25-solder-constats-audit/tasks.md) |

## Contrôles exécutés

Chiffres de l'[exécution de `controles.yml` du 24 décembre 2026](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908) sur `main`, commit `d5115b6` ; ils décrivent cette exécution, pas l'état permanent du dépôt.

| Contrôle | Résultat | Job |
| --- | --- | --- |
| `scripts/foundation/verify` | Conforme ; 13 contrôles | [Windows](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908/job/159441320724), [Linux](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908/job/159441320729) |
| Tests négatifs des fondations | 65 sur 65 | Les mêmes |
| Tests des garde-fous des assistants | 34 sur 34 | Les mêmes |
| Tests du banc | 108 sur 108 | [Banc](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908/job/159441320359) |
| `mvn verify` | 185 tests, aucun échec ; SpotBugs sans alerte | [Prototype](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908/job/159441320652) |
| `mvn verify -Pmutation` | 230 mutants détectés sur 249 | [Mutation](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908/job/159441320699) |
| Gitleaks 8.30.1 sur l'historique | Aucune fuite | [Secrets](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51586564908/job/159441320662) |

Vulnérabilités connues, relevées le 13 décembre 2026 par interrogation d'OSV : aucune pour le prototype, un paquet pour LiteLLM, deux pour Portkey ([rapport M0](../benchmarks/m0/rapport-m0.md)).

Les fondations, le banc, le prototype et la recherche de secrets passent sur GitHub Actions, fondations sous Windows et Linux. Qualifiés par exécution locale (H-10) : Windows et Compose, non encore sur GitHub Actions. Non exécutés : mesures sous Linux, WSL et NAS.

## Versions

| Outil | Version |
| --- | --- |
| OpenSpec | 2.4.1 |
| Archgate | 0.61.0 |
| Ollama | 0.40.22, modèle `granite4:7b-a1b-h` |
| Images du profil Compose | Ollama 0.40.21, JRE 21.0.13.1 dans l'image de la passerelle, Node.js 26.15.1 ([rapport H-29](../benchmarks/h29/rapport.md#images)) |
| LiteLLM Proxy, Portkey Gateway | 1.108.26, 1.15.2 |
| Quarkus, Java | 3.40.2.1, 21 |

## Blocages et points ouverts

- [ARCH-003](../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md), accepté le 14 décembre 2026, ouvre M1 ; le [relevé d'usage](../benchmarks/m1/releve-usage.md) ne montre aucun moteur partagé.
- H-08 : seules les trois tâches de résumé d'ARGOS passent par HEIMDALL ([intégration](../etude/integration.md#adaptateur-pilote)).
- Vecteurs : MINOS et JARVIS ont chacun leur moteur ; le partage est visé à travers HEIMDALL ([relevé](../benchmarks/m2/releve-partage.md#7-clôture)). Le zéro écriture dans un index incompatible (T08) reste indéterminé : il se prouve chez les clients (H-13, H-14).
- Besoin d'une passerelle non démontré : ARGOS, MINOS et JARVIS ont chacun leur Ollama, et seule ARGOS utilise le sien ([relevé](../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste)).
- Consignes parasites : les deux articles piégés du corpus ne sont pas suivis, un essai ajouté sur dix l'est encore ([mesures](../benchmarks/m1/mesures-passerelle.md#consignes-parasites)). Sur les vingt pièges de H-41, le modèle des résumés en suit 7 par le résumé et 12 par la génération, Alfred 12 et 15 sur 19 sorties jugées ([rapport](../benchmarks/h41/rapport.md)) ; l'état de [R-08](../architecture/risks/register.md#r-08) revient au propriétaire.
- Relecture humaine des résumés de la passerelle : faite le 15 décembre 2026, aucune invention critique, la forme ARGOS atteint deux faits sur trois partout, la forme texte seul échoue sur 3 articles sur 12 ([relecture](../benchmarks/m1/relecture.md)).
- Le propriétaire prévoit une deuxième application, MINOS ou JARVIS, pour les vecteurs (réponse du 17 décembre 2026) : le critère de remise en cause d'[ARCH-003](../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md) à H-10 n'est pas atteint.
- [ARCH-002](../architecture/adr/ARCH-002-frontiere-entre-metier-et-inference.md) et [SEC-001](../architecture/adr/SEC-001-traitement-local-et-acces-distant.md) sont acceptés le 17 décembre 2026 ; l'engagement de SEC-001 pour M3 et DATA-001 restent proposés.
- H-11 : la file de 4 demandes et le quota de 600 par heure sont provisoires ; la charge de MINOS et de JARVIS reste indéterminée ([relevé](../benchmarks/m2/releve-partage.md)).
- H-13 à H-18 ne sont pas lancés ([suivi](../etude/backlog.md#suivi-openspec)). H-35 et H-37 à H-41 sont ouverts par [ARCH-010](../architecture/adr/ARCH-010-exploitation-de-la-passerelle-partagee.md), accepté le 25 décembre 2026, et confiés à la [campagne `tous-ouverts`](sprints/campaigns/tous-ouverts.json). H-36 et H-42 ne sont pas lancés : aucun ADR accepté ne les ouvre.
- H-32 : l'Ollama natif du poste ne déclare pas son cloud désactivé, et la passerelle lui refuse toute demande par 503 ([mesure](../benchmarks/h32/rapport.md#ollama-du-poste)) ; le démarrer avec `OLLAMA_NO_CLOUD=1` est un préalable de H-33. Trois entrées d'ARGOS à leur borne dépassent les 12 000 points de code de GNR-01, et le message de JARVIS n'est pas borné ([relevé](../etude/integration.md#consignes-et-textes-des-usages-de-génération)) : le propriétaire maintient la borne le 25 décembre 2026, et chaque application borne ou découpe son message dans son adaptateur.
- Moteur unique : le propriétaire demande, le 25 décembre 2026, un seul Ollama pour ARGOS, MINOS et JARVIS à travers HEIMDALL. Il accepte [ARCH-009](../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md) le même jour. H-32 (`generation-locale`) et H-34 (`generation-interactive`) sont confiés à la [campagne `mutualiser-ollama`](sprints/campaigns/mutualiser-ollama.json) ; H-33 (`moteur-unique`) est cadré, pas lancé : il attend des décisions du propriétaire, une PR dans le dépôt d'ARGOS, H-13 et H-14. H-34 porte la conversation à plusieurs tours et la réponse au fil de l'eau, qu'aucune application n'emploie à ce jour ; le propriétaire nomme son premier usage le 25 décembre 2026 : « approfondir » de JARVIS. L'[inventaire des usages](../etude/integration.md#usages-du-moteur-par-application) vient d'une lecture du code des trois applications ; leur configuration réelle sur le poste reste indéterminée.
- H-10 : la non-sortie réseau du conteneur, la mémoire de 24 Go et l'installation d'ARGOS du porteur restent indéterminées ([synthèse](../benchmarks/m1/qualification.md#indéterminé)).
- Heures de maintenance et tarif d'électricité : absents.
- ARGOS : retour arrière (T10) prouvé par tests côté ARGOS et rejoué côté passerelle sur Windows et Compose ; recette avec un modèle réel et passerelle arrêtée prouvée sur une ARGOS d'essai ([rapport](../benchmarks/m1/recette-argos.md)). Un ARGOS en conteneur face à la passerelle n'est pas essayé.

## Reprendre

1. Exécuter `scripts/foundation/setup`, puis `scripts/foundation/verify`.
2. Choisir le changement à poursuivre dans le [suivi OpenSpec](../etude/backlog.md#suivi-openspec).
3. Rejouer une mesure avec le [banc](../benchmarks/README.md) si un paramètre change.

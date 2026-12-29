# Backlog de réalisation

Les identifiants H-xx sont propres au dépôt. Les dépendances numériques désignent ces mêmes tâches. M0 autorise une décision d’arrêt. M1 est la première tranche utilisable. M2 et M3 restent conditionnels. La qualification NAS n’est pas requise pour le PC.

| ID&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; | Jalon | Travail | Dépend de | Critère de fin |
| --- | --- | --- | --- | --- |
| H-01 | M0 | Inventorier versions, licences, corpus et ressources du PC | — | Manifeste reproductible, poids et prompt figés |
| H-02 | M0 | Construire le faux moteur et le banc de mesure | 01 | Mesures à froid et à chaud séparées, T01 et T05 simulables |
| H-03 | M0 | Mesurer les quatre chemins et statuer sur ARCH-001 | 02 | Grille renseignée, échecs visibles, décision de poursuite ou arrêt |
| H-04 | M1 | Valider le contrat API et les exemples avec ARGOS | 03 | T01 et T03, refus des champs inconnus |
| H-05 | M1 | Résoudre le client et appliquer la politique locale | 04 | T02 et T06, refus avant toute inférence |
| H-06 | M1 | Borner la file, annuler les travaux expirés et exposer la santé | 05 | T04, aucun permis perdu |
| H-07 | M1 | Brancher le moteur retenu et normaliser les erreurs | 06 | T01 et T05 sur simulateur et moteur réel |
| H-08 | M1 | Tester le fournisseur ARGOS sous option désactivée par défaut | 07 | T05 et T10, preuve de collecte et de retour |
| H-09 | M1 | Installer les contrôles CI adaptés à la pile retenue | 03 | Rapports bloquants sur PR, essai de défaut volontaire sur branche dédiée |
| H-10 | M1 | Qualifier Windows puis Compose | 08,09 | T01–T06 et T10, rapport par profil, ARCH-002 et SEC-001 revus |
| H-11 | M2 | Isoler quotas et ordonnancement par client | 10 | T07, absence de famine sur charge mixte |
| H-12 | M2 | Spécifier le contrat vectoriel et la signature d’index | 10 | T08 sur corpus synthétique, DATA-001 revu |
| H-13 | M2 | Qualifier un fournisseur MINOS sur copie pgvector | 11,12 | T05, T08 et T10, destinations approuvées seulement |
| H-14 | M2 | Qualifier JARVIS sur collection Qdrant parallèle, puis sa génération par la passerelle | 11,12,32 | T05, T08 et T10, vecteurs et génération basculés séparément |
| H-15 | M2 | Mesurer le profil NAS facultatif | 10 | Test PC éteint et impact sur les services NAS consigné |
| H-16 | M3 | Définir politique distante et réservation transactionnelle | 11 | T06 et T09 avec fournisseur simulé |
| H-17 | M3 | Qualifier un adaptateur distant explicitement autorisé | 16 | Tarif versionné, plafond et rapprochement vérifiés |
| H-18 | M3 | Arbitrer interface web et extensions NEXUS et MORPHEUS | 13,14 | Décision séparée par usage avec preuve de bénéfice et mode autonome |
| H-19 | Étude | Mesurer la délégation locale depuis Claude Code | 10 | Rapport A, B, C et charge mixte, décision de poursuite ou d'arrêt |
| H-20 | M1+ | Appliquer la stratégie de prompt des profils | 10 | PRS-01 à PRS-07 prouvés |
| H-21 | Audit | Fiabiliser les contrôles : mutation, tests, versions figées, confidentialité | — | Cinq constats AUD clos, `mvn verify -Pmutation` au seuil |
| H-22 | Audit | Aligner les garde-fous du shell sur ceux de l’édition | — | Un cas bloquant et un cas passant par règle |
| H-23 | Audit | Épingler, borner et protéger le profil Compose ; déclarer les droits du dépôt | 10 | DPL-01 à DPL-03 prouvés, recette Compose rejouée |
| H-24 | Audit | Tester puis mutualiser le mécanisme commun du banc | 23,29 | Une définition par utilitaire, recettes H-10 aux mêmes statuts |
| H-25 | Audit | Réévaluer ARCH-004, factoriser l’entrée et borner la lecture | 12,21 | ENT-01, ENT-02 et VEC-06 prouvés |
| H-26 | Audit | Aligner états, risques et scénarios sur les preuves | 21,25 | Aucune affirmation contredite par un rapport |
| H-27 | Audit | Compléter les références et l’outillage documentaire | 23,25,26 | Configuration documentée, registre conforme à sa décision |
| H-28 | Audit | Suivre les échecs des contrôles planifiés | — | Exécution avec les versions figées citée, destinataire et suite d’un échec écrits |
| H-29 | Audit | Requalifier les images du profil Compose et les construire à chaque PR | 23 | Recette Compose rejouée sur les images de `main`, image construite en CI, fichier non normalisé refusé |
| H-30 | Audit | Corriger les passages que leurs sources contredisent | 26,27 | Cinq constats clos, chacun face à sa source |
| H-32 | M2 | Ajouter l'opération de génération sur consigne du client | 11 | GNR-01 à GNR-10 prouvées, contrat sans choix de route |
| H-33 | M2 | Servir ARGOS, MINOS et JARVIS par un seul Ollama | 13,14,32 | MOT-01 à MOT-07, T05 et T10 par application, un seul moteur relevé sur le poste |
| H-34 | M2 | Ajouter la conversation à plusieurs tours et la réponse au fil de l'eau | 32 | DLG-01 à DLG-08 prouvées |
| H-35 | M2 | N'appeler qu'un profil de Watchtower admis, dans le runtime qualifié | 20,32 | PID-01 à PID-05 prouvées, essai avec le runtime réel d'Alfred |
| H-36 | M2 | Tirer la politique vectorielle d'un profil d'embeddings publié | 12 | VEC-10 à VEC-12 prouvées, même signature par la clé et par le manifeste |
| H-37 | M2 | Mesurer l'usage, publier l'état par opération et le délai d'un refus de quota | 11,32 | OBS-01 à OBS-05 prouvées, relevé de charge lu dans les compteurs |
| H-38 | M2 | Donner une version unique au service et fournir un client de référence | 09,32 | REL-01, REL-03 et REL-04 prouvées |
| H-39 | M2 | Borner le délai et la longueur de sortie par usage | 32,34 | BRN-01 à BRN-04 prouvées, plafonds du serveur refusés au démarrage quand ils sont dépassés |
| H-40 | M2 | Remplacer le jeton d'une application sans la couper | 05 | JET-01 à JET-04 prouvées, procédure rejouée sans aucun 401 |
| H-41 | M2 | Mesurer la résistance aux consignes parasites par route | 32,34 | INJ-01 à INJ-04 prouvées, taux relevé pour le résumé et un usage de génération |
| H-42 | M2 | Publier les artefacts d'une version avec leurs empreintes | 38 | REL-02 prouvée, première version publiée avec ses empreintes |
| H-43 | M2 | Compter l'instruction d'un profil par le moteur, et non par ses octets | 35,39 | PRS-08 et PRS-09 prouvées, usage servi par Brainiac dans un contexte de 8 192 |
| H-44 | M2 | Charger les modèles sans annuler un chargement ni évincer sans demande | 33,37 | CHM-01 à CHM-03 prouvées, charge commune de H-33 rejouée |
| H-45 | Audit | Épingler les outils de la CI et tenir justes les fichiers lus par les assistants | — | Sept constats clos, `openspec validate` exécuté en CI |
| H-46 | Audit | Fermer les contournements connus des garde-fous des assistants | — | Cinq constats clos, chaque contournement refusé par un test négatif |
| H-47 | Audit | Rendre les tests Java déterministes et les faire échouer sur un défaut réel | — | Quatre constats clos, chacun par un défaut volontaire détecté |
| H-48 | Audit | Refuser au démarrage une configuration fausse, et rendre 503 pour un état de cloud illisible | — | CFG-01, CFG-02, JET-05 et PID-06 prouvées, LOC-03 à un seul code |
| H-49 | Audit | Espacer les mesures d'instruction échouées et borner les journaux des conteneurs | 45 | PRS-09 et DPL-04 prouvées, procédure de retour rejouée |
| H-50 | Audit | Séparer les responsabilités de l'adaptateur et de l'assemblage | 48,49 | INJ-05 prouvée, corps envoyés au moteur identiques |
| H-51 | Audit | Réunir le cycle du moteur du banc et corriger trois conclusions publiées | — | Une définition par utilitaire, conclusions relues contre leurs données |
| H-52 | Audit | Aligner les pages d'entrée, arc42 et le contrat sur les opérations livrées | 48,49,50 | Neuf constats clos, bilan des 48 constats publié |
| H-53 | M2 | Mettre le moteur hors de portée des conteneurs des applications | 33 | MOT-08 prouvée sur le port réel du profil |
| H-54 | M1 | Prouver par un essai qu'aucune donnée ne quitte le poste | 10 | EGR-01 à EGR-03 prouvées sous Compose et sous Windows |

Une tâche terminée fournit une preuve reproductible, le résultat des [contrôles applicables](validation.md), une mise à jour documentaire et, si elle change une route, son test de retour. Les adaptations des clients donnent lieu à des PR distinctes dans leurs dépôts.

**État** — H-01 et H-02 sont terminés. H-03 est clos (ARCH-001, puis [relecture des résumés](../benchmarks/m0/relecture.md)). [ARCH-003](../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md) ouvre H-04 à H-08, H-10 et le cadrage de H-12. H-04 à H-09 sont terminés. H-10 est terminé sur Windows et sous Compose, avec des points indéterminés listés ([synthèse](../benchmarks/m1/qualification.md)). H-20 est terminé ([rapport H-20](../benchmarks/h20/rapport.md)). Suivi : [état du projet](../project/STATUS.md), [tâches M0](../../openspec/changes/archive/2026-12-14-m0-evaluation-passerelles/tasks.md).

## Suivi OpenSpec

Chaque tâche a un changement, qui porte ses exigences, sa conception et ses étapes. Un changement ouvert cadre le travail ; il ne l'autorise pas.

| Tâches | Changement | Peut se lancer |
| --- | --- | --- |
| H-01 à H-03 | [m0-evaluation-passerelles, archivé](../../openspec/changes/archive/2026-12-14-m0-evaluation-passerelles/tasks.md) | Terminé |
| H-04 à H-08, H-10 | [resume-local, archivé](../../openspec/changes/archive/2026-12-18-resume-local/tasks.md) | Terminé : archivé le 18 décembre 2026 |
| H-09 | [controles-ci](../../openspec/changes/archive/2026-12-15-controles-ci/tasks.md) | Réalisé, archivé le 15 décembre 2026 |
| H-11 | [isolation-clients](../../openspec/changes/archive/2026-12-25-isolation-clients/tasks.md) | Terminé et archivé le 25 décembre 2026, qualifié sur moteur simulé ([rapport](../benchmarks/h11/rapport.md)) |
| H-12 | [contrat-vectoriel](../../openspec/changes/archive/2026-12-23-contrat-vectoriel/tasks.md) | Terminé : opération réalisée et essayée sur Ollama réel, relevé de partage validé par le propriétaire le 23 décembre 2026 |
| H-13 | [qualification-minos](../../openspec/changes/qualification-minos/tasks.md) | Ouvert par [ARCH-009](../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md) ; H-11 et H-12 sont terminés |
| H-14 | [qualification-jarvis](../../openspec/changes/qualification-jarvis/tasks.md) | Ouvert par [ARCH-009](../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md) ; sa génération attend H-32 |
| H-15 | [profil-nas](../../openspec/changes/profil-nas/tasks.md) | Après H-10, facultatif |
| H-16 | [acces-distant](../../openspec/changes/acces-distant/tasks.md) | Après H-11 et SEC-001 accepté |
| H-17 | [adaptateur-distant](../../openspec/changes/adaptateur-distant/tasks.md) | Après H-16 |
| H-18 | [arbitrage-extensions](../../openspec/changes/arbitrage-extensions/tasks.md) | Après H-13 et H-14 |
| H-19 | [etude-delegation-locale, archivé](../../openspec/changes/archive/2026-12-17-etude-delegation-locale/tasks.md) | Terminé : arrêt retenu le 17 décembre 2026, archivé le même jour ([rapport](../benchmarks/h19/rapport.md)) |
| H-20 | [strategie-de-prompt, archivé](../../openspec/changes/archive/2026-12-18-strategie-de-prompt/tasks.md) | Terminé : fusionné le 18 décembre 2026 ([PR 32](https://github.com/FTurleque/heimdall-ai-gateway/pull/32), [rapport H-20](../benchmarks/h20/rapport.md)) ; lecture du manifeste fixée par ARCH-006, accepté le 17 décembre 2026 |
| H-21 | [fiabiliser-controles, archivé](../../openspec/changes/archive/2026-12-22-fiabiliser-controles/tasks.md) | Terminé : fusionné le 22 décembre 2026 ([PR 54](https://github.com/FTurleque/heimdall-ai-gateway/pull/54)), archivé le même jour |
| H-22 | [garde-fous-assistants, archivé](../../openspec/changes/archive/2026-12-22-garde-fous-assistants/tasks.md) | Terminé : fusionné le 22 décembre 2026 ([PR 57](https://github.com/FTurleque/heimdall-ai-gateway/pull/57)), archivé le même jour |
| H-23 | [durcir-conteneurs, archivé](../../openspec/changes/archive/2026-12-22-durcir-conteneurs/tasks.md) | Terminé : fusionné le 22 décembre 2026 ([PR 59](https://github.com/FTurleque/heimdall-ai-gateway/pull/59)), archivé le même jour |
| H-24 | [mutualiser-banc](../../openspec/changes/archive/2026-12-23-mutualiser-banc/tasks.md) | Terminé et archivé le 23 décembre 2026 ; [rapport](../benchmarks/h24/rapport.md) |
| H-25 | [borner-passerelle](../../openspec/changes/archive/2026-12-23-borner-passerelle/tasks.md) | Terminé le 23 décembre 2026 : [ARCH-007](../architecture/adr/ARCH-007-passerelle-a-deux-operations.md) accepté, réception factorisée et bornée ([mesures](../benchmarks/h25/rapport.md)) |
| H-26 | [aligner-etat-projet](../../openspec/changes/archive/2026-12-24-aligner-etat-projet/tasks.md) | Terminé et archivé le 24 décembre 2026 |
| H-27 | [completer-references](../../openspec/changes/archive/2026-12-24-completer-references/tasks.md) | Terminé et archivé le 24 décembre 2026 : [GEN-002](../architecture/adr/GEN-002-registre-unique-et-gabarits.md) accepté |
| H-28 | [suivre-controles-planifies](../../openspec/changes/archive/2026-12-23-suivre-controles-planifies/tasks.md) | Terminé et archivé le 23 décembre 2026 |
| H-29 | [requalifier-compose](../../openspec/changes/archive/2026-12-23-requalifier-compose/tasks.md) | Terminé et archivé le 23 décembre 2026 ; [rapport](../benchmarks/h29/rapport.md) |
| H-30 | [corriger-etats-publies](../../openspec/changes/archive/2026-12-24-corriger-etats-publies/tasks.md) | Terminé et archivé le 24 décembre 2026 |
| H-31 | [solder-constats-audit](../../openspec/changes/archive/2026-12-25-solder-constats-audit/tasks.md) | Terminé et archivé le 25 décembre 2026 |
| H-32 | [generation-locale, archivé](../../openspec/changes/archive/2026-12-25-generation-locale/tasks.md) | Réalisé le 25 décembre 2026, GNR-01 à GNR-10 prouvées sur moteur simulé et générations mesurées sur Ollama ([rapport](../benchmarks/h32/rapport.md)) ; fusionné le 25 décembre 2026 ([PR 91](https://github.com/FTurleque/heimdall-ai-gateway/pull/91)) et archivé |
| H-33 | [moteur-unique](../../openspec/changes/moteur-unique/tasks.md) | Après [profil-de-reference, archivé](../../openspec/changes/archive/2026-12-27-profil-de-reference/tasks.md), réalisé le 27 décembre 2026 : MOT-02, MOT-06 et MOT-07 prouvées avec des clients synthétiques, charge commune servie en partie seulement ([rapport](../benchmarks/h33/rapport.md)) ; livraison par la campagne `m2-reference`. MOT-01, MOT-03, MOT-04 et MOT-05 restent à faire ; la qualification commune attend H-13 et H-14 |
| H-34 | [generation-interactive, archivé](../../openspec/changes/archive/2026-12-25-generation-interactive/tasks.md) | Réalisé le 25 décembre 2026, DLG-01 à DLG-08 prouvées sur moteur simulé et flux mesurés sur Ollama ([rapport](../benchmarks/h34/rapport.md)) ; premier usage : « approfondir » de JARVIS ; livraison et archivage par la campagne `mutualiser-ollama` |
| H-35 | [identite-des-profils, archivé](../../openspec/changes/archive/2026-12-26-identite-des-profils/tasks.md) | Réalisé le 26 décembre 2026, PID-01 à PID-05 prouvées sur moteur simulé et runtime d'Alfred essayé sur Ollama ([rapport](../benchmarks/h35/rapport.md)) ; statuts admis à choisir par le propriétaire ; livraison et archivage par la campagne `tous-ouverts` |
| H-36 | [vecteurs-par-profil, archivé](../../openspec/changes/archive/2026-12-27-vecteurs-par-profil/tasks.md) | Réalisé le 27 décembre 2026, VEC-10 à VEC-12 prouvées sur moteur simulé, même signature par la clé et par un manifeste synthétique sur Ollama ([rapport](../benchmarks/h36/rapport.md)) ; aucun manifeste d'embeddings publié par Watchtower ; livraison et archivage par la campagne `m2-reference` |
| H-37 | [mesures-et-disponibilite, archivé](../../openspec/changes/archive/2026-12-25-mesures-et-disponibilite/tasks.md) | Réalisé le 25 décembre 2026, OBS-01 à OBS-05 prouvées sur moteur simulé et compteurs comparés au banc et au journal ([rapport](../benchmarks/h37/rapport.md)) ; utile avant la qualification commune de H-33 ; livraison et archivage par la campagne `tous-ouverts` |
| H-38 | [publication-versionnee, archivé](../../openspec/changes/archive/2026-12-26-publication-versionnee/tasks.md) | Réalisé le 26 décembre 2026, REL-01, REL-03 et REL-04 prouvées, client essayé contre la passerelle sur moteur simulé ([essai](../benchmarks/essai-application.md)) ; utile avant les adaptateurs de H-13 et H-14 ; livraison et archivage par la campagne `tous-ouverts` |
| H-39 | [bornes-par-usage, archivé](../../openspec/changes/archive/2026-12-25-bornes-par-usage/tasks.md) | Réalisé le 25 décembre 2026, BRN-01 à BRN-04 prouvées sur moteur simulé et bornes essayées avec Brainiac sur Ollama ([rapport](../benchmarks/h39/rapport.md)) ; bornes d'un usage réel à choisir par le propriétaire ; livraison et archivage par la campagne `tous-ouverts` |
| H-40 | [rotation-des-jetons, archivé](../../openspec/changes/archive/2026-12-25-rotation-des-jetons/tasks.md) | Réalisé le 25 décembre 2026, JET-01 à JET-04 prouvées sur moteur simulé et procédure rejouée sans aucun 401 ([rapport](../benchmarks/h40/rapport.md)) ; livraison et archivage par la campagne `tous-ouverts` |
| H-41 | [resistance-aux-consignes, archivé](../../openspec/changes/archive/2026-12-25-resistance-aux-consignes/tasks.md) | Réalisé le 25 décembre 2026, INJ-01 à INJ-04 prouvées sur moteur simulé et taux relevés sur Ollama ([rapport](../benchmarks/h41/rapport.md)) ; à rejouer à chaque changement de modèle, de consigne ou de profil ; livraison et archivage par la campagne `tous-ouverts` |
| H-42 | [publication-artefacts, archivé](../../openspec/changes/archive/2026-12-27-publication-artefacts/tasks.md) | Ouvert par [ARCH-014](../architecture/adr/ARCH-014-publication-des-artefacts.md), accepté le 27 décembre 2026. Réalisé le même jour : refus prouvés sur réponses synthétiques, licences relevées ([rapport](../benchmarks/h42/rapport.md)). La première version publiée, donc REL-02-S1, attend l'étiquette du propriétaire ; livraison et archivage par la campagne `m2-reference` |
| H-43 | [compte-des-jetons, archivé](../../openspec/changes/archive/2026-12-26-compte-des-jetons/tasks.md) | Réalisé le 26 décembre 2026, PRS-07 à PRS-09 prouvées sur moteur simulé, usage servi par Brainiac dans 8 192 sur Ollama réel ([rapport](../benchmarks/h43/rapport.md)) ; fusionné par la [PR 106](https://github.com/FTurleque/heimdall-ai-gateway/pull/106) ; utile avant un usage de H-14 sur Brainiac |
| H-44 | [chargement-des-modeles](../../openspec/changes/archive/2026-12-27-chargement-des-modeles/tasks.md) | Cadré le 27 décembre 2026 à la demande du propriétaire, après la première part de H-33. Ouvert par [ARCH-015](../architecture/adr/ARCH-015-chargement-des-modeles.md), accepté le même jour, et réalisé : CHM-01 à CHM-03 prouvées, charge commune rejouée ([rapport](../benchmarks/h44/rapport.md)). Précède la bascule d'une application (`moteur-unique`) |
| H-45 | [fiabiliser-ci-et-contexte, archivé](../../openspec/changes/archive/2026-12-28-fiabiliser-ci-et-contexte/tasks.md) | Réalisé le 28 décembre 2026, sept constats traités ([contrôles](../developer/controles.md)) ; durée du job « Mutation » et exécution planifiée de Dependency-Check indéterminées avant la fusion ; livraison par la campagne `h45-h54` |
| H-46 | [completer-garde-fous](../../openspec/changes/completer-garde-fous/tasks.md) | Oui, sans dépendance |
| H-47 | [renforcer-tests-java, archivé](../../openspec/changes/archive/2026-12-29-renforcer-tests-java/tasks.md) | Réalisé le 28 décembre 2026, quatre constats traités ([rapport](../benchmarks/h47/rapport.md)) ; durée du job « Mutation » indéterminée avant la fusion ; livraison par la campagne `h45-h54` |
| H-48 | [demarrage-strict, archivé](../../openspec/changes/archive/2026-12-29-demarrage-strict/tasks.md) | Réalisé le 29 décembre 2026, CFG-01, CFG-02, JET-05 et PID-06 prouvées, LOC-03 à un seul code sur moteur simulé ; le propriétaire remplace ses jetons de moins de 32 caractères et relit les droits [avant la mise à jour](exploitation.md#avant-la-mise-à-jour) ; livraison par la campagne `h45-h54` |
| H-49 | [exploitation-bornee, archivé](../../openspec/changes/archive/2026-12-29-exploitation-bornee/tasks.md) | Réalisé le 29 décembre 2026, PRS-09 et DPL-04 prouvées, retour à la version précédente rejoué sous Compose ([rapport](../benchmarks/h49/rapport.md)) ; volume de journal d'un usage réel indéterminé ; livraison par la campagne `h45-h54` |
| H-50 | [structurer-adaptateur, archivé](../../openspec/changes/archive/2026-12-29-structurer-adaptateur/tasks.md) | Réalisé le 29 décembre 2026, livraison par la campagne `h45-h54` ; [lectures mesurées](../benchmarks/h50/rapport.md), leur réduction revient au propriétaire |
| H-51 | [consolider-banc, archivé](../../openspec/changes/archive/2026-12-28-consolider-banc/tasks.md) | Réalisé le 28 décembre 2026, livraison par la campagne `h45-h54`. Séries de H-34, H-39 et H-41 à rejouer sur un Ollama réel à la prochaine montée de version d'Ollama ou de modèle, indéterminées jusque-là ([séries](../benchmarks/README.md#séries-réelles-à-rejouer)) ; l'écart de H-34 entre un flux et une réponse entière reste indéterminé après ce rejeu |
| H-52 | [aligner-documentation](../../openspec/changes/aligner-documentation/tasks.md) | En dernier des changements de l'audit, après H-50 |
| H-53 | [reserver-moteur](../../openspec/changes/reserver-moteur/tasks.md) | Étude : oui. Réalisation : après un ADR à proposer puis à faire accepter. Précède la bascule d'une application (`moteur-unique`) |
| H-54 | [non-sortie-reseau](../../openspec/changes/non-sortie-reseau/tasks.md) | Oui ; le propriétaire pose et retire la règle de pare-feu. Avant la première mise en service |

H-21 à H-27 traitent les 38 constats ouverts de l'audit du 19 décembre 2026. H-28 et H-29 traitent trois constats de la vérification du 22 décembre 2026. Chaque proposition cite les siens par leur identifiant `AUD-…`. H-30 traite cinq constats de la campagne `audit-s6`, numérotés dans sa proposition. H-31 traite trois constats de la vérification du 24 décembre 2026. H-35 à H-38 et H-42 cadrent, le 25 décembre 2026, ce qui manque pour servir les profils de Watchtower tels qu'ils ont été qualifiés et pour brancher une application de plus. ARCH-010 ouvre H-35 et H-37 à H-41, ARCH-013 ouvre H-36 et ARCH-014 ouvre H-42. H-43 traite R-18. H-45 à H-52 répartissent les 48 constats ouverts de l'audit du commit `723c00f` ; H-53 traite R-19 et H-54 traite D-05.

**Ordre de départ** — H-01, H-02 puis H-03. Après arbitrage, H-09 peut progresser en parallèle de H-04. Reporter tout engagement de délai jusqu’à l’inventaire des dépendances et des intervenants.

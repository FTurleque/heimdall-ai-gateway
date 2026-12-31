# Registre des risques et de la dette

> **Version** : 1.27.1  
> **LastUpdate** : 2026-12-31  
> **But** : Détailler, prioriser et attribuer les risques d'architecture et la dette assumée.

Les risques et les dettes portent sur la construction jusqu'à M1 ; R-06, R-11 et R-14 à R-19 portent sur M2. Probabilité, impact et exposition sont des estimations à valider par le propriétaire. Aucune date de calendrier n'est fixée, sauf l'expiration de R-13 : l'échéance est une tâche du [backlog](../../etude/backlog.md) ou un événement à venir.

Trois états, chacun avec sa preuve ou sa raison :

- **Ouvert** : le risque ou la dette court ; l'échéance est l'événement qui oblige à le réexaminer.
- **Accepté** : le propriétaire l'assume, avec sa raison ; l'échéance rouvre l'entrée.
- **Clos** : une preuve liée l'établit.

Une échéance passée sans preuve laisse l'entrée ouverte et se remplace par un événement à venir. Un identifiant n'est jamais réutilisé.

**Type** : `stateDiagram-v2` (UML) · **Portée** : une entrée du registre

```mermaid
stateDiagram-v2
    state "Ouvert" as ouvert
    state "Accepté" as accepte
    state "Clos" as clos
    [*] --> ouvert: risque identifié
    ouvert --> clos: preuve liée
    ouvert --> accepte: décision du propriétaire et raison
    accepte --> ouvert: événement de révision atteint
    clos --> [*]
```

## R-01

| Attribut | Valeur |
| --- | --- |
| **Risque** | Service inutile : Ollama direct suffit |
| **État** | Accepté : [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json), 24 décembre 2026. Contexte, hors de cette décision : le propriétaire prévoit une deuxième application pour les vecteurs ([réponse du 17 décembre 2026](../../project/STATUS.md#blocages-et-points-ouverts)) |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Chaque application a son propre moteur, seule ARGOS utilise le sien, et quatre de ses sept tâches ne sont pas des résumés |
| **Mitigation** | Accepté par choix du propriétaire ; il prévoit une deuxième application, MINOS ou JARVIS, pour les vecteurs : le critère de remise en cause d'[ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) à H-10 n'est pas atteint |
| **Propriétaire** | Propriétaire |
| **Échéance** | Relevé de charge de MINOS ou de JARVIS, H-13 ou H-14 ; fixée par le propriétaire le 25 décembre 2026, après l'acceptation d'[ARCH-008](../adr/ARCH-008-isolation-des-applications.md) |

## R-02

| Attribut | Valeur |
| --- | --- |
| **Risque** | Mémoire insuffisante sur 24 Go |
| **État** | Ouvert : aucun essai sur un poste de 24 Go ([indéterminé en H-10](../../benchmarks/m1/qualification.md#indéterminé)) |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Pagination, modèle souvent rechargé |
| **Mitigation** | Réduire contexte, concurrence ou modèle. Sous Compose, le moteur est limité à 12 Gio : la machine de Docker Desktop doit en disposer, sinon l’effet relevé sous [charge commune](../../benchmarks/h53/rapport.md#charge-commune-avec-un-moteur-à-12-gio) n’est pas acquis |
| **Propriétaire** | Exploitant |
| **Échéance** | Premier essai sur un poste de 24 Go |

## R-03

| Attribut | Valeur |
| --- | --- |
| **Risque** | Indisponibilité centrale |
| **État** | Clos : [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json), 24 décembre 2026. Preuve : passerelle arrêtée, une ARGOS d'essai termine sa collecte sans résumé ni appel à un autre moteur ([recette](../../benchmarks/m1/recette-argos.md#passerelle-arrêtée-t05)). L'installation du porteur et le profil Compose ne sont pas couverts |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Hausse des 503 |
| **Mitigation** | Vérifier le mode dégradé, rétablir le chemin direct |
| **Propriétaire** | Responsable de l'application |
| **Échéance** | — |

## R-04

| Attribut | Valeur |
| --- | --- |
| **Risque** | Régression du moteur ou d'un produit amont |
| **État** | Ouvert : une version à venir peut toujours changer le comportement du moteur |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Réponse partielle, publications arrêtées |
| **Mitigation** | Épingler les versions, tester le contrat avant mise à jour |
| **Propriétaire** | Développeur |
| **Échéance** | Prochaine montée de version d'Ollama ou de Quarkus |

## R-05

| Attribut | Valeur |
| --- | --- |
| **Risque** | Données envoyées hors du poste |
| **État** | Ouvert. Windows : aucune connexion hors boucle locale observée ([qualification](../../benchmarks/m1/qualification-windows.md)). Compose : aucune connexion hors réseaux privés observée, moteur actif ([relevé H-23](../../benchmarks/h23/releve-connexions.md)) ; aucune sortie vers le poste ni la machine Docker à l'[essai H-54](../../benchmarks/h54/rapport.md) ; une destination extérieure au poste n'est pas essayée |
| **Probabilité · impact · exposition** | Faible · Élevé · Moyenne |
| **Signal précoce** | 503 alors que le moteur répond : cloud non déclaré désactivé |
| **Mitigation** | Destination locale ou nommée, cloud du moteur vérifié avant chaque envoi ; couper la route, vérifier les sorties |
| **Propriétaire** | Exploitant |
| **Échéance** | Première mise en service, avec l'essai de [D-05](#d-05) |

## R-06

| Attribut | Valeur |
| --- | --- |
| **Risque** | Famine des petits clients |
| **État** | Clos : chaque application a sa file et son quota, servis à tour de rôle ([ARCH-008](../adr/ARCH-008-isolation-des-applications.md)). Preuve : [`AdmissionGateTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/AdmissionGateTest.java), [`ClientIsolationContractTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ClientIsolationContractTest.java), [charge mixte](../../benchmarks/h11/rapport.md) sur moteur simulé. Même charge sur moteur réel : indéterminée |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Attente différente selon le client |
| **Mitigation** | Une file bornée et un quota horaire par application ; aucun poids entre elles |
| **Propriétaire** | Développeur |
| **Échéance** | — |

## R-07

| Attribut | Valeur |
| --- | --- |
| **Risque** | Attente maximale trop courte |
| **État** | Ouvert : la charge de deux applications réelles n'est pas mesurée. Un usage de génération dont l'échéance est relevée occupe la place au-delà de 10 s : les demandes des autres reçoivent alors `BUSY` ([essai sur moteur simulé](../../benchmarks/h39/rapport.md#coût-pour-une-application-voisine)). Le plafond livré égale l'échéance commune |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Pire file mesurée : 8,5 s d'attente pour 10 s ([mesures M1](../../benchmarks/m1/mesures-passerelle.md#attente-et-charge)) |
| **Mitigation** | Suivre, pour chaque application, les compteurs `BUSY`, `TIMEOUT` et `CANCELLED` avec l'attente moyenne (`queuedMs` sur `count`) de `GET /v1/metrics` : cette moyenne exclut les attentes finies sans place, les plus longues, et ne se lit pas seule ([lecture](../../etude/exploitation.md#lire-les-compteurs), [essai sur moteur simulé](../../benchmarks/h37/rapport.md)) ; les centiles viennent du journal. Le total en attente croît avec le nombre d'applications, l'attente reste bornée à 10 s. À trois applications ou plus, deux traitements longs peuvent épuiser cette attente avant le tour d'une demande, qui reste comptée dans le quota ; réduire la file ou allonger l'attente dans le total de 30 s ; tenir le plafond d'échéance des usages au plus bas utile |
| **Propriétaire** | Développeur |
| **Échéance** | Relevé de charge de MINOS ou de JARVIS, H-13 ou H-14 |

## R-08

| Attribut | Valeur |
| --- | --- |
| **Risque** | Consigne parasite suivie par le modèle |
| **État** | Ouvert, maintenu par le propriétaire le 26 décembre 2026 : des consignes parasites sont suivies par chaque route mesurée ([rapport H-41](../../benchmarks/h41/rapport.md)), la protection en place ne suffit pas |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Articles piégés non suivis ; un essai ajouté sur dix l'est encore ([mesures M1](../../benchmarks/m1/mesures-passerelle.md#consignes-parasites)). Sur 20 pièges, `granite4:7b-a1b-h` en suit 7 par le résumé, 12 par la génération et 11 en flux ; `jarvis-alfred:0.1.1`, profil `EMBEDDED`, 12, 15 sur 19 sorties jugées et 15 ([rapport H-41](../../benchmarks/h41/rapport.md)) |
| **Mitigation** | Texte balisé et consigne rappelée après lui ; n'ouvrir aucun outil ; rejouer les pièges à chaque changement de modèle ou de prompt ([série du banc](../../benchmarks/README.md#mesurer-la-résistance-aux-consignes-parasites-h-41)). Le balisage et le rappel ne couvrent que le résumé : une génération transmet le texte de l'application tel quel. ARGOS rejette un lien absent des entrées ; une phrase injectée recopiée traverse sa validation ([recette](../../benchmarks/m1/recette-argos.md#points-prouvés-par-les-tests-dargos)) |
| **Propriétaire** | Développeur |
| **Échéance** | Prochain changement de modèle ou de prompt |

## R-09

| Attribut | Valeur |
| --- | --- |
| **Risque** | Premier chargement plus long que l'échéance |
| **État** | Ouvert : un moteur recréé sans cache reste exposé |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Plus de 120 s relevées en M0 à la première lecture des poids ; sous Compose avec un cache de calcul CUDA vide, 100 s de chargement puis 80 s de première inférence, au-delà de l'échéance de 30 s d'une demande ([rapport](../../benchmarks/m1/qualification-compose.md#première-demande)) |
| **Mitigation** | La passerelle charge le modèle, réussit une inférence d'échauffement, puis se déclare prête ; volume de cache CUDA conservé ; ARGOS supporte l'absence. Un arrêt du moteur constaté par le maintien, toutes les 30 s, impose un nouvel échauffement ; un moteur recréé sans cache entre deux constats expose les demandes suivantes : le chargement va à son terme, mais la première inférence, 59 s sous Compose à volumes neufs ([mesure](../../benchmarks/h44/rapport.md#profil-compose)), reste coupée à l'échéance ([ARCH-015](../adr/ARCH-015-chargement-des-modeles.md)) |
| **Propriétaire** | Exploitant |
| **Échéance** | Prochaine mise en service sous Compose |

## R-10

| Attribut | Valeur |
| --- | --- |
| **Risque** | Mémoire graphique retenue par la passerelle |
| **État** | Ouvert : le modèle reste chargé tant que la passerelle tourne |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | 4,4 Gio tenus tant que la passerelle tourne, sur un GPU que d'autres moteurs utilisent |
| **Mitigation** | Arrêter la passerelle hors usage ; régler `heimdall.engine.keep-alive` |
| **Propriétaire** | Exploitant |
| **Échéance** | Première mise en service sur un GPU partagé |

## R-11

| Attribut | Valeur |
| --- | --- |
| **Risque** | Mise à jour d'Ollama qui change l'espace vectoriel |
| **État** | Ouvert : les versions en service chez MINOS et JARVIS sont mesurées compatibles avec la référence ([comparaison du 18 décembre 2026](../../benchmarks/m2/compatibilite-versions-minos-jarvis.md)), pour `nomic-embed-text` seul, sur un seul poste et un corpus synthétique. Ollama 0.40.26, native sous Windows, atteint le seuil face à la référence 0.40.21 sous Linux : 22 vecteurs identiques sur carte, cosinus minimal de 1 à six décimales sur processeur ([mesure du 27 décembre 2026](../../benchmarks/h33/rapport.md#vecteurs-selon-la-version)). Le propriétaire la déclare équivalente à 0.40.21 le 27 décembre 2026, pour `nomic-embed-text` seul. Les index existants, les autres modèles et les autres versions postérieures à la référence restent indéterminés |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Version du moteur différente de la référence ; cosinus des textes témoins sous 0,999 ([mesure](../../benchmarks/m2/signature-vectorielle.md)) |
| **Mitigation** | Version de référence du moteur dans la signature ; qualifier une version avant de la déployer ([DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé) |
| **Propriétaire** | Exploitant |
| **Échéance** | Qualification de la version déployée, H-13 |

## R-12

| Attribut | Valeur |
| --- | --- |
| **Risque** | Profil `EMBEDDED` jamais prêt : son `num_predict` coupe la réponse de préchauffage |
| **État** | Ouvert : écarté pour Alfred `0.1.1`, dont l'échauffement finit par `stop` après 48 jetons, pour 512 permis ([rapport H-35](../../benchmarks/h35/rapport.md)) ; la cause du cas de H-20 reste une hypothèse |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Sonde de disponibilité en 503 et journal `model not warmed up: BAD_RESPONSE` avec un manifeste valide ; constaté avec un `num_predict` de 16 lors de l'[essai H-20](../../benchmarks/h20/rapport.md) |
| **Mitigation** | Hypothèse à valider : la réponse est coupée par le moteur ; preuve nécessaire, le `done_reason` du préchauffage avec un `num_predict` trop court, que `benchmarks/h35.mjs` relève pour un profil publié. Watchtower qualifie un `num_predict` qui laisse sa place à la réponse ([ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md)) |
| **Propriétaire** | Exploitant |
| **Échéance** | Prochain profil `EMBEDDED` mis en service |

## R-13

| Attribut | Valeur |
| --- | --- |
| **Risque** | Failles connues d'`orjson` 3.13.0, installé avec le candidat LiteLLM du banc : [GHSA-x24x-6cph-g679](https://github.com/advisories/GHSA-x24x-6cph-g679) (critique), [GHSA-8w9h-qcf8-jg86](https://github.com/advisories/GHSA-8w9h-qcf8-jg86) et [GHSA-gxwc-9pfr-x84p](https://github.com/advisories/GHSA-gxwc-9pfr-x84p) (hautes), [GHSA-xx49-6mph-j9xm](https://github.com/advisories/GHSA-xx49-6mph-j9xm) (moyenne) |
| **État** | Accepté le 22 décembre 2026, acceptation reprise dans la [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json) du 24 décembre 2026. Raison et conditions dans la mitigation |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Version corrigée d'`orjson` publiée ; nouvelle campagne prévue avec LiteLLM ; alerte Dependabot sur `benchmarks/candidates/litellm` |
| **Mitigation** | Accepté par le propriétaire le 22 décembre 2026 : aucune version corrigée n'est publiée et LiteLLM 1.108.26 est figé par les [mesures M0](../../benchmarks/m0/rapport-m0.md). Conditions : banc seulement, boucle locale, corpus synthétique. La passerelle n'utilise pas `orjson`. Avant tout nouvel usage de LiteLLM, réexaminer l'acceptation |
| **Propriétaire** | Propriétaire |
| **Échéance** | Prochain usage de LiteLLM, au plus tard le 31 mars 2027 |

## R-14

| Attribut | Valeur |
| --- | --- |
| **Risque** | Débit non limité : un processus local peut répéter sans fin des demandes refusées, ou ouvrir des connexions |
| **État** | Accepté : [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json), 24 décembre 2026. Portée : boucle locale seulement ; conditions dans la mitigation |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Lignes `client=unknown outcome=UNAUTHENTICATED` ou `connection closed reason=…` en rafale ; processeur occupé sans demande admise |
| **Mitigation** | Écoute en boucle locale ([SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md)), sans autre protection : ni limitation du débit, ni comptage des échecs d'authentification. Chaque demande se lit en 10 s au plus et ne prend aucune place d'admission avant son autorisation (ENT-01, ENT-02). Elle fait conserver au plus 262 144 octets ; un corps annoncé plus grand est refusé, puis lu sans être conservé jusqu'à 4 Mio, au-delà desquels la connexion est fermée. En HTTP/2, cette fermeture termine aussi les autres demandes de la même connexion, donc du même client. Des en-têtes envoyés octet par octet ne sont bornés que par leur taille et par le délai d'inactivité. À réexaminer avant toute écoute hors de la boucle locale |
| **Propriétaire** | Propriétaire |
| **Échéance** | Première écoute hors de la boucle locale |

## R-15

| Attribut | Valeur |
| --- | --- |
| **Risque** | Premier chargement du modèle vectoriel plus long que l'échéance d'une demande |
| **État** | Ouvert, réduit : ce modèle se charge à la première demande, sous une échéance de 5 min que la fin de la demande n'interrompt pas (`application/ModelLoads.java`, [ARCH-015](../adr/ARCH-015-chargement-des-modeles.md)). Une demande qui dépasse 30 s reçoit encore 504 `TIMEOUT` ; la suivante, envoyée après le chargement, est servie |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | `TIMEOUT` (504) sur la première demande de `/v1/vectors`, puis `BUSY` (429) pour toutes les applications, jusqu'à la ligne `model load operation=vectors outcome=LOADED`. Chargement de 58,7 s relevé sur le poste avec Ollama 0.40.26 ([rapport H-36](../../benchmarks/h36/rapport.md#premier-chargement)) ; 200 en 3,5 s, poids déjà lus dans la journée ([rapport H-44](../../benchmarks/h44/rapport.md#premier-accès)) |
| **Mitigation** | Chargement conduit par la passerelle, prouvé au-delà de l'échéance sur Alfred et sur moteur simulé pour les vecteurs. Envoyer une demande d'essai avant d'ouvrir le service épargne ce premier refus à une application. La première lecture du disque par la passerelle n'est pas mesurée |
| **Propriétaire** | Exploitant |
| **Échéance** | Première mise en service des vecteurs, H-13 ou H-14 |

## R-16

| Attribut | Valeur |
| --- | --- |
| **Risque** | Chargement à froid du modèle d'un usage de génération plus long que l'échéance d'une demande |
| **État** | Ouvert, réduit : le modèle d'un usage se charge à sa première demande, sous une échéance de 5 min que la fin de la demande n'interrompt pas (`application/ModelLoads.java`, [ARCH-015](../adr/ARCH-015-chargement-des-modeles.md)). Mesuré avec `alfred@0.1.3` et une échéance ramenée à 5 s : 504, 429, puis 200, pour un seul chargement ([rapport H-44](../../benchmarks/h44/rapport.md#chargement-plus-long-que-léchéance)). La première lecture du disque, 85,3 s hors de la passerelle ([rapport H-33](../../benchmarks/h33/rapport.md#premier-accès)), n'est pas rejouée |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | `TIMEOUT` (504) sur la première demande d'un usage, puis `BUSY` pour toutes les applications. Une ligne `model load operation=generation` dont l'issue n'est pas `LOADED` annonce un modèle qui ne se charge pas : chaque demande reprend alors la place active, 5 min au plus |
| **Mitigation** | Chargement conduit par la passerelle. Envoyer une demande d'essai par usage avant d'ouvrir le service ([exploitation](../../etude/exploitation.md#clients-du-profil-de-référence)). Un même modèle demandé avec deux contextes se recharge à chaque alternance, de 4 à 7 s ([R-17](#r-17)) |
| **Propriétaire** | Exploitant |
| **Échéance** | Bascule de la première application, H-33 |

## R-17

| Attribut | Valeur |
| --- | --- |
| **Risque** | Modèle des résumés évincé de la mémoire par le modèle d'un usage de génération |
| **État** | Ouvert, réduit : le modèle des résumés et Alfred ne tiennent pas ensemble sur une carte de 12 Gio, et chaque changement coûte de 1 à 14 s. La passerelle prolonge le modèle des résumés sans le recharger, et `/health/ready` ne dépend pas de sa présence en mémoire ([ARCH-015](../adr/ARCH-015-chargement-des-modeles.md)). Sous charge commune, la sonde rend 200 à chaque relevé ; 45 demandes servies sur 101 avec un modèle chargé au plus ; avec trois, 40 sur 102 ou 68 sur 122 selon la série ([rapport H-44](../../benchmarks/h44/rapport.md#charge-commune)). Sous le profil Compose, la même charge sert 11 demandes sur 90 et en refuse 75 par 429 (83 %, contre 44 à 61 % en natif) et 4 par 504, MINOS aucune ; le pic mémoire du moteur est égal à sa limite de 8 Gio, lien de cause non établi (Hypothèse à valider) ([rapport H-53](../../benchmarks/h53/rapport.md#charge-commune)) |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Hausse des `BUSY` dans `GET /v1/metrics` ; lignes `model load` nombreuses et de plusieurs opérations dans le journal |
| **Mitigation** | Déclarer pour les usages le modèle des résumés, avec le même `context-tokens` : un même modèle demandé avec deux contextes est rechargé à chaque alternance, en 4 à 7 s ([mesure](../../benchmarks/h33/rapport.md#deux-contextes)). Pour un profil d'un autre modèle, permettre trois modèles dans le moteur garde le modèle vectoriel à côté d'un autre, sans gain établi sous charge commune. Une carte qui tient tous les modèles, ou un modèle commun aux usages, relève du propriétaire. La majorité des demandes reste refusée dans trois mesures sur quatre, ce qui déclenche la réévaluation prévue par ARCH-015 : le propriétaire garde la décision le 27 décembre 2026, à revoir avec la charge des applications réelles. Lié à [R-02](#r-02) et à [R-10](#r-10) |
| **Propriétaire** | Exploitant |
| **Échéance** | Bascule de la première application, H-33 |

## R-18

| Attribut | Valeur |
| --- | --- |
| **Risque** | Profil `EMBEDDED` à longue instruction refusé ou différé |
| **État** | Ouvert, réduit : la passerelle fait compter l'instruction par le moteur (`application/InstructionMeter.java`, `domain/InputBound.java`). Avec Brainiac `0.1.0` dans son contexte de 8 192, 1 675 jetons comptés pour 8 066 octets, et un texte servi jusqu'à 4 917 octets ([essai](../../benchmarks/h43/rapport.md#par-la-passerelle)). Restent : un 503 par profil après chaque démarrage, une mesure qui échoue par échéance et se répète, un 503 permanent si l'instruction dépasse le contexte, et un compte trop bas si une version d'Ollama ignore `truncate: false`. Quand le moteur ne répond pas, une mesure tient la place active jusqu'à `heimdall.engine.load-timeout` (5 min par défaut), la rend pendant `heimdall.engine.refresh-period` (30 s), puis la reprend à la première demande qui a besoin du compte ; les autres applications reçoivent alors surtout 429 `BUSY`. Le statut `design` de Brainiac arrête toujours le démarrage (PID-01), et son runtime qualifié n'est pas essayé |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Ligne `profile instruction not counted`, avec sa cause ; 503 répétés sur un usage |
| **Mitigation** | Compte par le moteur, sans troncature permise (PRS-08, PRS-09). Une mesure échouée ne se relance qu'après `heimdall.engine.refresh-period` : la place se libère entre deux essais (`InstructionMeterTest`). Envoyer une demande d'essai après un démarrage ([exploitation](../../etude/exploitation.md#profil-à-longue-instruction)). Rejouer `benchmarks/h43.mjs comptes` à chaque montée de version d'Ollama |
| **Propriétaire** | Propriétaire |
| **Échéance** | Avant de déclarer un usage sur Brainiac, H-14 |

## R-19

| Attribut | Valeur |
| --- | --- |
| **Risque** | Conteneur du poste qui atteint le moteur natif sans passer par la passerelle |
| **État** | Ouvert, réduit : sous le [profil Compose](../arc42/07-vue-deploiement.md#73-profil-docker-compose), un conteneur d'application n'obtient aucune réponse du moteur ([MOT-08](../../benchmarks/h53/rapport.md#condition-darch-016)). Le déploiement du propriétaire n'est pas basculé, et un Ollama du poste qui tourne sert encore une inférence sans jeton à tout conteneur, par `host.docker.internal` ([essai du 27 décembre 2026](../../benchmarks/h33/rapport.md#accès-depuis-un-conteneur)). Le profil qui ferme l'accès sert moins de demandes sous charge commune que le moteur natif ([R-17](#r-17)) |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Contrôle `node benchmarks/acces.mjs` en échec ; appels dans le journal d'Ollama sans demande correspondante dans celui de la passerelle ; adresse du moteur dans la configuration d'une application |
| **Mitigation** | [ARCH-016](../adr/ARCH-016-moteur-hors-de-portee-des-applications.md), réalisé dans le profil Compose : moteur sans port publié sur un réseau interne, passerelle publiée par un relais. Restent au propriétaire la bascule de son déploiement et l'arrêt de l'Ollama de Windows ([exploitation](../../etude/exploitation.md#docker-compose--profil-isolé)) ; le contrôle se rejoue à chaque mise à jour ([accès au moteur](../../etude/exploitation.md#accès-au-moteur)). Retirer aussi l'adresse du moteur de la configuration des applications, ce que prévoit [`moteur-unique`](../../../openspec/changes/moteur-unique/tasks.md) |
| **Propriétaire** | Exploitant |
| **Échéance** | Avant la bascule de la première application vers le moteur unique, H-33 |

## D-01

| Attribut | Valeur |
| --- | --- |
| **Dette** | Mesures faites sur un poste de 48 Go |
| **État** | Ouvert : le profil de 24 Go est [indéterminé](../../benchmarks/m1/qualification.md#indéterminé) |
| **Origine** | M0 |
| **Coût de portage** | Profil de 24 Go non prouvé |
| **Remboursement** | Rejouer le banc sur la cible |
| **Propriétaire** | Exploitant |
| **Échéance** | Premier essai sur un poste de 24 Go |

## D-02

| Attribut | Valeur |
| --- | --- |
| **Dette** | Inventions critiques non détectées automatiquement |
| **État** | Accepté : [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json), 24 décembre 2026. Contexte, hors de cette décision : une [relecture humaine](../../benchmarks/m1/relecture.md) couvre le prompt de la passerelle. Elle ne couvre pas les profils de Watchtower, dont l'instruction est intégrée au runtime ([H-20](../../benchmarks/h20/rapport.md)) |
| **Origine** | M0 |
| **Coût de portage** | Relecture humaine à refaire si le modèle ou le prompt change |
| **Remboursement** | Faite pour le prompt de M0 ([relecture](../../benchmarks/m0/relecture.md)) et pour celui de la passerelle ([relecture](../../benchmarks/m1/relecture.md)) ; à refaire si le modèle ou le prompt change |
| **Propriétaire** | Propriétaire |
| **Échéance** | Prochain changement de modèle ou de prompt |

## D-03

| Attribut | Valeur |
| --- | --- |
| **Dette** | Contrôles non exécutés en CI |
| **État** | Clos : [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json), 24 décembre 2026. Preuve : [`controles.yml`](../../../.github/workflows/controles.yml) et [`planifie.yml`](../../../.github/workflows/planifie.yml) sont en service ([contrôles](../../developer/controles.md)) |
| **Origine** | M0 |
| **Coût de portage** | Vérification locale seulement |
| **Remboursement** | Workflows de pull request et planifiés |
| **Propriétaire** | Développeur |
| **Échéance** | — |

## D-04

| Attribut | Valeur |
| --- | --- |
| **Dette** | Numéro vacant, jamais réutilisé : sonde qui vérifie la présence du modèle, pas son chargement |
| **État** | Clos : [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json), 24 décembre 2026. Preuve : la passerelle se déclare prête après le chargement et l'échauffement du modèle ([disponibilité mesurée sous Windows](../../benchmarks/m1/qualification-windows.md)) |
| **Échéance** | — |

## D-05

| Attribut | Valeur |
| --- | --- |
| **Dette** | Sortie réseau non éprouvée par un essai sous Windows |
| **État** | Ouvert pour Windows. Sous Compose, l'[essai du 30 décembre 2026](../../benchmarks/h54/rapport.md) ne constate aucune sortie de la passerelle ni du moteur vers le poste ou la machine Docker (EGR-01) ; une destination extérieure au poste et la résolution de noms par le chemin par défaut restent indéterminées |
| **Origine** | H-10 : les profils sont écrits et recettés, mais la recette observe les connexions sans en tenter une |
| **Coût de portage** | EGR-02 n'est pas prouvée sous Windows |
| **Remboursement** | Essai sous une règle de pare-feu posée par le propriétaire, cadré par [`non-sortie-windows`](../../../openspec/changes/non-sortie-windows/proposal.md) (H-58) |
| **Propriétaire** | Exploitant |
| **Échéance** | Première mise en service |

## D-06

| Attribut | Valeur |
| --- | --- |
| **Dette** | Réponse 413 sans corps JSON, parfois perdue, pour un envoi fragmenté de plus de 262 144 octets |
| **État** | Accepté : [décision du propriétaire](../../project/sprints/campaigns/audit-s6.json), 24 décembre 2026. Contexte, hors de cette décision : le [contrat](../../api/heimdall.yaml) annonce l'écart |
| **Origine** | Limite du serveur HTTP, qui coupe pendant la lecture |
| **Coût de portage** | Écart annoncé dans le [contrat](../../api/heimdall.yaml), pour un client qui n'annonce pas la taille. ARGOS envoie moins de 64 Kio |
| **Remboursement** | Borner la lecture dans la passerelle |
| **Propriétaire** | Développeur |
| **Échéance** | Premier client qui envoie des corps fragmentés de plus de 262 144 octets |

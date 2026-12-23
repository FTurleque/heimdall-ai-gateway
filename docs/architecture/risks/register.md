# Registre des risques et de la dette

> **Version** : 1.10.0  
> **LastUpdate** : 2026-12-23  
> **But** : Détailler, prioriser et attribuer les risques d'architecture et la dette assumée.

Les risques et les dettes portent sur la construction jusqu'à M1 ; R-06, R-11 et R-14 portent sur M2. Probabilité, impact et exposition sont des estimations à valider par le propriétaire. Aucune date de calendrier n'est fixée, sauf l'expiration de R-13 : l'échéance est une tâche du [backlog](../../etude/backlog.md) ou un jalon.

## R-01

| Attribut | Valeur |
| --- | --- |
| **Risque** | Service inutile : Ollama direct suffit |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Chaque application a son propre moteur, seule ARGOS utilise le sien, et quatre de ses sept tâches ne sont pas des résumés |
| **Mitigation** | Accepté par choix du propriétaire ; il prévoit une deuxième application, MINOS ou JARVIS, pour les vecteurs : le critère de remise en cause d'[ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) à H-10 n'est pas atteint |
| **Propriétaire** | Propriétaire |
| **Échéance** | H-10 |

## R-02

| Attribut | Valeur |
| --- | --- |
| **Risque** | Mémoire insuffisante sur 24 Go |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Pagination, modèle souvent rechargé |
| **Mitigation** | Réduire contexte, concurrence ou modèle |
| **Propriétaire** | Exploitant |
| **Échéance** | H-10 |

## R-03

| Attribut | Valeur |
| --- | --- |
| **Risque** | Indisponibilité centrale |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Hausse des 503 |
| **Mitigation** | Vérifier le mode dégradé, rétablir le chemin direct |
| **Propriétaire** | Responsable de l'application |
| **Échéance** | H-08 |

## R-04

| Attribut | Valeur |
| --- | --- |
| **Risque** | Régression du moteur ou d'un produit amont |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Réponse partielle, publications arrêtées |
| **Mitigation** | Épingler les versions, tester le contrat avant mise à jour |
| **Propriétaire** | Développeur |
| **Échéance** | H-07 |

## R-05

| Attribut | Valeur |
| --- | --- |
| **Risque** | Données envoyées hors du poste |
| **Probabilité · impact · exposition** | Faible · Élevé · Moyenne |
| **Signal précoce** | 503 alors que le moteur répond : cloud non déclaré désactivé |
| **Mitigation** | Destination locale ou nommée, cloud du moteur vérifié avant chaque envoi ; couper la route, vérifier les sorties |
| **Propriétaire** | Exploitant |
| **Échéance** | H-10 |

## R-06

| Attribut | Valeur |
| --- | --- |
| **Risque** | Famine des petits clients |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Attente différente selon le client |
| **Mitigation** | Une file par client, puis rejouer la charge |
| **Propriétaire** | Développeur |
| **Échéance** | M2 |

## R-07

| Attribut | Valeur |
| --- | --- |
| **Risque** | Attente maximale trop courte |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Pire file mesurée : 8,5 s d'attente pour 10 s ([mesures M1](../../benchmarks/m1/mesures-passerelle.md#attente-et-charge)) |
| **Mitigation** | Suivre les 429 ; réduire la file ou allonger l'attente dans le total de 30 s |
| **Propriétaire** | Développeur |
| **Échéance** | H-10 |

## R-08

| Attribut | Valeur |
| --- | --- |
| **Risque** | Consigne parasite suivie par le modèle |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | Articles piégés non suivis ; un essai ajouté sur dix l'est encore ([mesures M1](../../benchmarks/m1/mesures-passerelle.md#consignes-parasites)) |
| **Mitigation** | Texte balisé et consigne rappelée après lui ; n'ouvrir aucun outil ; rejouer les pièges à chaque changement de modèle ou de prompt. ARGOS rejette un lien absent des entrées ; une phrase injectée recopiée traverse sa validation ([recette](../../benchmarks/m1/recette-argos.md#points-prouvés-par-les-tests-dargos)) |
| **Propriétaire** | Développeur |
| **Échéance** | H-10 |

## R-09

| Attribut | Valeur |
| --- | --- |
| **Risque** | Premier chargement plus long que l'échéance |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyen |
| **Signal précoce** | Plus de 120 s relevées en M0 à la première lecture des poids ; sous Compose avec un cache de calcul CUDA vide, 100 s de chargement puis 80 s de première inférence, au-delà de l'échéance de 30 s d'une demande ([rapport](../../benchmarks/m1/qualification-compose.md#première-demande)) |
| **Mitigation** | La passerelle charge le modèle, réussit une inférence d'échauffement, puis se déclare prête ; volume de cache CUDA conservé ; ARGOS supporte l'absence. L'échauffement a lieu une fois par processus : un moteur recréé sans cache sous une passerelle en service expose de nouveau les demandes suivantes |
| **Propriétaire** | Exploitant |
| **Échéance** | Prochaine mise en service sous Compose |

## R-10

| Attribut | Valeur |
| --- | --- |
| **Risque** | Mémoire graphique retenue par la passerelle |
| **Probabilité · impact · exposition** | Moyenne · Moyen · Moyenne |
| **Signal précoce** | 4,4 Gio tenus tant que la passerelle tourne, sur un GPU que d'autres moteurs utilisent |
| **Mitigation** | Arrêter la passerelle hors usage ; régler `heimdall.engine.keep-alive` |
| **Propriétaire** | Exploitant |
| **Échéance** | H-10 |

## R-11

| Attribut | Valeur |
| --- | --- |
| **Risque** | Mise à jour d'Ollama qui change l'espace vectoriel |
| **Probabilité · impact · exposition** | Moyenne · Élevé · Élevée |
| **Signal précoce** | Version du moteur différente de la référence ; cosinus des textes témoins sous 0,999 ([mesure](../../benchmarks/m2/signature-vectorielle.md)) |
| **Mitigation** | Version de référence du moteur dans la signature ; qualifier une version avant de la déployer ([DATA-001](../adr/DATA-001-compatibilite-vectorielle.md)) |
| **Propriétaire** | Exploitant |
| **Échéance** | M2 |

## R-12

| Attribut | Valeur |
| --- | --- |
| **Risque** | Profil `EMBEDDED` jamais prêt : son `num_predict` coupe la réponse de préchauffage |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Sonde de disponibilité en 503 et journal `model not warmed up: BAD_RESPONSE` avec un manifeste valide ; constaté avec un `num_predict` de 16 lors de l'[essai H-20](../../benchmarks/h20/rapport.md) |
| **Mitigation** | Hypothèse à valider : la réponse est coupée par le moteur ; preuve nécessaire, le `done_reason` du préchauffage. Watchtower qualifie un `num_predict` qui laisse sa place à la réponse ([ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md)) |
| **Propriétaire** | Exploitant |
| **Échéance** | Premier profil `EMBEDDED` mis en service |

## R-13

| Attribut | Valeur |
| --- | --- |
| **Risque** | Failles connues d'`orjson` 3.13.0, installé avec le candidat LiteLLM du banc : [GHSA-x24x-6cph-g679](https://github.com/advisories/GHSA-x24x-6cph-g679) (critique), [GHSA-8w9h-qcf8-jg86](https://github.com/advisories/GHSA-8w9h-qcf8-jg86) et [GHSA-gxwc-9pfr-x84p](https://github.com/advisories/GHSA-gxwc-9pfr-x84p) (hautes), [GHSA-xx49-6mph-j9xm](https://github.com/advisories/GHSA-xx49-6mph-j9xm) (moyenne) |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Version corrigée d'`orjson` publiée ; nouvelle campagne prévue avec LiteLLM ; alerte Dependabot sur `benchmarks/candidates/litellm` |
| **Mitigation** | Accepté par le propriétaire le 22 décembre 2026 : aucune version corrigée n'est publiée et LiteLLM 1.108.26 est figé par les [mesures M0](../../benchmarks/m0/rapport-m0.md). Conditions : banc seulement, boucle locale, corpus synthétique. La passerelle n'utilise pas `orjson`. Avant tout nouvel usage de LiteLLM, réexaminer l'acceptation |
| **Propriétaire** | Propriétaire |
| **Échéance** | Prochain usage de LiteLLM, au plus tard le 31 mars 2027 |

## R-14

| Attribut | Valeur |
| --- | --- |
| **Risque** | Débit non limité : un processus local peut répéter sans fin des demandes refusées, ou ouvrir des connexions |
| **Probabilité · impact · exposition** | Faible · Moyen · Faible |
| **Signal précoce** | Lignes `client=unknown outcome=UNAUTHENTICATED` ou `connection closed reason=…` en rafale ; processeur occupé sans demande admise |
| **Mitigation** | Accepté en boucle locale ([SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md)) : ni limitation du débit, ni comptage des échecs d'authentification. Chaque demande se lit en 10 s au plus et ne prend aucune place d'admission avant son autorisation (ENT-01, ENT-02). Elle fait conserver au plus 262 144 octets ; un corps annoncé plus grand est refusé, puis lu sans être conservé jusqu'à 4 Mio, au-delà desquels la connexion est fermée. En HTTP/2, cette fermeture termine aussi les autres demandes de la même connexion, donc du même client. Des en-têtes envoyés octet par octet ne sont bornés que par leur taille et par le délai d'inactivité. À réexaminer avant toute écoute hors de la boucle locale |
| **Propriétaire** | Propriétaire |
| **Échéance** | Première écoute hors de la boucle locale |

## D-01

| Attribut | Valeur |
| --- | --- |
| **Dette** | Mesures faites sur un poste de 48 Go |
| **Origine** | M0 |
| **Coût de portage** | Profil de 24 Go non prouvé |
| **Remboursement** | Rejouer le banc sur la cible |
| **Propriétaire** | Exploitant |
| **Échéance** | H-10 |

## D-02

| Attribut | Valeur |
| --- | --- |
| **Dette** | Inventions critiques non détectées automatiquement |
| **Origine** | M0 |
| **Coût de portage** | Relecture humaine à refaire si le modèle ou le prompt change |
| **Remboursement** | Faite pour le prompt de M0 ([relecture](../../benchmarks/m0/relecture.md)) et pour celui de la passerelle ([relecture](../../benchmarks/m1/relecture.md)) ; à refaire si le modèle ou le prompt change |
| **Propriétaire** | Propriétaire |
| **Échéance** | H-10 |

## D-03

| Attribut | Valeur |
| --- | --- |
| **Dette** | Contrôles non exécutés en CI |
| **Origine** | M0 |
| **Coût de portage** | Vérification locale seulement |
| **Remboursement** | Écrire les workflows |
| **Propriétaire** | Développeur |
| **Échéance** | H-09 |

## D-05

| Attribut | Valeur |
| --- | --- |
| **Dette** | Sortie réseau du profil Compose non éprouvée par un essai |
| **Origine** | H-10 : le profil est écrit et recetté, mais la recette observe les connexions sans en tenter une hors de la boucle locale |
| **Coût de portage** | L'absence de route sortante repose sur la configuration (réseau d'inférence interne, pas de NAT sur le réseau des clients), pas sur un essai |
| **Remboursement** | Essai avec un pare-feu sortant ou un poste hors réseau |
| **Propriétaire** | Exploitant |
| **Échéance** | Première mise en service |

## D-06

| Attribut | Valeur |
| --- | --- |
| **Dette** | Réponse 413 sans corps JSON, parfois perdue, pour un envoi fragmenté de plus de 262 144 octets |
| **Origine** | Limite du serveur HTTP, qui coupe pendant la lecture |
| **Coût de portage** | Écart annoncé dans le [contrat](../../api/heimdall.yaml), pour un client qui n'annonce pas la taille. ARGOS envoie moins de 64 Kio |
| **Remboursement** | Borner la lecture dans la passerelle |
| **Propriétaire** | Développeur |
| **Échéance** | H-10 |

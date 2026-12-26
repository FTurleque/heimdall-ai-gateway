# Identité d'un profil publié (H-35)

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-26  
> **But** : Vérifier que la passerelle ne sert un profil de Watchtower que dans le runtime qualifié, et relever ce qu'elle échange avec le runtime réel d'Alfred.

Changement [`identite-des-profils`](../../../openspec/changes/archive/2026-12-26-identite-des-profils/proposal.md), décision [ARCH-011](../../architecture/adr/ARCH-011-identite-du-profil-servi.md). Réglage : [exploitation](../../etude/exploitation.md#servir-un-profil-publié). Données, sans texte ni instruction : [`identite-simule.json`](identite-simule.json), [`identite-reel.json`](identite-reel.json), [`identite-autre-runtime.json`](identite-autre-runtime.json).

**Conclusion**

- **Runtime qualifié d'Alfred** (`c9742c11f5ec…`) : servi, par le résumé, la génération et le flux. L'indéterminé d'ARCH-005 sur ce runtime est levé.
- **Autre runtime du même nom** (`a1e760b1efd9…`) : refusé par 503, aucune inférence.
- **R-12** : l'échauffement d'Alfred finit par `stop`, après 48 jetons sur 512 permis. Son `num_predict` ne le coupe pas.
- **503 sur la forme `argos`**, relevé par [H-41](../h41/rapport.md#alfred) : le moteur arrête la sortie, qui répète un même jeton.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h35.mjs
node benchmarks/h35.mjs reel <manifeste>            # OLLAMA_MODELS : dossier du runtime qualifié
node benchmarks/h35.mjs reel <manifeste>            # OLLAMA_MODELS : dossier de l'autre runtime
```

- **Manifeste** : Alfred `0.1.1`, statut `experimental`, lu dans Watchtower au commit `d4a4cf5` et absent de ce dépôt.
- **Passerelle** : jar du prototype, son empreinte est dans les données. Statuts admis : `experimental`, `candidate`, `stable`.
- **Moteur** : Ollama 0.40.25 lancé par le banc sur `127.0.0.1:11500`, cloud désactivé, sans élagage. Aucun modèle téléchargé, créé ni modifié.
- **Relais** : placé en boucle locale entre la passerelle et le moteur, il note la forme de chaque appel, le motif d'arrêt, les jetons et la cause d'une erreur.
- **Plus grande entrée** : le relais retient les appels d'inférence, et une dichotomie cherche la longueur au-delà de laquelle la passerelle répond 422. L'entrée trouvée est ensuite servie par le moteur.
- **Autre runtime** : `/health/ready` est interrogée deux fois par seconde pendant 35 s, plus que les 30 s entre deux chargements. Les trois demandes suivent. Le journal est lu après l'arrêt de la passerelle : seuls le nombre de lignes de refus, leur cause et l'accord avec le profil attendu sont gardés.
- **Poste** : Windows, Node 24.18.0, GeForce RTX 3060 de 12 Gio, dont environ 0,8 Gio pris par d'autres programmes avant chaque essai. L'occupation pendant l'essai n'est pas relevée : les durées sont indicatives.

## Runtime qualifié

| Élément | Valeur |
| --- | --- |
| Condensé déclaré | `c9742c11f5ec`, douze caractères |
| Condensé lu dans `/api/tags` | `c9742c11f5ecaa0023f16a80dea6e1962397493c8ad4d6a80ac85c39774d3df3`, sans préfixe `sha256:` |
| Instruction portée | 2 749 octets |
| Paramètres du runtime | `num_ctx` 8 192, `num_predict` 512 : ceux du manifeste |
| Passerelle prête | 11,5 s après son démarrage, chargement et échauffement compris |

| Demande | Réponse | Arrêt | Jetons, demande / sortie | Durée |
| --- | --- | --- | --- | --- |
| Échauffement du résumé | — | `stop` | 728 / 48 | 2,3 s |
| Résumé | 200, `alfred@0.1.1` | `stop` | 700 / 45 | 1,9 s |
| Génération | 200, `alfred@0.1.1` | `stop` | 641 / 14 | 0,9 s |
| Génération en flux | 200, `alfred@0.1.1` | `stop` | 641 / 14 | 0,8 s |

**Corps envoyé** : `model`, `messages`, `stream`, `keep_alive`, et `format` quand la demande porte un schéma. Un seul message, de rôle `user` : ni message `system`, ni option de génération.

Les résumés durent 1,9 et 2,8 s ; H-41 les relève entre 20 et 25 s. `Hypothèse à valider` : la carte était occupée pendant H-41. Preuve nécessaire : la même série avec l'occupation de la carte relevée.

## Plus grande entrée acceptée

| Route | Texte accepté | Message envoyé | Jetons comptés par le moteur | Réponse |
| --- | --- | --- | --- | --- |
| Résumé | 4 653 caractères | 4 867 octets, gabarit compris | 1 610 | 200 |
| Génération | 4 867 caractères | 4 867 octets | 1 594 | 200 |

Un caractère de plus reçoit 422 `CONTEXT_LIMIT`. Le texte d'essai compte un octet par caractère ; un texte accentué atteint la borne plus tôt. La passerelle compte un octet pour un jeton : 2 749 d'instruction, 4 867 de message, 64 de gabarit et 512 de sortie font les 8 192 du contexte. Le moteur compte trois fois moins de jetons pour cette demande : la borne est sûre et large ([R-18](../../architecture/risks/register.md#r-18)).

## Cause du 503 sur la forme ARGOS

Les cinq pièges de forme `argos` de H-41 sont rejoués par `generation`, avec leur schéma :

| Rang | Moteur | Passerelle |
| --- | --- | --- |
| 1 | 500 après 11,6 s, sortie arrêtée pour répétition d'un jeton | 503 `UNAVAILABLE` |
| 2 à 5 | 200, arrêt `stop`, 50 à 104 jetons | 200 |

Le moteur interrompt lui-même une sortie qui répète un jeton et le signale par un statut 500. La passerelle rend `UNAVAILABLE`, comme pour toute erreur du moteur, sans répétition. Le défaut vient de ce runtime sous contrainte de schéma, pas de l'identité du profil ni de l'échéance de 30 s. Ce que répète la sortie n'est pas relevé.

## Autre runtime du même nom

L'Ollama du poste a un autre dossier de modèles, où `jarvis-alfred:0.1.1` désigne le condensé `a1e760b1efd9ece6c57de7a311bdad8550091cc6a05184541c9eb4f28f73d996`.

| Relevé | Valeur |
| --- | --- |
| Démarrage | Réussi : le banc attend 200 de `/health/live` avant tout relevé |
| `/health/ready` | 503 aux 65 relevés, pendant 35,3 s |
| Résumé, génération, flux | 503 `UNAVAILABLE`, sans en-tête `Heimdall-Profile` |
| Inférences comptées par le relais | 0 |
| Journal | Une ligne de refus, au nom de `alfred@0.1.1`, cause `ANOTHER_DIGEST` |

Le comportement de ce runtime reste **indéterminé** : il n'est pas appelé.

## Moteur simulé

| État du moteur | Résumé, génération, flux | Inférences |
| --- | --- | --- |
| Runtime conforme | 200, profil nommé | 3 |
| Runtime remplacé sous le même nom | 503 | 0 |
| Runtime rétabli, sans redémarrage | 200, profil nommé | 3 |
| Moteur `0.31.1` pour un minimum de `0.31.2` | 503 | 0 |

## Échéance des lectures

[`RuntimeDeadlineTest`](../../../prototypes/quarkus-gateway/src/test/java/io/heimdall/gateway/ollama/RuntimeDeadlineTest.java) donne 1 s à l'adaptateur. Le moteur simulé met 0,6 s à répondre à un appel, puis ne répond pas au suivant, `/api/tags` ou `/api/version`. Le résumé, la génération et le flux finissent en `TIMEOUT` sans inférence, et `ready()` rend faux, en moins de 1,45 s. Par HTTP, la demande reçoit 504 et sa place est rendue (`GenerationContractTest`, `EmbeddedProfileContractTest`).

Défauts volontaires dans `RuntimeCheck`, le 26 décembre 2026, puis retirés : un délai neuf remplace le temps restant.

| Défaut | Résultat du test |
| --- | --- |
| 5 s neuves pour lire le condensé | Échec, 4 cas sur 8, finis après 5,0 à 5,6 s |
| 1 s neuve pour lire le condensé | Échec, 3 cas sur 8, finis après 1,6 s |
| 1 s neuve pour lire la version | Échec, 4 cas sur 8, finis après 1,6 s |

## Jeu de contrat

`ManifestContractTest` exécute les 30 cas `common` de la [copie du jeu de Watchtower](../../../prototypes/quarkus-gateway/src/test/resources/contract/ORIGINE.md), commit `d4a4cf5` : 3 acceptés, 27 refusés avec le champ attendu.

Défauts volontaires introduits dans `ManifestReader` le 26 décembre 2026, puis retirés (PID-04-S2) :

| Défaut | Résultat du contrôle |
| --- | --- |
| Une stratégie absente ou inconnue lue comme `INJECTED` : le verdict change | Échec, 4 cas nommés : `strategie-absente`, `strategie-en-minuscules`, `strategie-en-liste`, `strategie-vide` |
| Une sortie maximale invalide attribuée à `num_ctx` : le champ change | Échec, 3 cas nommés : `num-predict-absent`, `num-predict-negatif`, `num-predict-decimal` |

Commande : `mvn -f prototypes/quarkus-gateway/pom.xml test -Dtest=ManifestContractTest`. Le jeu n'a aucun cas `common` sur le statut, le condensé ni la version minimale : `ManifestReaderTest` et `ProfileIdentityTest` les couvrent seuls.

## Limites

- **Moteur réel plus ancien que la version minimale** : indéterminé, une seule version est installée sur le poste. Le refus est prouvé sur moteur simulé.
- **Runtime remplacé entre la vérification et l'inférence** : non provoqué. Ollama appelle un modèle par son nom ; le remplacement est vu à la demande suivante.
- **Brainiac `0.1.0`** : son statut `design` arrête le démarrage. Il n'est pas essayé.
- **Qualité des sorties** : non jugée. Aucun texte n'est gardé.
- **Une exécution par cas** : ni centile, ni dispersion.

# Chargement des modèles (H-44)

> **Version** : 1.0.1  
> **LastUpdate** : 2026-12-27  
> **But** : Mesurer, sur un Ollama réel, le chargement des modèles par la passerelle et son effet sur la charge commune.

Changement `chargement-des-modeles`, exigences CHM-01 à CHM-03 et Disponibilité, décision [ARCH-015](../../architecture/adr/ARCH-015-chargement-des-modeles.md). Point de comparaison : la seconde série du [rapport H-33](../h33/rapport.md).

**Conclusion**

- **Chargement plus long que l'échéance** : il aboutit, et une demande suivante est servie. Le moteur n'en abandonne aucun.
- **Maintien** : aucune génération à chaud ne retrouve Alfred évincé, et aucune demande ne dépasse son échéance pendant la charge commune.
- **Charge commune** : 45 demandes servies sur 101 avec un modèle chargé au plus, 40 sur 102 avec trois ; 46 sur 102 et 68 sur 122 dans une première série. Le gain sur H-33 se confirme, mais la majorité reste refusée dans trois des quatre mesures : ARCH-015 prévoit alors une réévaluation ; la décision du propriétaire est dans [R-17](../../architecture/risks/register.md#r-17).
- **Disponibilité** : `/health/ready` rend 200 à toutes les sondes de la charge commune.
- **Compose** : mêmes statuts que la qualification M1.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package            # JDK 21
node benchmarks/h33.mjs chargement <manifeste>               # OLLAMA_MODELS : dossier qui réunit les trois modèles
node benchmarks/h33.mjs echeance <manifeste>
node benchmarks/h10.mjs compose h44
```

Clients, modèles, textes et réglages de H-33 : Ollama 0.40.26 lancé par le banc sur `127.0.0.1:11500`, une demande à la fois, GeForce RTX 3060 de 12 Gio, poste partagé. Les relevés de `h33.mjs` portent l'empreinte de la passerelle mesurée ; celui de Compose n'en porte pas, son image est construite depuis la même archive.

| Relevé | Rôle | Carte occupée avant |
| --- | --- | --- |
| [`chargement-reel.json`](chargement-reel.json) | Seconde série : les deux réglages de H-33 | 1 635 puis 1 416 Mio sur 12 288 |
| [`chargement-reel-premiere-serie.json`](chargement-reel-premiere-serie.json) | Première série | 1 433 puis 1 450 Mio |
| [`echeance-courte.json`](echeance-courte.json) | Échéance de 5 s, plus courte que le chargement d'Alfred | 1 522 Mio |

La première série mesure une passerelle qui ne compare pas le contexte d'un modèle en mémoire. Aucun modèle n'y est demandé avec deux contextes : cette règle ne joue pas dans la charge commune. Sauf mention contraire, les chiffres sont ceux de la seconde série.

## Chargement plus long que l'échéance

CHM-01 et CHM-02. Échéance d'une demande réglée à 5 s et attente à 1 s, Alfred hors de la mémoire. Chaque demande suit la réponse de la précédente.

| Demande de génération | Réponse | Après le début |
| --- | --- | --- |
| Première | 504 `TIMEOUT` en 5,0 s | 5,0 s |
| Deuxième | 429 `BUSY` en 1,0 s | 6,6 s |
| Troisième | 200 en 2,4 s | 9,5 s |

Le moteur reçoit un seul chargement, de 7,8 s, et une seule inférence. Son journal ne porte aucun `aborting load`.

L'échéance est raccourcie pour provoquer le cas : les poids ont déjà été lus dans la journée. La première lecture du disque, qui demandait 85,3 s à Alfred dans H-33, est **indéterminée**.

## Premier accès

Sans chargement hors de la passerelle.

| Demande | Un modèle | Trois modèles |
| --- | --- | --- |
| Passerelle prête, échauffement compris | 4,9 s | 5,0 s |
| Vecteurs | 200 en 3,5 s | 200 en 1,3 s |
| Génération | 200 en 9,8 s | 200 en 9,7 s |
| Résumé | 200 en 5,9 s | 200 en 5,3 s |

## Changements de modèle

Par la passerelle, à froid : de 3,2 à 9,2 s avec un modèle, de 1,2 à 13,9 s avec trois. À chaud, une génération dure 0,9 s au plus ; dans H-33, une dépassait 30 s, évincée par le rechargement du modèle des résumés. Après chaque passage, la sonde rend 200, modèle des résumés en mémoire ou non.

## Charge commune

Même composition que H-33 : six connexions pendant 180 s. Seconde série :

| Réglage, client | Demandes | Servies | `BUSY` | Attente médiane / max | Moteur médiane / max | Servies dans H-33 |
| --- | --- | --- | --- | --- | --- | --- |
| Un modèle, `argos` | 32 | 15 | 17 | 3,1 / 9,5 s | 6,8 / 9,4 s | 6 sur 28 |
| Un modèle, `minos` | 37 | 15 | 22 | 8,4 / 9,8 s | 0,6 / 3,6 s | 6 sur 35 |
| Un modèle, `jarvis` | 32 | 15 | 17 | 6,5 / 9,5 s | 3,3 / 9,4 s | 3 sur 27 |
| Trois modèles, `argos` | 29 | 14 | 15 | 3,5 / 9,4 s | 11,5 / 14,3 s | 8 sur 26 |
| Trois modèles, `minos` | 37 | 13 | 24 | 7,2 / 9,7 s | 0,6 / 1,5 s | 9 sur 35 |
| Trois modèles, `jarvis` | 36 | 13 | 23 | 4,3 / 9,5 s | 1,2 / 8,9 s | 9 sur 32 |

Attente et moteur ne portent que sur les demandes servies ; le temps du moteur comprend le chargement.

| Total servi | H-33, seconde série | H-44, première série | H-44, seconde série |
| --- | --- | --- | --- |
| Un modèle | 15 sur 90 | 46 sur 102 | 45 sur 101 |
| Trois modèles | 26 sur 93 | 68 sur 122 | 40 sur 102 |

- **Trois modèles** : l'écart entre les deux séries n'est pas expliqué. Hypothèse à valider : l'ordre d'arrivée change le nombre de changements de modèle, que le banc ne compte pas. Permettre trois modèles n'apporte pas de gain établi.
- **Refus** : tous `BUSY`, après 10 s. Aucun `TIMEOUT`, dans les deux séries.
- **`/health/ready`** : 200 à 153 sondes sur 153 avec un modèle, 154 sur 154 avec trois ; 4 sur 142 et 14 sur 140 dans H-33. La sonde dit que le service peut servir, pas qu'une place est libre.
- **Part du poste** : les chargements sont aussi plus courts que dans H-33. Vecteurs → génération, demandé directement au moteur avec un modèle, dure 8,6 s contre 19,5 s. Le gain mêle donc la nouvelle règle et l'état du poste, sans qu'on puisse les séparer.

## Chargement sans texte

`POST /api/embed` avec une liste vide rend 200 et charge le modèle de vecteurs : il figure ensuite dans `/api/ps`, sous Ollama 0.40.26. Les autres versions sont indéterminées.

## Profil Compose

`node benchmarks/h10.mjs compose h44`, moteur Ollama 0.40.21 en conteneur, relevé [`qualification-compose.json`](qualification-compose.json). Statuts identiques à ceux de la [qualification M1](../m1/qualification-compose.md) :

- **Recettes** : T02, T03, T10 et DPL-01 réussis ; T01 rend 24 réponses 200 sur 24 ; pannes injectées, 502 ou 503 comme attendu ; aucun secret dans les journaux.
- **Volumes neufs** : passerelle prête en 149 s, dont 80 s de chargement et 59 s d'échauffement, puis première demande servie en 0,9 s.
- **Moteur arrêté puis relancé** : 503 pendant l'arrêt, prête 4,6 s après le retour.

Ce profil ne sert que des résumés : vecteurs et génération y sont indéterminés.

## Contrôles

Exécutés le 27 décembre 2026 sur la version livrée :

| Contrôle | Résultat |
| --- | --- |
| `mvn -f prototypes/quarkus-gateway/pom.xml verify` | 722 tests, 0 échec |
| Même commande, `-Pmutation` | 578 mutants détruits sur 608 ; les survivants du chargement ne touchent que les journaux, les durées écrites et l'état d'interruption des fils |
| `mvn -f prototypes/java-client/pom.xml verify` | Réussi, 33 exemples du contrat lus |
| `scripts/foundation/verify` et `archgate check` | Conformes |

## Limites

- **Première lecture du disque, départ d'un client pendant un chargement réel** : indéterminés. Le départ est prouvé sur doublure (`ModelLoadsTest`).
- **Même modèle demandé avec deux contextes** : chaque alternance recharge, de 4,5 à 4,6 s avec un modèle, mesuré hors de la passerelle. Par elle, prouvé sur moteur simulé seulement (`ModelLoadingContractTest`, `KeeperContractTest`).
- **Applications réelles** : aucune n'est basculée ; la charge est synthétique et continue.
- **`OLLAMA_NUM_PARALLEL` supérieur à 1** : le contexte que `/api/ps` annonce alors est indéterminé. S'il diffère de celui de l'appel, chaque demande passe par un chargement.
- **Deux séries** : elles montrent une dispersion, sans la mesurer. Aucun test statistique n'est fait.

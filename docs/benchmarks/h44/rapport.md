# Chargement des modèles (H-44)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-27  
> **But** : Mesurer, sur un Ollama réel, le chargement des modèles par la passerelle et son effet sur la charge commune.

Changement `chargement-des-modeles`, exigences CHM-01 à CHM-03 et Disponibilité, décision [ARCH-015](../../architecture/adr/ARCH-015-chargement-des-modeles.md). Point de comparaison : la seconde série du [rapport H-33](../h33/rapport.md).

**Conclusion**

- **Chargement plus long que l'échéance** : il aboutit, et une demande suivante est servie. Le moteur n'en abandonne aucun.
- **Maintien** : aucune génération à chaud ne retrouve Alfred évincé, et aucune demande ne dépasse son échéance pendant la charge commune.
- **Charge commune** : 46 demandes servies sur 102 avec un modèle chargé au plus, 68 sur 122 avec trois. Avec un seul modèle, la majorité reste refusée : ARCH-015 prévoit alors une réévaluation.
- **Disponibilité** : `/health/ready` rend 200 à toutes les sondes.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package            # JDK 21
node benchmarks/h33.mjs chargement <manifeste>               # OLLAMA_MODELS : dossier qui réunit les trois modèles
node benchmarks/h33.mjs echeance <manifeste>
```

Clients, modèles, textes et réglages de H-33 : Ollama 0.40.26 lancé par le banc sur `127.0.0.1:11500`, une demande à la fois, GeForce RTX 3060 de 12 Gio, poste partagé. Les relevés portent l'empreinte de la passerelle mesurée.

| Relevé | Rôle | Carte occupée avant |
| --- | --- | --- |
| [`chargement-reel.json`](chargement-reel.json) | Les deux réglages de H-33 | 1 433 puis 1 450 Mio sur 12 288 |
| [`echeance-courte.json`](echeance-courte.json) | Échéance de 5 s, plus courte que le chargement d'Alfred | 1 491 Mio |

## Chargement plus long que l'échéance

CHM-01 et CHM-02. Échéance d'une demande réglée à 5 s et attente à 1 s, Alfred hors de la mémoire. Chaque demande suit la réponse de la précédente.

| Demande de génération | Réponse | Après le début |
| --- | --- | --- |
| Première | 504 `TIMEOUT` en 5,0 s | 5,0 s |
| Deuxième | 429 `BUSY` en 1,0 s | 6,6 s |
| Troisième | 200 en 1,4 s | 8,5 s |

Le moteur reçoit un seul chargement, de 6,4 s, et une seule inférence. Son journal ne porte aucun `aborting load`.

L'échéance est raccourcie pour provoquer le cas : les poids ont déjà été lus dans la journée. La première lecture du disque, qui demandait 85,3 s à Alfred dans H-33, est **indéterminée**.

## Premier accès

Sans chargement hors de la passerelle.

| Demande | Un modèle | Trois modèles |
| --- | --- | --- |
| Passerelle prête, échauffement compris | 7,0 s | 4,4 s |
| Vecteurs | 200 en 3,7 s | 200 en 1,2 s |
| Génération | 200 en 12,7 s | 200 en 9,2 s |
| Résumé | 200 en 5,1 s | 200 en 4,8 s |

## Changements de modèle

Par la passerelle, à froid : de 2,9 à 9,2 s avec un modèle, de 1,2 à 8,8 s avec trois. À chaud, une génération dure 0,9 s au plus ; dans H-33, une dépassait 30 s, évincée par le rechargement du modèle des résumés. Après chaque passage, la sonde rend 200, modèle des résumés en mémoire ou non.

## Charge commune

Même composition que H-33 : six connexions pendant 180 s.

| Réglage, client | Demandes | Servies | `BUSY` | Attente médiane / max | Moteur médiane / max | Servies dans H-33 |
| --- | --- | --- | --- | --- | --- | --- |
| Un modèle, `argos` | 33 | 16 | 17 | 2,9 / 9,9 s | 6,1 / 9,1 s | 6 sur 28 |
| Un modèle, `minos` | 36 | 15 | 21 | 6,1 / 9,8 s | 3,2 / 4,5 s | 6 sur 35 |
| Un modèle, `jarvis` | 33 | 15 | 18 | 7,7 / 9,7 s | 3,2 / 8,4 s | 3 sur 27 |
| Trois modèles, `argos` | 36 | 22 | 14 | 1,8 / 9,1 s | 8,2 / 12,0 s | 8 sur 26 |
| Trois modèles, `minos` | 43 | 23 | 20 | 2,8 / 9,8 s | 0,6 / 1,5 s | 9 sur 35 |
| Trois modèles, `jarvis` | 43 | 23 | 20 | 2,3 / 9,9 s | 0,8 / 1,2 s | 9 sur 32 |

Attente et moteur ne portent que sur les demandes servies ; le temps du moteur comprend le chargement.

- **Refus** : tous `BUSY`, après 10 s. Aucun `TIMEOUT`.
- **`/health/ready`** : 200 à 154 sondes sur 154 avec un modèle, 156 sur 156 avec trois ; 4 sur 142 et 14 sur 140 dans H-33. La sonde dit que le service peut servir, pas qu'une place est libre.
- **Part du poste** : les chargements sont aussi plus courts dans cette série. Vecteurs → génération, demandé directement au moteur avec un modèle, dure 8,7 s contre 19,5 s dans H-33. Le gain mêle donc la nouvelle règle et l'état du poste, sans qu'on puisse les séparer.

## Chargement sans texte

`POST /api/embed` avec une liste vide rend 200 et charge le modèle de vecteurs : il figure ensuite dans `/api/ps`, sous Ollama 0.40.26. Les autres versions sont indéterminées.

## Limites

- **Première lecture du disque, départ d'un client pendant un chargement réel** : indéterminés. Le départ est prouvé sur doublure (`ModelLoadsTest`).
- **Même modèle demandé avec deux contextes** : chaque alternance recharge, de 4,3 à 5,2 s avec un modèle, mesuré hors de la passerelle. Par elle, prouvé sur moteur simulé seulement (`ModelLoadingContractTest`, `KeeperContractTest`).
- **Applications réelles** : aucune n'est basculée ; la charge est synthétique et continue.
- **Une exécution par série** : aucune dispersion n'est établie.

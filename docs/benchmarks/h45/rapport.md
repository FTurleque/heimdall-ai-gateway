# Mutation de la passerelle sur quatre fils (H-45)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-28  
> **But** : Comparer la durée et le décompte de mutants de la passerelle avec un et quatre fils.

Changement `fiabiliser-ci-et-contexte`, constat AUD-DEP-13. Point de comparaison : 578 mutants détruits sur 608 au [rapport H-44](../h44/rapport.md).

**Conclusion** : quatre fils gardent le même décompte et divisent par trois la durée de la phase PIT sur le poste.

## Méthode

```powershell
prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml verify -Pmutation   # JDK 21
```

Relevé du 28 décembre 2026. Poste Windows, 16 processeurs logiques, PIT 1.31.1. JDK 21.0.13.1. Code : commit `c4df6c9` pour la première, `222a11f` pour la deuxième, le même avec `<threads>4</threads>` pour les deux dernières. Le code Java est identique dans les quatre. Empreintes des fichiers jar : non relevées.

## Relevé

| Exécution | Fils | Phase PIT | Commande complète | Mutants détruits | Dont par expiration |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 1 | 1 114 s | 22 min 37 s | 578 sur 608 | 46 |
| 2 | 1 | 1 189 s | 23 min 34 s | 578 sur 608 | 45 |
| 3 | 4 | 378 s | 10 min 31 s | 578 sur 608 | 44 |
| 4 | 4 | 339 s | 11 min 22 s | 578 sur 608 | 46 |

Le nombre de survivants de chaque mutateur est le même dans les quatre exécutions, et les 722 tests passent à chacune.

## Limites

- D'autres travaux occupaient le poste pendant la première exécution ; pour les suivantes, la charge n'est pas relevée. Ces durées comparent, elles ne promettent pas.
- Durée du job « Mutation » avec quatre fils : 18 min 18 s sur la [pull request 115](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/52616683995) et 18 min 32 s sur [`main`](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/52619841730), le 29 décembre 2026, avec le périmètre élargi par H-47. Avec un seul fil pour la passerelle, il a duré 21 minutes ([exécution du 27 décembre 2026](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/52154256059)).

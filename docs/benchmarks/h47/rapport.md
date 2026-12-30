# Mutation et couverture de la réception et du moteur (H-47)

> **Version** : 1.0.0  
> **LastUpdate** : 2026-12-28  
> **But** : Relever la mutation et la couverture de `rest` et `ollama`, nommer les mutants survivants et fonder le seuil de 90 %.

Changement `renforcer-tests-java`, constats AUD-TST-11 et AUD-TST-18. Point de comparaison : 578 mutants détruits sur 608, sur `domain`, `application` et `watchtower` seuls, au [rapport H-45](../h45/rapport.md).

**Conclusion** : avec des tests sans Quarkus pour ces deux paquets, 1 052 mutants sur 1 096 sont détruits, soit 96 %. Le seuil de 90 % tient dans les deux modules. Aucun survivant relevé ne supprime un refus.

## Méthode

```powershell
prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml verify -Pmutation "-DoutputFormats=HTML,XML"   # JDK 21
prototypes/quarkus-gateway/mvnw -B -f prototypes/java-client/pom.xml verify -Pmutation "-DoutputFormats=HTML,XML"
```

Relevé du 28 décembre 2026. Poste Windows, 16 processeurs logiques, PIT 1.31.1 sur quatre fils, JDK 21.0.13.1.

| Exécution | Code |
| --- | --- |
| Départ | Commit `44ad73f`, avant H-47, avec `rest` et `ollama` ajoutés à `targetClasses`, sans test nouveau, seuil de 75 % |
| Intermédiaire | Tests nouveaux, avant ceux des refus qui survivaient encore, seuil de 75 % |
| Finale | Code livré par H-47, seuil de 90 % |
| Client | Code livré par H-47, seuil de 90 % |

## Relevé

| Exécution | Tests | Phase PIT | Commande complète | Mutants détruits | Dont par expiration |
| --- | ---: | ---: | ---: | ---: | ---: |
| Départ | 722 | 824 s | 21 min 39 s | 845 sur 1 096 (77 %) | 58 |
| Intermédiaire | 925 | 532 s | 13 min 08 s | 1 046 sur 1 096 (95 %) | 72 |
| Finale | 933 | 708 s | 16 min 22 s | 1 052 sur 1 096 (96 %) | 72 |
| Client | 136, dont 6 sautés | 101 s | 2 min 14 s | 218 sur 220 (99 %) | 9 |

| Paquet | Mutants détruits au départ | Mutants détruits à la fin | Branches couvertes au départ | Branches couvertes à la fin |
| --- | ---: | ---: | ---: | ---: |
| `rest` | 93 sur 232 (40 %) | 222 sur 232 (96 %) | 153 sur 164 | 158 sur 164 (96 %) |
| `ollama` | 175 sur 256 (68 %) | 251 sur 256 (98 %) | 217 sur 232 | 230 sur 232 (99 %) |
| `domain` | 386 sur 396 (97 %) | 387 sur 396 (98 %) | 411 sur 433 | 411 sur 433 (95 %) |
| `application` | 136 sur 157 (87 %) | 137 sur 157 (87 %) | 100 sur 104 | 100 sur 104 (96 %) |
| `watchtower` | 55 sur 55 | 55 sur 55 | 62 sur 64 | 62 sur 64 (97 %) |

`GatewayConfig` est exclue : des interfaces sans corps. PIT ne crée aucun mutant dans `RequestCut`.

## Survivants

« Équivalent » : aucune entrée possible ne distingue le mutant du code. Numéros de ligne du code livré par H-47.

| Classe et ligne | Mutant | Lecture |
| --- | --- | --- |
| `rest.GenerationStream` 120 et 152 | Fin du flux retirée | Équivalent : le bloc `finally` ferme le flux |
| `rest.GenerationStream` 83, deux mutants | Conditions inversées | Équivalent quand le client part avant le premier fragment. Sinon, le premier fragment et le départ doivent arriver ensemble : aucun test ne provoque cette course |
| `rest.GenerationResource` 61 (deux), 85 et 104 ; `rest.VectorResource` 46 | Détail du journal vide | Texte du journal seulement ; la réponse ne change pas |
| `rest.GatewayFactory` 141 | Compteur d'instruction absent | Assemblage : le test sans Quarkus n'en observe pas l'effet |
| `ollama.EngineHttp` 85 | Lecture non fermée | L'annulation de l'échange, à la ligne suivante, arrête aussi la réponse |
| `ollama.EngineModels` 69, deux mutants | Position du `:` dans un nom de modèle | Équivalent pour un nom valide : seuls un `:` en tête ou juste avant un `/` les distinguent |
| `ollama.Deadlines` 21 | `<=` devient `<` | Distingue une échéance atteinte à la nanoseconde exacte |
| `ollama.OllamaAdapter` 390 | Résultat `null` | Méthode privée jamais appelée |
| `domain.RuntimeStates` 37 (deux), 38, 42 et 43 | Journal retiré ou répété | Le refus, à la ligne 45, ne dépend pas de ces conditions |
| `domain.GenerationRoute` 121 | Capacité initiale d'une liste | Équivalent |
| `domain.VectorBatch` 53, `domain.VectorSignature` 34 et 35, `application.Admitter` 55 | Borne décalée d'une valeur | La borne reste ; sa valeur exacte n'a pas de test |
| `application.ModelKeeper`, neuf mutants ; `application.InstructionMeter`, quatre ; `application.ModelLoads`, cinq | Journal, durée du journal, interruption rétablie | Aucune réponse à une application n'en dépend |
| `application.ModelLoads` 81 | Échéance de l'arrêt déjà passée | L'arrêt du service n'attend plus la fin des chargements qu'il interrompt. Le test le voit ou non selon la vitesse des fils |
| `EventReader` 64 et 65, client | `<` devient `<=` | Distingue une ligne qui commence par `:`, un commentaire ignoré dans les deux cas |

Deux exécutions ne laissent pas toujours les mêmes survivants : `ModelLoads` 81 est détruit dans une exécution précédente, à trois tests près la même, de 13 min 21 s.

## Refus retirés volontairement

Chaque défaut est posé seul, puis retiré.

| Défaut | Contrôle en échec |
| --- | --- |
| Classe `Unlisted` ajoutée à `rest`, dans aucune liste | `MutationScopeTest.changesOrExcludesEveryClass` |
| `GenerationResource` accepte une instruction qui n'est pas un texte | `GenerationResourceTest.refusesAnyOtherBodyWithoutInference` : 200 au lieu de 400 |
| `RuntimeCheck` accepte une autre empreinte que celle du profil | `OllamaAdapterTest.sendsNothingToARuntimeThatIsNotTheQualifiedOne` |
| `$` dans un nom de `targetClasses`, ou étoile au milieu d'un nom d'`excludedClasses` | `MutationScopeTest.readsEveryNameOfTheProfile` |
| Classe `GatewayConfigReader` inscrite dans `targetClasses`, mais écartée par `GatewayConfig*` | `MutationScopeTest.excludesNoOtherClassThanTheOnesNamed` |

## Ordre des classes de contrat

`GenerationContractTest` et `InteractiveGenerationContractTest` épuisent chacun le quota de leur propre application, `comete` et `dione`. Relevé du 28 décembre 2026, sur le code livré par H-47 :

```powershell
prototypes/quarkus-gateway/mvnw -B -f prototypes/quarkus-gateway/pom.xml test "-Dtest=GenerationContractTest,InteractiveGenerationContractTest"
```

L'ordre inverse demande `@Order(1)` sur `InteractiveGenerationContractTest`, posé le temps de l'essai, et deux options de plus, car Quarkus impose son propre ordre :

```powershell
'-Dquarkus.test.class-orderer=org.junit.jupiter.api.ClassOrderer$OrderAnnotation' '-Djunit.jupiter.testclass.order.default=org.junit.jupiter.api.ClassOrderer$OrderAnnotation'
```

| Fin | Ordre lu dans le journal | Applications, dans l'ordre du journal | Résultat |
| --- | --- | --- | --- |
| 4 h 49 | `GenerationContractTest`, puis `InteractiveGenerationContractTest` | `comete`, puis `dione` | 61 tests, aucun échec |
| 4 h 50 | `InteractiveGenerationContractTest`, puis `GenerationContractTest` | `dione`, puis `comete` | 61 tests, aucun échec |

## Limites

- Des constructions d'un autre projet occupaient le poste pendant l'exécution intermédiaire ; la charge des autres n'est pas relevée. Ces durées situent, elles ne promettent pas.
- Durée du job « Mutation », limitée à 40 minutes, avec ce périmètre : 18 min 18 s sur la [pull request 115](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/52616683995), le 29 décembre 2026.
- Un mutant détruit par expiration a dépassé le temps accordé par PIT : le test ne nomme pas le défaut.

# Proposal

## Why

L'audit du dépôt au commit `723c00f` (rapport hors dépôt) relève quatre faiblesses dans la mesure des tests Java. Chacune est relue sur `main` au commit `c6fb1f6`.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-TST-11 | Moyenne | `prototypes/quarkus-gateway/pom.xml` limite `targetClasses` à `domain`, `application` et `watchtower`, et la couverture par paquet à `domain` et `application`. `rest` et `ollama`, qui portent la réception HTTP et le dialogue avec le moteur, n'ont que la couverture globale |
| AUD-TST-12 | Faible | `EngineLines` refuse une réponse dont la taille totale, fins de ligne comprises, dépasse la borne ; aucun test ne nomme cette classe |
| AUD-TST-16 | Faible | `GenerationContractTest` et `InteractiveGenerationContractTest` consomment le même quota de `comete`, deux demandes par heure. Le second accepte 200 ou 429 selon l'ordre d'exécution |
| AUD-TST-18 | Faible | Le seuil de mutation est de 75 % dans les deux modules, alors que 578 mutants sur 608 sont détruits (`docs/benchmarks/h44/rapport.md`), soit 95 % : une régression de vingt points passerait |

## What Changes

- Mesurer la mutation et la couverture de `rest` et `ollama`, puis leur fixer un seuil.
- Tester `EngineLines` à la borne et juste au-delà.
- Donner à chaque classe de contrat sa propre application synthétique, et n'attendre qu'un code.
- Relever les seuils de mutation à 90 %, si les mesures le permettent.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Aucun comportement de la passerelle ne change ; seule la preuve se renforce.

### Modified Capabilities

Aucune.

## Hors périmètre

- La durée du job « Mutation » : `fiabiliser-ci-et-contexte` (H-45), préalable à ce changement.
- Les tests des refus nouveaux : `demarrage-strict` (H-48) et `exploitation-bornee` (H-49) écrivent les leurs.

## Impact

- **Type et jalon** : outillage, audit
- **Parties touchées** : Contrôles et CI, Réception HTTP, Moteur et disponibilité, Client de référence — tests seulement
- **Application et opérations** : aucune application ; les tests couvrent `summary`, `vectors` et `generation`
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun
- **ADR** : aucun ; ARCH-007 (accepté) fixe les paquets mesurés
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-47. Dépend de H-45
- **Documentation durable** : `docs/developer/controles.md`

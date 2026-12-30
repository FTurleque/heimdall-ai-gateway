# Proposal

## Why

Deux réglages sans effet utile laissent démarrer la passerelle.

| Réglage | [Existant vérifié] |
| --- | --- |
| `heimdall.admission.max-wait` | `rest/Lifecycle.java` ne la contrôle pas : à zéro ou sous zéro, toute demande qui devrait attendre reçoit `BUSY` (429), et la file ne sert à rien |
| `heimdall.clients.<alias>.token` et `.next-token` | `domain/ClientPolicy.java` accepte tout caractère. Le client Java refuse déjà un jeton hors de `[\x21-\x7E]` (`prototypes/java-client/src/main/java/io/heimdall/client/HeimdallClient.java`) : la passerelle peut donc déclarer un jeton que son client n'envoie pas |

[Décision] Le propriétaire choisit le 30 décembre 2026 de refuser les deux au démarrage.

## What Changes

- **RUPTURE** de configuration : refuser de démarrer avec une attente maximale nulle ou négative. Pour refuser toute attente, `heimdall.admission.queued` vaut 0.
- **RUPTURE** de configuration : refuser de démarrer avec un jeton, courant ou suivant, qui porte un caractère hors de l'ASCII visible. Un tel jeton se remplace avant la mise à jour.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `startup-configuration` : CFG-01 couvre l'attente maximale dans la file
- `token-rotation` : caractères admis d'un jeton (JET-06, ajoutée)

## Hors périmètre

- Une borne haute de l'attente : l'échéance totale la borne déjà (`application/Admitter.java`).
- Le jeton reçu dans une demande : un jeton inconnu reçoit 401, quels que soient ses caractères.
- L'entropie d'un jeton.

## Impact

- **Type et jalon** : fonctionnel, suite de l'audit
- **Parties touchées** : Assemblage et configuration, Identité et admission
- **Application et opérations** : ARGOS, MINOS et JARVIS ; toutes les opérations, puisque la file et le jeton leur sont communs
- **Effets coûteux à inverser** : le remplacement d'un jeton chez son application
- **Contrats et clients** : ni route, ni champ, ni code ne change. Aucune PR chez un client
- **ADR** : aucun nouvel ADR ; SEC-001 et ARCH-010 (acceptés) s'appliquent
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-55, après H-48
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/architecture/arc42/05-vue-blocs.md`, `docs/architecture/arc42/08-concepts-transverses.md`

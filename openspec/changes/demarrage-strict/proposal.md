# Proposal

## Why

L'audit du dépôt au commit `723c00f` (rapport hors dépôt) relève cinq configurations ou sorties que la passerelle accepte à tort, et un code d'erreur contraire à la spec. Chacun est relu sur `main` au commit `c6fb1f6`. Une configuration fausse doit arrêter le démarrage, pas se révéler pendant une demande.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-QUA-11 | Faible | `rest/Lifecycle.java` compare des durées à une borne haute seulement : une durée nulle ou négative de `refresh-period`, `load-timeout`, `max-total` ou `body-timeout` passe |
| AUD-QUA-12 | Faible | `rest/GatewayFactory.java` copie `heimdall.clients.<alias>.operations` sans la comparer à `domain/Operations.java` : une faute de frappe retire un droit en silence |
| AUD-QUA-10 | Faible | `watchtower/ManifestReader.java` lit la version par `asText()` : `1.10` écrit sans guillemets devient `1.1` |
| AUD-QUA-13 | Faible | `domain/OutputSchema.java` admet tout `Number` : `1e400`, lu comme infini, sort en 200 dans `output` |
| AUD-TST-17 | Faible | Un `/api/status` illisible rend 502 `BAD_RESPONSE`, alors que LOC-02 veut 503 quand le moteur ne déclare pas son cloud désactivé. Trois tests acceptent les deux codes |
| AUD-SEC-21 | Info | `domain/ClientPolicy.java` ne refuse qu'un jeton vide : un jeton d'un caractère est accepté |

[Décision] Le propriétaire choisit le 27 décembre 2026 : 503 pour un état illisible, et le refus au démarrage d'un jeton de moins de 32 caractères.

## What Changes

- Refuser de démarrer avec une durée nulle ou négative, ou une opération inconnue.
- **RUPTURE** de configuration : refuser de démarrer avec un jeton de moins de 32 caractères. Un jeton plus court se remplace avant la mise à jour.
- Lire la version d'un manifeste telle qu'elle est écrite.
- Refuser une sortie qui porte un nombre non fini.
- Répondre 503 `UNAVAILABLE` quand l'état du cloud est illisible.

## Capabilities

### New Capabilities

- `startup-configuration` : refus d'une configuration fausse au démarrage, avec la clé en cause — préfixe d'exigence `CFG`

### Modified Capabilities

- `token-rotation` : longueur minimale d'un jeton (JET-05, ajoutée)
- `profile-identity` : version du manifeste rendue à l'identique (PID-06, ajoutée)
- `local-summary` : Schéma de réponse facultatif (nombre non fini), Confidentialité (état du cloud illisible) et Indisponibilité (PAN-01 borné à la réponse d'une inférence)
- `local-generation` : GNR-02 (nombre non fini)

## Hors périmètre

- Les plafonds existants des durées et des longueurs : BRN-03 (`usage-bounds`) et `Lifecycle` les tiennent.
- `heimdall.engine.keep-alive` : une valeur nulle ou négative a un sens pour Ollama.
- Le délai entre deux mesures d'instruction : `exploitation-bornee` (H-49).
- Le découpage de `GatewayFactory` : `structurer-adaptateur` (H-50).

## Impact

- **Type et jalon** : fonctionnel, audit
- **Parties touchées** : Assemblage et configuration, Identité et admission, Profils et instruction, Moteur et disponibilité, Résumé, Banc de mesure (jetons fictifs)
- **Application et opérations** : ARGOS, MINOS et JARVIS ; `summary`, `vectors` et `generation`. Les vecteurs n'ont pas de schéma de réponse : seule la règle du nombre non fini ne les concerne pas
- **Effets coûteux à inverser** : le remplacement d'un jeton court chez son application
- **Contrats et clients** : ni route, ni champ, ni code ne s'ajoute ; 503 est déjà déclaré. Aucune PR chez un client
- **ADR** : aucun nouvel ADR ; SEC-001 et ARCH-010 (acceptés) s'appliquent
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-48. Sans dépendance ; précède H-50
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/architecture/arc42/08-concepts-transverses.md`

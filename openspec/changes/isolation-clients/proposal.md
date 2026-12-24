# Proposal

## Why

Avec plusieurs applications sur un même moteur, une file commune laisse un client bavard retarder tous les autres (risque R-06). [Existant vérifié] Le prototype a une seule file, dans l'ordre d'arrivée (`AdmissionGate`).

[Décision] ARCH-003 (accepté) n'ouvre pas ce changement ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Donner à chaque application sa file bornée et son quota.
- Servir les files à tour de rôle.
- Distinguer un quota épuisé d'une saturation passagère.

## Capabilities

### New Capabilities

- `client-isolation` : garantir à chaque application une part du moteur, indépendante des autres — préfixe d'exigence `ISO`

### Modified Capabilities

Deux exigences en vigueur supposent une file commune. Leur delta `MODIFIED` s'écrit quand la tâche 1.2 a fixé les valeurs :

- `local-summary` › Admission : « un actif et quatre en attente » devient une borne par application et un total
- `local-embeddings` › VEC-09 : l'admission reste commune aux deux opérations, avec la file de l'application

## Hors périmètre

- Quotas par espace ou par utilisateur : ils restent chez les applications (ARCH-002).
- Budgets en argent : changement `acces-distant`.
- Priorité entre tâches urgentes et lots.

## Impact

- **Type et jalon** : fonctionnel et architectural, M2
- **Parties touchées** : Identité et admission, Assemblage et configuration, Réception HTTP (code de refus), Banc de mesure
- **Application et opérations** : ARGOS, puis MINOS ou JARVIS ; résumés et lots de vecteurs, qui partagent déjà la même admission
- **Effets coûteux à inverser** : un code d'erreur ajouté au contrat HTTP
- **Contrats et clients** : nouveau motif de refus dans `docs/api/heimdall.yaml` ; aucun champ ajouté à la demande
- **ADR** : ARCH-002 et ARCH-003 (acceptés) ; un nouvel ADR, proposé puis accepté par le propriétaire, doit ouvrir ce travail
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-11. Dépend de H-10, portée par `resume-local`
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`

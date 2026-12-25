# Proposal

## Why

Avec plusieurs applications sur un même moteur, une file commune laisse un client bavard retarder tous les autres (risque R-06). [Existant vérifié] Le prototype a une seule file, dans l'ordre d'arrivée (`AdmissionGate`).

[Décision] ARCH-003 (accepté) n'ouvre pas ce changement. ARCH-008 (accepté) l'ouvre et fixe ses valeurs.

## What Changes

- Donner à chaque application sa file bornée et son quota.
- Servir les files à tour de rôle.
- Distinguer un quota épuisé d'une saturation passagère.

## Capabilities

### New Capabilities

- `client-isolation` : garantir à chaque application une part du moteur, indépendante des autres — préfixe d'exigence `ISO`

### Modified Capabilities

Deux exigences en vigueur supposent une file commune :

- `local-summary` › Admission : quatre demandes en attente par application, un seul actif pour le moteur
- `local-embeddings` › VEC-09 : l'admission reste commune aux deux opérations, avec la file et le quota de l'application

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
- **ADR** : ARCH-002, ARCH-003 et ARCH-007 (acceptés) ; ARCH-008 (accepté) ouvre ce travail
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-11. Dépend de H-10, portée par `resume-local`
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`

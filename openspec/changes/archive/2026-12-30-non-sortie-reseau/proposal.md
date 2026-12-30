# Proposal

## Why

[Existant vérifié] SEC-001 (accepté) interdit tout envoi hors du poste. Au cadrage, sous Compose, l'absence de sortie repose sur la configuration : réseau `inference` interne, réseau `clients` sans traduction d'adresse sortante, et la recette ne tente aucune sortie (D-05, `docs/architecture/risks/register.md`).

[Existant vérifié] La feuille de route laisse ce point indéterminé (`docs/benchmarks/m1/qualification.md`). D-05 en fixe l'échéance : la première mise en service.

[Décision] Le propriétaire demande le 27 décembre 2026 de cadrer cette preuve.

[Décision] Le propriétaire retient le 30 décembre 2026 la règle stricte : joindre le poste depuis un conteneur compte comme une sortie.

[Existant vérifié] Sur les réseaux que le profil avait avant ARCH-016, des sondes joignent le poste et la machine Docker : EGR-01 n'y est pas tenue (`docs/benchmarks/h54/rapport.md`).

## What Changes

- Tenter une sortie depuis chaque conteneur du profil Compose, avec un témoin qui prouve que l'essai sait réussir.
- Éprouver la topologie d'ARCH-016 (accepté) qui les ferme : réseaux internes dont le pont n'a pas d'adresse, et un relais TCP qui porte le port publié ; `reserver-moteur` l'applique au profil.
- Publier un essai non fait, ou dont le témoin échoue, comme indéterminé.

## Capabilities

### New Capabilities

- `network-egress` : preuve qu'aucune donnée ne quitte le poste, par profil — préfixe d'exigence `EGR`

### Modified Capabilities

Aucune.

## Hors périmètre

- Une destination distante autorisée : `acces-distant` (H-16, M3).
- La preuve sous Windows : `non-sortie-windows` (H-58).
- Les sorties des applications, d'un navigateur ou de Docker Desktop lui-même.
- Les commandes d'administration qui téléchargent un modèle : un geste volontaire de l'exploitant.
- L'accès au moteur du poste depuis les conteneurs des autres projets : `reserver-moteur` (H-53). Depuis ceux de HEIMDALL, il relève d'EGR-01.

## Impact

- **Type et jalon** : outillage, dette D-05 de M1
- **Parties touchées** : Banc de mesure, Déploiement
- **Application et opérations** : ARGOS, MINOS et JARVIS, dont les textes sont protégés ; `summary`, `vectors` et `generation`
- **Effets coûteux à inverser** : aucun ; l'essai retire ses conteneurs et ses témoins
- **Contrats et clients** : aucun
- **ADR** : aucun à créer. ARCH-016 (accepté) couvre la topologie et le relais, seul composant hors d'EGR-01 ; SEC-001 (accepté) est la règle prouvée
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-54. Sans dépendance ; à rejouer si H-53 déplace le moteur
- **Documentation durable** : `docs/architecture/arc42/05-vue-blocs.md`, `docs/architecture/arc42/07-vue-deploiement.md`, `docs/etude/exploitation.md`, `docs/architecture/arc42/08-concepts-transverses.md`

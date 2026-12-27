# Proposal

## Why

[Existant vérifié] SEC-001 (accepté) interdit tout envoi hors du poste. Sous Compose, l'absence de sortie repose sur la configuration : réseau `inference` interne, réseau `clients` sans traduction d'adresse sortante. Aucun essai ne tente de sortir (D-05, `docs/architecture/risks/register.md`). Sous Windows, la recette observe les connexions établies, sans rien bloquer.

[Existant vérifié] La feuille de route laisse ce point indéterminé (`docs/benchmarks/m1/qualification.md`). D-05 en fixe l'échéance : la première mise en service.

[Décision] Le propriétaire demande le 27 décembre 2026 de cadrer cette preuve.

## What Changes

- Tenter une sortie depuis chaque conteneur du profil Compose, avec un témoin qui prouve que l'essai sait réussir.
- Servir les trois opérations sous Windows pendant qu'un pare-feu bloque toute sortie de la passerelle et du moteur, et relever les tentatives bloquées.
- Publier un essai non fait, ou dont le témoin échoue, comme indéterminé.

## Capabilities

### New Capabilities

- `network-egress` : preuve qu'aucune donnée ne quitte le poste, par profil — préfixe d'exigence `EGR`

### Modified Capabilities

Aucune.

## Hors périmètre

- Une destination distante autorisée : `acces-distant` (H-16, M3).
- Les sorties des applications, d'un navigateur ou de Docker Desktop lui-même.
- Les commandes d'administration qui téléchargent un modèle : un geste volontaire de l'exploitant.
- L'accès d'un conteneur au moteur du poste : `reserver-moteur` (H-53).

## Impact

- **Type et jalon** : outillage, dette D-05 de M1
- **Parties touchées** : Banc de mesure, Déploiement
- **Application et opérations** : ARGOS, MINOS et JARVIS, dont les textes sont protégés ; `summary`, `vectors` et `generation`
- **Effets coûteux à inverser** : aucun ; la règle de pare-feu de l'essai se retire
- **Contrats et clients** : aucun
- **ADR** : aucun nouvel ADR ; SEC-001 (accepté) est la règle prouvée
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-54. Sans dépendance ; à rejouer si H-53 déplace le moteur
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/architecture/arc42/08-concepts-transverses.md`

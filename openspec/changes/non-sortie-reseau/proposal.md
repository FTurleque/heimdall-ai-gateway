# Proposal

## Why

[Existant vérifié] SEC-001 (accepté) interdit tout envoi hors du poste. Sous Compose, l'absence de sortie repose sur la configuration : réseau `inference` interne, réseau `clients` sans traduction d'adresse sortante. La recette ne tente aucune sortie (D-05, `docs/architecture/risks/register.md`). Sous Windows, la recette observe les connexions établies, sans rien bloquer.

[Existant vérifié] La feuille de route laisse ce point indéterminé (`docs/benchmarks/m1/qualification.md`). D-05 en fixe l'échéance : la première mise en service.

[Décision] Le propriétaire demande le 27 décembre 2026 de cadrer cette preuve.

[Décision] Le propriétaire retient le 30 décembre 2026 la règle stricte : joindre le poste depuis un conteneur compte comme une sortie.

[Existant vérifié] Sur les réseaux du profil livré, des sondes joignent le poste et la machine Docker : EGR-01 n'est pas tenue (`docs/benchmarks/h54/rapport.md`).

## What Changes

- Tenter une sortie depuis chaque conteneur du profil Compose, avec un témoin qui prouve que l'essai sait réussir.
- Fermer les sorties constatées. [Proposition] Réseaux internes dont le pont n'a pas d'adresse, et un relais TCP qui porte le port publié ; le propriétaire décide par ADR.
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
- L'accès au moteur du poste depuis les conteneurs des autres projets : `reserver-moteur` (H-53). Depuis ceux de HEIMDALL, il relève d'EGR-01.

## Impact

- **Type et jalon** : outillage, dette D-05 de M1
- **Parties touchées** : Banc de mesure, Déploiement
- **Application et opérations** : ARGOS, MINOS et JARVIS, dont les textes sont protégés ; `summary`, `vectors` et `generation`
- **Effets coûteux à inverser** : la topologie réseau du profil Compose, si la proposition est retenue ; la règle de pare-feu de l'essai se retire
- **Contrats et clients** : aucun
- **ADR** : un nouvel ADR est nécessaire, à rédiger au statut proposé : un relais est un composant de plus, hors du champ d'EGR-01. SEC-001 (accepté) est la règle prouvée
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-54. Sans dépendance ; à rejouer si H-53 déplace le moteur
- **Documentation durable** : `docs/architecture/arc42/05-vue-blocs.md`, `docs/architecture/arc42/07-vue-deploiement.md`, `docs/etude/exploitation.md`, `docs/architecture/arc42/08-concepts-transverses.md`

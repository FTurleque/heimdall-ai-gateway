# 9. Décisions d'architecture

> **Version** : 1.17.0  
> **LastUpdate** : 2026-12-30  
> **But** : Indexer les décisions d'architecture tracées et leurs relations de remplacement.

Seul index du registre [`docs/architecture/adr/`](../adr/), lu aussi par Archgate.

| ID | Titre | Domaine | Statut | Date | Remplace | Remplacé par |
| --- | --- | --- | --- | --- | --- | --- |
| [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md) | Choix du moteur de routage | architecture | Remplacé | 2026-12-14 | — | ARCH-003 |
| [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md) | Frontière entre métier et inférence | architecture | Accepté | 2026-12-17 | — | — |
| [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) | Reprise du projet jusqu'à M1 | architecture | Accepté | 2026-12-14 | ARCH-001 | — |
| [ARCH-004](../adr/ARCH-004-decomposition-hexagonale-legere.md) | Décomposition hexagonale légère de la passerelle | architecture | Remplacé | 2026-12-23 | — | ARCH-007 |
| [ARCH-005](../adr/ARCH-005-strategie-de-prompt-des-profils.md) | Stratégie de prompt des profils | architecture | Accepté | 2026-12-16 | — | — |
| [ARCH-006](../adr/ARCH-006-lecture-des-manifestes-de-watchtower.md) | Lecture des manifestes de Watchtower | architecture | Accepté | 2026-12-17 | — | — |
| [ARCH-007](../adr/ARCH-007-passerelle-a-deux-operations.md) | Décomposition de la passerelle à deux opérations | architecture | Accepté | 2026-12-23 | ARCH-004 | — |
| [ARCH-008](../adr/ARCH-008-isolation-des-applications.md) | Isolation des applications | architecture | Accepté | 2026-12-25 | — | — |
| [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md) | Moteur mutualisé et opération de génération | architecture | Accepté | 2026-12-25 | — | — |
| [ARCH-010](../adr/ARCH-010-exploitation-de-la-passerelle-partagee.md) | Exploitation de la passerelle partagée | architecture | Accepté | 2026-12-25 | — | — |
| [ARCH-011](../adr/ARCH-011-identite-du-profil-servi.md) | Identité du profil servi | architecture | Accepté | 2026-12-25 | — | — |
| [ARCH-012](../adr/ARCH-012-version-et-client-de-reference.md) | Version unique et client de référence | architecture | Accepté | 2026-12-25 | — | — |
| [ARCH-013](../adr/ARCH-013-profil-de-vecteurs.md) | Politique vectorielle tirée d'un profil | architecture | Accepté | 2026-12-27 | — | — |
| [ARCH-014](../adr/ARCH-014-publication-des-artefacts.md) | Publication des artefacts d'une version | architecture | Accepté | 2026-12-27 | — | — |
| [ARCH-015](../adr/ARCH-015-chargement-des-modeles.md) | Chargement des modèles par la passerelle | architecture | Accepté | 2026-12-27 | — | — |
| [ARCH-016](../adr/ARCH-016-moteur-hors-de-portee-des-applications.md) | Moteur hors de portée des applications | architecture | Proposé | 2026-12-30 | — | — |
| [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md) | Compatibilité vectorielle | data | Proposé | 2026-12-13 | — | — |
| [GEN-001](../adr/GEN-001-registre-unique-et-roles-documentaires.md) | Registre unique et rôles documentaires | general | Remplacé | 2026-12-24 | — | GEN-002 |
| [GEN-002](../adr/GEN-002-registre-unique-et-gabarits.md) | Registre unique, gabarits et rôles documentaires | general | Accepté | 2026-12-24 | GEN-001 | — |
| [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) | Traitement local et accès distant | security | Accepté | 2026-12-17 | — | — |

ARCH-003 reprend le projet jusqu'à M1. ARCH-007 fixe la décomposition de la passerelle et remplace ARCH-004. ARCH-005 fixe la stratégie de prompt des profils ; il est partagé avec la décision 0009 de JARVIS Watchtower. ARCH-006 fixe la lecture des manifestes de Watchtower. ARCH-002 fixe la frontière entre métier et inférence, pour le résumé. GEN-002 fixe le registre unique et la place des gabarits, et remplace GEN-001. SEC-001 fixe le traitement local en M1 ; son engagement pour M3 reste proposé. ARCH-008 ouvre l'isolation des applications (H-11) et complète ARCH-003 sur ce point. ARCH-009 ouvre H-13, H-14, H-32, H-33 et H-34, et complète ARCH-002 par une opération de génération. ARCH-010 ouvre H-35 et H-37 à H-41, et fixe les règles d'exploitation de la passerelle partagée. ARCH-011 complète ARCH-006 pour l'identité d'un profil. ARCH-012 fixe la version du service et le client de référence, et complète ARCH-007. ARCH-013 ouvre H-36 et complète ARCH-006 et ARCH-011 pour les manifestes de vecteurs. ARCH-014 ouvre H-42 et fixe la publication publique des artefacts d'une version. ARCH-015 ouvre H-44 et fixe le chargement des modèles par la passerelle. ARCH-016 est proposé : il placerait le moteur et la passerelle dans le profil Compose (H-53, H-54) et remplacerait un point d'ARCH-009. DATA-001 est proposé et se tranche séparément.

Statuts : `Proposé`, `Accepté`, `Rejeté`, `Remplacé`, `Déprécié`. Seul le propriétaire accepte une décision.

## Décisions à tracer

| Sujet | Pourquoi un ADR est nécessaire | Échéance |
| --- | --- | --- |
| Stockage des budgets | Introduit une base | M3 |

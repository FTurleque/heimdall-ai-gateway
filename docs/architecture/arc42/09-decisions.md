# 9. Décisions d'architecture

> **Version** : 1.3.0  
> **LastUpdate** : 2026-12-14  
> **But** : Indexer les décisions d'architecture tracées et leurs relations de remplacement.

Seul index du registre [`docs/architecture/adr/`](../adr/), lu aussi par Archgate. Les anciens identifiants ont une [table de correspondance](../../adr/README.md).

| ID | Titre | Domaine | Statut | Date | Remplace | Remplacé par |
| --- | --- | --- | --- | --- | --- | --- |
| [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md) | Choix du moteur de routage | architecture | Remplacé | 2026-12-14 | — | ARCH-003 |
| [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md) | Frontière entre métier et inférence | architecture | Proposé | 2026-12-13 | — | — |
| [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) | Reprise du projet jusqu'à M1 | architecture | Accepté | 2026-12-14 | ARCH-001 | — |
| [ARCH-004](../adr/ARCH-004-decomposition-hexagonale-legere.md) | Décomposition hexagonale légère de la passerelle | architecture | Accepté | 2026-12-14 | — | — |
| [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md) | Compatibilité vectorielle | data | Proposé | 2026-12-13 | — | — |
| [GEN-001](../adr/GEN-001-registre-unique-et-roles-documentaires.md) | Registre unique et rôles documentaires | general | Accepté | 2026-12-13 | — | — |
| [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) | Traitement local et accès distant | security | Proposé | 2026-12-13 | — | — |

ARCH-003 reprend le projet jusqu'à M1. ARCH-004 fixe sa décomposition. ARCH-002, DATA-001 et SEC-001 restent proposés et se tranchent séparément.

Statuts : `Proposé`, `Accepté`, `Rejeté`, `Remplacé`, `Déprécié`. Seul le propriétaire accepte une décision.

## Décisions à tracer

| Sujet | Pourquoi un ADR est nécessaire | Échéance |
| --- | --- | --- |
| Stockage des budgets | Introduit une base | M3 |

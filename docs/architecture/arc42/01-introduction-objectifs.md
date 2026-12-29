# 1. Introduction et objectifs

> **Version** : 1.3.0  
> **LastUpdate** : 2026-12-29  
> **But** : Présenter la mission du système, ses parties prenantes et ses objectifs qualité priorisés.

## 1.1 Résumé du système

Plusieurs applications personnelles utilisent un moteur d'IA local, Ollama, [chacune avec sa propre instance](07-vue-deploiement.md#71-environnements). HEIMDALL doit leur permettre de partager un seul moteur, de contrôler leurs accès et de maîtriser où vont les données. Le premier usage est le résumé d'un article pour ARGOS.

[ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) reprend le projet jusqu'à M1, sans besoin de partage démontré ; [ARCH-009](../adr/ARCH-009-moteur-mutualise-et-generation.md) ouvre le partage du moteur et la génération. La passerelle de `prototypes/quarkus-gateway/` sert le résumé, les vecteurs et la génération, et publie des compteurs d'usage ([interfaces](05-vue-blocs.md#passerelle)). Un [client Java de référence](05-vue-blocs.md#client-de-référence) l'accompagne. Aucune version n'est publiée ; l'avancement est dans l'[état du projet](../../project/STATUS.md).

## 1.2 Objectifs métier

| # | Objectif | Origine | Vérifiable par |
| --- | --- | --- | --- |
| 1 | Résumer un article sans bloquer la collecte d'ARGOS | `openspec/changes/archive/2026-12-18-resume-local/` | T01, T05 |
| 2 | Partager un moteur entre applications sans qu'une seule l'occupe | [Backlog](../../etude/backlog.md) | T04, puis T07 en M2 |
| 3 | Savoir quelle application consomme quoi, sans lire les contenus | [Backlog](../../etude/backlog.md) | T06 |

## 1.3 Parties prenantes

| Partie prenante | Rôle | Attente vis-à-vis de l'architecture |
| --- | --- | --- |
| Développeur | Écrit les adaptateurs | Un seul moteur utilisable sur le PC, sans NAS |
| Responsable d'une application | Décide des données envoyées | Maîtrise de ses quotas et de son mode dégradé |
| Exploitant | Démarre et surveille | Expliquer un refus sans lire les contenus |
| Propriétaire du projet | Accepte les décisions | Arrêter le projet si le gain n'est pas démontré |

Une même personne tient aujourd'hui ces rôles. La distinction sert à attribuer les décisions.

## 1.4 Objectifs qualité priorisés

| Rang | Qualité | Motivation | Scénarios de référence |
| --- | --- | --- | --- |
| 1 | **Confidentialité** | Aucun contenu hors du poste sans autorisation positive | [QS-01](../quality/scenarios.md#qs-01), [QS-03](../quality/scenarios.md#qs-03) |
| 2 | **Continuité métier** | L'application poursuit son travail sans résultat IA | [QS-06](../quality/scenarios.md#qs-06) |
| 3 | **Maîtrise de la charge** | Attente et concurrence bornées | [QS-02](../quality/scenarios.md#qs-02) |
| 4 | **Simplicité d'exploitation** | Peu de services permanents, retour rapide au fournisseur direct | [QS-07](../quality/scenarios.md#qs-07), [QS-08](../quality/scenarios.md#qs-08) |

### Traçabilité

| Élément | Preuve | Question ouverte | Risque |
| --- | --- | --- | --- |
| Opérations livrées, aucune version publiée | [État du projet](../../project/STATUS.md), [contrat](../../api/heimdall.yaml) | Le besoin de contrôle par client est-il réel ? | [R-01](../risks/register.md#r-01) |

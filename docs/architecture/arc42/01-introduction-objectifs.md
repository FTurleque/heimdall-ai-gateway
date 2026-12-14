# 1. Introduction et objectifs

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-13  
> **But** : Présenter la mission du système, ses parties prenantes et ses objectifs qualité priorisés.

## 1.1 Résumé du système

Plusieurs applications personnelles utilisent un moteur d'IA local, Ollama, [chacune avec sa propre instance](07-vue-deploiement.md#71-environnements). HEIMDALL doit leur permettre de partager un seul moteur, de contrôler leurs accès et de maîtriser où vont les données. Le premier usage est le résumé d'un article pour ARGOS.

Le projet s'arrête à M0 : [ARCH-001](../adr/ARCH-001-choix-du-moteur-de-routage.md) garde Ollama direct, car aucun partage n'est en usage. Aucune capacité n'est livrée ; le dépôt contient un banc de mesure et un prototype. Les objectifs ci-dessous s'appliqueraient à une reprise.

## 1.2 Objectifs métier

| # | Objectif | Origine | Vérifiable par |
| --- | --- | --- | --- |
| 1 | Résumer un article sans bloquer la collecte d'ARGOS | `openspec/changes/resume-local/` | T01, T05 |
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
| Absence de capacité livrée | [État du projet](../../project/STATUS.md) | Le besoin de contrôle par client est-il réel ? | [R-01](../risks/register.md#r-01) |

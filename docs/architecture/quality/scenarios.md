# Scénarios qualité

> **Version** : 1.6.5  
> **LastUpdate** : 2026-12-30  
> **But** : Détailler chaque scénario qualité avec ses sept attributs et son propriétaire.

## QS-01

| Attribut | Valeur |
| --- | --- |
| **Type** | Défaillance |
| **Qualité** | Confidentialité |
| **Stimulus** | ARGOS envoie un article confidentiel alors que le moteur est arrêté |
| **Environnement** | Profil Windows natif, réseau extérieur disponible |
| **Réponse attendue** | 503 ; la collecte se termine sans résumé |
| **Mesure** | Connexions hors boucle locale de la passerelle |
| **Seuil** | 0 |
| **Méthode de vérification** | T05, T06 |
| **Propriétaire** | Propriétaire du projet |
| **État** | ARGOS d'essai : aucune connexion hors boucle locale observée ([recette](../../benchmarks/m1/recette-argos.md)). Passerelle : destination et cloud du moteur contrôlés par `EnginePolicyTest` et `SummaryContractTest` ; aucune connexion hors boucle locale observée sous Windows ([qualification](../../benchmarks/m1/qualification-windows.md)) ; sous Compose, aucune hors réseaux privés, moteur actif ([relevé H-23](../../benchmarks/h23/releve-connexions.md)). Connexions sous Compose, moteur arrêté : indéterminées ([R-05](../risks/register.md#r-05)). Sous Compose, aucune sortie vers le poste ni la machine Docker à l'essai ([H-54](../../benchmarks/h54/rapport.md)). Destination extérieure au poste : indéterminée ([R-05](../risks/register.md#r-05)). Essai sous Windows : indéterminé ([D-05](../risks/register.md#d-05)) |
| **Décision** | [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) |

## QS-02

| Attribut | Valeur |
| --- | --- |
| **Type** | Usage |
| **Qualité** | Maîtrise de la charge |
| **Stimulus** | Six demandes d'une application arrivent ensemble |
| **Environnement** | Moteur bloqué, avant expiration de l'attente |
| **Réponse attendue** | Le surplus reçoit 429 sans délai |
| **Mesure** | Demandes actives et en file de cette application |
| **Seuil** | 1 active, 4 en file |
| **Méthode de vérification** | T04 |
| **Propriétaire** | Propriétaire du projet |
| **État** | Vérifié : `SummaryContractTest`, `QueueCancellationTest` et [charge sur moteur réel](../../benchmarks/m1/mesures-passerelle.md#attente-et-charge) |
| **Décision** | [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md), [ARCH-008](../adr/ARCH-008-isolation-des-applications.md) |

## QS-03

| Attribut | Valeur |
| --- | --- |
| **Type** | Usage |
| **Qualité** | Confidentialité |
| **Stimulus** | Une demande contient un texte et un jeton sentinelles |
| **Environnement** | Journaux activés au niveau normal |
| **Réponse attendue** | Aucune trace du contenu |
| **Mesure** | Occurrences dans journaux et erreurs |
| **Seuil** | 0 |
| **Méthode de vérification** | T06 |
| **Propriétaire** | Propriétaire du projet |
| **État** | Vérifié par `SummaryContractTest` et sur moteur réel ; compteurs publiés vérifiés par `MetricsContractTest` ; les traces n'existent pas |
| **Décision** | [SEC-001](../adr/SEC-001-traitement-local-et-acces-distant.md) |

## QS-04

| Attribut | Valeur |
| --- | --- |
| **Type** | Changement |
| **Qualité** | Confidentialité |
| **Stimulus** | Le modèle est remplacé par un autre de même dimension, ou le moteur passe à une version non qualifiée |
| **Environnement** | Index existant chez MINOS ou JARVIS |
| **Réponse attendue** | Bascule refusée avant écriture |
| **Mesure** | Écritures dans l'index initial |
| **Seuil** | 0 |
| **Méthode de vérification** | T08 |
| **Propriétaire** | Propriétaire du projet |
| **État** | Partiel : deux manifestes de même dimension donnent deux signatures ([essai sur Ollama réel](../../benchmarks/m2/essai-reel-vecteurs.md#vec-03-et-t08-signature-de-lespace)). Reste indéterminé : zéro écriture dans l'index d'une application et sa restauration, à prouver chez MINOS (H-13) et JARVIS (H-14) |
| **Décision** | [DATA-001](../adr/DATA-001-compatibilite-vectorielle.md), proposé |

## QS-05

| Attribut | Valeur |
| --- | --- |
| **Type** | Usage |
| **Qualité** | Maîtrise de la charge |
| **Stimulus** | Deux demandes visent le dernier crédit |
| **Environnement** | Budget distant activé |
| **Réponse attendue** | Une seule est transmise |
| **Mesure** | Réservations acceptées |
| **Seuil** | 1 |
| **Méthode de vérification** | T09 |
| **Propriétaire** | Propriétaire du projet |
| **État** | Non vérifié, M3 |
| **Décision** | À écrire |

## QS-06

| Attribut | Valeur |
| --- | --- |
| **Type** | Défaillance |
| **Qualité** | Continuité métier |
| **Stimulus** | Le moteur s'arrête pendant une collecte |
| **Environnement** | Profil Windows natif |
| **Réponse attendue** | 503 ; collecte terminée |
| **Mesure** | Répétitions émises par la passerelle |
| **Seuil** | 0 |
| **Méthode de vérification** | T05 |
| **Propriétaire** | Propriétaire du projet |
| **État** | Vérifié en H-10 : passerelle sur Windows et Compose, sans répétition ; collecte d'une ARGOS d'essai terminée passerelle arrêtée ([recette](../../benchmarks/m1/recette-argos.md)) |
| **Décision** | [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md) |

## QS-07

| Attribut | Valeur |
| --- | --- |
| **Type** | Usage |
| **Qualité** | Simplicité d'exploitation |
| **Stimulus** | La même demande passe en direct, puis par la passerelle |
| **Environnement** | Moteur simulé à délai fixe, modèle chaud |
| **Réponse attendue** | Réponse équivalente |
| **Mesure** | Surcoût p95 et mémoire additionnelle |
| **Seuil** | Meilleure note : 25 ms et 256 Mio au plus |
| **Méthode de vérification** | EVAL-04, EVAL-05 |
| **Propriétaire** | Propriétaire du projet |
| **État** | Mesuré sur un poste. Prototype : 16 ms au plus à 1 et 2 clients, 179 Mio ; non comparable à 6 clients |
| **Décision** | [ARCH-003](../adr/ARCH-003-reprise-jusqu-a-m1.md) |

## QS-08

| Attribut | Valeur |
| --- | --- |
| **Type** | Changement |
| **Qualité** | Simplicité d'exploitation |
| **Stimulus** | L'exploitant coupe la passerelle et rétablit l'ancien fournisseur |
| **Environnement** | Configuration du client modifiée, aucun code changé |
| **Réponse attendue** | La demande suivante suit le chemin antérieur |
| **Mesure** | Demandes envoyées deux fois |
| **Seuil** | 0 |
| **Méthode de vérification** | T10 |
| **Propriétaire** | Propriétaire du projet |
| **État** | Partiel : côté passerelle, chemin direct rétabli sans double envoi sur [Windows](../../benchmarks/m1/qualification-windows.md) et [Compose](../../benchmarks/m1/qualification-compose.md) ; côté ARGOS, prouvé par ses tests ([PR 324 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/324)). Reste indéterminé : l'installation d'ARGOS du porteur |
| **Décision** | [ARCH-002](../adr/ARCH-002-frontiere-entre-metier-et-inference.md) |

Recette : [T01 à T10](../../etude/validation.md). Mesures : [rapport M0](../../benchmarks/m0/rapport-m0.md), [mesures M1](../../benchmarks/m1/mesures-passerelle.md).

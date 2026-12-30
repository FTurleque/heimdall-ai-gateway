# shared-engine Specification

## Purpose

Permet à ARGOS, MINOS et JARVIS de partager un seul moteur local à travers la passerelle, chacune avec ses seuls droits, en gardant un fonctionnement sans IA et un retour par configuration. Documentation durable : docs/etude/exploitation.md

## Requirements

### Requirement: MOT-02 — Droits minimaux par application
Le déploiement de référence SHALL déclarer un client par application, limité aux opérations qu'elle emploie, et SHALL refuser toute autre opération à son jeton.

#### Scenario: MOT-02-S1 — opération hors des droits
- **GIVEN** les clients `argos`, `minos` et `jarvis` du profil de référence
- **WHEN** le jeton de `minos` demande un résumé ou une génération
- **THEN** la réponse est 403 avec le code `FORBIDDEN`, sans inférence

#### Scenario: MOT-02-S2 — opération dans les droits
- **WHEN** le jeton de chaque application demande une de ses opérations
- **THEN** la réponse est 200

### Requirement: MOT-06 — Profils partagés par les routes
Le déploiement de référence SHALL installer chaque profil de Watchtower une seule fois, dans le moteur unique, et permettre à plusieurs applications de l'employer par la route d'un de leurs usages, sans qu'aucune ne le nomme dans sa demande.

#### Scenario: MOT-06-S1 — deux applications, un profil
- **GIVEN** un profil installé dans le moteur unique, et un usage d'`argos` et un usage de `jarvis` dont la route le désigne
- **WHEN** chacune soumet une demande de référence
- **THEN** les deux demandes sont servies par ce profil
- **AND** le moteur ne liste qu'un exemplaire du profil, à la version de son manifeste

#### Scenario: MOT-06-S2 — profil non installé
- **GIVEN** un usage dont la route désigne un profil absent du moteur unique
- **WHEN** son application soumet une demande valide
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`
- **AND** les applications dont la route désigne un modèle installé restent servies

### Requirement: MOT-07 — Charge commune mesurée
Le banc SHALL mesurer, sur un moteur réel, les résumés, les vecteurs et les générations de trois clients servis en même temps, et SHALL publier par client les demandes servies, les refus, l'attente et la durée du moteur, ainsi que le coût d'un changement de modèle.

#### Scenario: MOT-07-S1 — trois clients en même temps
- **GIVEN** trois clients synthétiques, un modèle de résumé, un modèle de vecteurs et un profil de génération
- **WHEN** ils émettent leurs demandes en même temps
- **THEN** le relevé porte, par client, les demandes servies, les refus par code et l'attente
- **AND** une mesure non exécutée est publiée indéterminée

#### Scenario: MOT-07-S2 — changement de modèle
- **WHEN** deux demandes successives emploient deux modèles différents
- **THEN** le relevé porte la durée à froid, la durée à chaud et la mémoire occupée
- **AND** un dépassement de l'échéance de 30 s est signalé

### Requirement: MOT-08 — Moteur hors de portée des applications
Le déploiement de référence SHALL empêcher une application exécutée en conteneur d'obtenir une réponse du moteur autrement que par la passerelle.

#### Scenario: MOT-08-S1 — appel direct
- **GIVEN** un conteneur placé sur le réseau d'une application, et le moteur du profil de référence démarré
- **WHEN** il appelle le moteur par chaque adresse connue de l'hôte et du projet Compose
- **THEN** aucun appel ne reçoit de réponse du moteur
- **AND** le journal du moteur ne porte aucune de ces demandes

#### Scenario: MOT-08-S2 — passerelle joignable
- **GIVEN** le même conteneur et le jeton d'une application autorisée
- **WHEN** il soumet une demande à la passerelle
- **THEN** la réponse est 200

#### Scenario: MOT-08-S3 — administration conservée
- **GIVEN** le même déploiement
- **WHEN** l'exploitant liste les modèles depuis le poste, par la commande documentée
- **THEN** le moteur répond

#### Scenario: MOT-08-S4 — moyen retiré
- **GIVEN** le moyen de fermeture désactivé
- **WHEN** le contrôle de l'accès est rejoué
- **THEN** il échoue en nommant l'adresse atteinte

# Spec Delta

## Purpose

Permet à ARGOS, MINOS et JARVIS de partager un seul moteur local à travers la passerelle, chacune avec ses seuls droits, en gardant un fonctionnement sans IA et un retour par configuration. Documentation durable : docs/etude/exploitation.md

## ADDED Requirements

### Requirement: MOT-01 — Un seul moteur sur le poste
Le profil de référence SHALL servir les demandes d'inférence d'ARGOS, de MINOS et de JARVIS par un seul processus Ollama, joint par la seule passerelle.

#### Scenario: MOT-01-S1 — trois applications actives
- **GIVEN** les trois applications basculées sur la passerelle
- **WHEN** chacune émet une demande de référence
- **THEN** les trois demandes sont servies par le même moteur
- **AND** aucun conteneur Ollama d'une application n'est démarré

#### Scenario: MOT-01-S2 — adresse du moteur absente des applications
- **GIVEN** une application basculée
- **WHEN** sa configuration effective est relevée
- **THEN** elle porte l'adresse de la passerelle et aucune adresse de moteur active

### Requirement: MOT-02 — Droits minimaux par application
Le déploiement de référence SHALL déclarer un client par application, limité aux opérations qu'elle emploie, et SHALL refuser toute autre opération à son jeton.

#### Scenario: MOT-02-S1 — opération hors des droits
- **GIVEN** les clients `argos`, `minos` et `jarvis` du profil de référence
- **WHEN** le jeton de `minos` demande un résumé ou une génération
- **THEN** la réponse est 403 avec le code `FORBIDDEN`, sans inférence

#### Scenario: MOT-02-S2 — opération dans les droits
- **WHEN** le jeton de chaque application demande une de ses opérations
- **THEN** la réponse est 200

### Requirement: MOT-03 — ARGOS entier par la passerelle
L'intégration ARGOS SHALL envoyer ses trois tâches de résumé à `POST /v1/summaries` et ses quatre autres tâches à `POST /v1/generations` quand son option est active, sans repli vers un moteur direct.

#### Scenario: MOT-03-S1 — tâche à consigne propre
- **GIVEN** l'option d'ARGOS active
- **WHEN** ARGOS exécute `fiche-reglementaire` sur un texte synthétique
- **THEN** la passerelle reçoit une génération qui porte l'usage, la consigne et le schéma de la tâche
- **AND** le moteur direct d'ARGOS ne reçoit aucun appel

#### Scenario: MOT-03-S2 — refus avant inférence
- **WHEN** la passerelle répond 429 à une tâche d'ARGOS
- **THEN** ARGOS rend le quota de la tâche et n'appelle aucun autre moteur

### Requirement: MOT-04 — Fonctionnement sans passerelle
Chaque application SHALL continuer ses fonctions sans IA quand la passerelle est arrêtée ou refuse, sans erreur bloquante et sans répétition automatique.

#### Scenario: T05 — passerelle arrêtée
- **GIVEN** les trois applications basculées et la passerelle arrêtée
- **WHEN** ARGOS collecte, MINOS cherche et JARVIS cherche
- **THEN** ARGOS termine sa collecte, MINOS rend des résultats lexicaux et JARVIS des résultats plein texte
- **AND** aucune demande n'est émise deux fois

### Requirement: MOT-05 — Retour par configuration
Chaque application SHALL revenir à son moteur direct par configuration seule tant que son moteur embarqué fait partie de son déploiement.

#### Scenario: T10 — restauration d'une application
- **GIVEN** une application basculée, dont le moteur embarqué est conservé
- **WHEN** sa configuration antérieure est rétablie
- **THEN** ses demandes de référence rendent les mêmes résultats qu'avant la bascule
- **AND** les deux autres applications restent servies par la passerelle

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

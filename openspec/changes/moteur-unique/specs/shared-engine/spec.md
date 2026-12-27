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

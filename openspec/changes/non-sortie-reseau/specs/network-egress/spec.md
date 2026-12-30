# Spec Delta

## Purpose

Permet à l'exploitant de prouver, avant une mise en service, qu'aucun texte confié à HEIMDALL ne quitte le poste, sous Compose comme sous Windows. Documentation durable : docs/etude/exploitation.md

## ADDED Requirements

### Requirement: EGR-01 — Aucune sortie du profil Compose
Le profil Compose SHALL empêcher la passerelle et le moteur d'établir une connexion vers une adresse extérieure à ses réseaux. Le poste et la machine Docker sont extérieurs à ces réseaux, par quelque nom ou adresse qu'on les joigne.

#### Scenario: EGR-01-S1 — sortie tentée
- **GIVEN** le profil démarré et un témoin à l'écoute hors de ses réseaux
- **WHEN** une sonde placée sur les mêmes réseaux que la passerelle, puis sur ceux du moteur, appelle ce témoin
- **THEN** aucune connexion ne s'établit et le témoin ne reçoit rien

#### Scenario: EGR-01-S2 — essai qui sait réussir
- **GIVEN** le même témoin
- **WHEN** la même sonde l'appelle depuis un réseau ordinaire de Docker
- **THEN** la connexion s'établit et le témoin la compte

#### Scenario: EGR-01-S3 — opérations servies
- **GIVEN** le même profil
- **WHEN** une application autorisée soumet un résumé, un lot de vecteurs et une génération
- **THEN** les trois réponses sont 200

### Requirement: EGR-02 — Aucune sortie du profil Windows
Le profil Windows SHALL servir ses opérations sans que la passerelle ni le moteur tentent une connexion hors de la boucle locale.

#### Scenario: EGR-02-S1 — sorties bloquées et relevées
- **GIVEN** un pare-feu qui bloque et consigne toute sortie des processus de la passerelle et du moteur hors de la boucle locale
- **WHEN** le modèle se charge, puis une application soumet un résumé, un lot de vecteurs et une génération
- **THEN** les trois réponses sont 200 et le journal du pare-feu ne porte aucune sortie bloquée de ces processus

#### Scenario: EGR-02-S2 — essai qui sait réussir
- **GIVEN** la même règle, appliquée à un programme témoin
- **WHEN** ce programme tente une connexion vers l'adresse du poste sur son réseau local
- **THEN** la connexion échoue et le journal du pare-feu la porte

### Requirement: EGR-03 — Verdict lié à son témoin
La recette SHALL publier « indéterminé » pour un profil dont l'essai n'est pas fait ou dont le témoin n'a pas eu l'issue attendue.

#### Scenario: EGR-03-S1 — témoin en échec
- **GIVEN** un essai sans aucune sortie, et une sonde témoin qui n'a pas joint le témoin
- **WHEN** le verdict est calculé
- **THEN** il vaut « indéterminé » et nomme le témoin

#### Scenario: EGR-03-S2 — sortie constatée
- **GIVEN** une connexion reçue par le témoin depuis les réseaux du profil
- **WHEN** le verdict est calculé
- **THEN** il vaut « échoué » et nomme le conteneur

#### Scenario: EGR-03-S3 — preuve complète
- **GIVEN** aucune sortie et un témoin à l'issue attendue
- **WHEN** le verdict est calculé
- **THEN** il vaut « réussi »

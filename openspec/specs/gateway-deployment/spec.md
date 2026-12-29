# gateway-deployment Specification

## Purpose

Permet à l'exploitant de démarrer le profil Compose de la passerelle avec des images connues, des ressources bornées et des jetons absents de la configuration des conteneurs. Documentation durable : docs/etude/exploitation.md

## Requirements

### Requirement: DPL-01 — Jetons hors de l'environnement du conteneur
Le profil Compose SHALL fournir les jetons des clients à la passerelle par un fichier monté en lecture seule et SHALL NOT les placer dans l'environnement du conteneur.

#### Scenario: DPL-01-S1 — configuration du conteneur inspectée
- **GIVEN** un profil démarré avec un fichier de clients contenant un jeton fictif
- **WHEN** l'exploitant inspecte le conteneur de la passerelle
- **THEN** la sortie de `docker inspect` ne contient pas la valeur du jeton
- **AND** une demande qui porte ce jeton est autorisée

#### Scenario: DPL-01-S2 — fichier des clients absent
- **WHEN** le profil est démarré sans fichier de clients
- **THEN** le démarrage échoue avec un message qui nomme le fichier attendu
- **AND** aucun jeton par défaut n'est accepté

### Requirement: DPL-02 — Images désignées par empreinte
Le profil Compose et le Dockerfile SHALL désigner chaque image tierce par sa version et son empreinte.

#### Scenario: DPL-02-S1 — références relevées
- **WHEN** le contrôle des fondations lit le Dockerfile et le fichier Compose
- **THEN** chaque image tierce porte une étiquette de version et une empreinte `sha256`

#### Scenario: DPL-02-S2 — empreinte retirée
- **WHEN** l'empreinte d'une image est retirée
- **THEN** le contrôle échoue et nomme le fichier et l'image

### Requirement: DPL-03 — Ressources bornées par conteneur
Le profil Compose SHALL borner la mémoire et le nombre de processus de chaque conteneur qu'il démarre.

#### Scenario: DPL-03-S1 — limites appliquées
- **GIVEN** tous les services du profil démarrés, recette comprise
- **WHEN** l'exploitant inspecte chaque conteneur
- **THEN** chacun annonce une limite de mémoire et une limite de processus non nulles
- **AND** le résumé de référence T01 réussit sous ces limites

#### Scenario: DPL-03-S2 — limite absente ou non relevée
- **WHEN** la recette relève un conteneur sans limite, puis un conteneur dont un relevé manque
- **THEN** elle publie « échoué » pour le premier et « indéterminé » pour le second

### Requirement: DPL-04 — Journaux bornés par conteneur
Le profil Compose SHALL borner la taille et le nombre des fichiers de journal de chaque conteneur qu'il démarre.

#### Scenario: DPL-04-S1 — bornes appliquées
- **GIVEN** tous les services du profil démarrés, recette comprise
- **WHEN** l'exploitant inspecte chaque conteneur
- **THEN** chacun annonce une taille maximale et un nombre maximal de fichiers de journal

#### Scenario: DPL-04-S2 — borne absente ou non relevée
- **WHEN** la recette relève un conteneur sans borne, puis un conteneur dont le relevé manque
- **THEN** elle publie « échoué » pour le premier et « indéterminé » pour le second

# Spec Delta

## Purpose

Permet à une application de désigner la version de la passerelle qu'elle a qualifiée, d'en obtenir le binaire avec son empreinte, et de reprendre un client qui applique les règles du contrat. Documentation durable : docs/developer/versions.md

## ADDED Requirements

### Requirement: REL-02 — Artefacts d'une version publiés avec leur empreinte
Le workflow de publication SHALL, pour une étiquette de version, construire le jar et l'image depuis le commit étiqueté et publier leurs empreintes SHA-256, et SHALL NOT publier quand l'étiquette diffère de la version du contrat ou quand un contrôle obligatoire de ce commit n'a pas réussi.

#### Scenario: REL-02-S1 — étiquette conforme
- **GIVEN** un commit de `main` dont les contrôles obligatoires ont réussi et une étiquette égale à la version du contrat
- **WHEN** l'étiquette est poussée
- **THEN** le jar et l'image sont publiés avec leurs empreintes
- **AND** l'image publiée est attendue saine avant la publication

#### Scenario: REL-02-S2 — étiquette différente de la version
- **WHEN** une étiquette qui ne correspond pas à la version du contrat est poussée
- **THEN** le workflow échoue avant toute construction et ne publie rien

#### Scenario: REL-02-S3 — contrôle non réussi
- **GIVEN** un commit dont un contrôle obligatoire a échoué ou n'a pas été exécuté
- **WHEN** une étiquette conforme est poussée sur ce commit
- **THEN** le workflow échoue et ne publie rien

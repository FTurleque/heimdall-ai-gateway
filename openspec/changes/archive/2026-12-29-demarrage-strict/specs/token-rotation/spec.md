# Spec Delta

## ADDED Requirements

### Requirement: JET-05 — Jeton d'une longueur minimale
Le service SHALL refuser de démarrer quand un jeton, courant ou suivant, compte moins de 32 caractères.

#### Scenario: JET-05-S1 — jeton trop court
- **GIVEN** une application dont le jeton compte 31 caractères
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé et la longueur exigée, sans écrire le jeton

#### Scenario: JET-05-S2 — jeton à la borne
- **GIVEN** une application dont le jeton compte 32 caractères
- **WHEN** le service démarre et qu'elle soumet une demande autorisée
- **THEN** la réponse est 200

#### Scenario: JET-05-S3 — jeton suivant trop court
- **GIVEN** un jeton courant de 32 caractères et un jeton suivant de 31
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé du jeton suivant

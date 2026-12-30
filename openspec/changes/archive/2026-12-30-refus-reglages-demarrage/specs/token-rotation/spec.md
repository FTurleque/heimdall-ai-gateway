# Spec Delta

## ADDED Requirements

### Requirement: JET-06 — Caractères admis d'un jeton
Le service SHALL refuser de démarrer quand un jeton, courant ou suivant, porte un caractère hors de l'ASCII visible, de `!` (0x21) à `~` (0x7E). Le message SHALL nommer la clé et SHALL NOT donner le jeton, le caractère ni sa position.

#### Scenario: JET-06-S1 — caractère hors ASCII
- **GIVEN** une application dont le jeton, assez long, contient une lettre accentuée
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé, sans écrire le jeton, le caractère ni sa position

#### Scenario: JET-06-S2 — caractère invisible
- **GIVEN** une application dont le jeton, assez long, contient une espace, une tabulation ou un caractère de contrôle, même à la fin
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé

#### Scenario: JET-06-S3 — caractères à la borne
- **GIVEN** une application dont le jeton est fait de `!`, de `~` et des caractères entre eux
- **WHEN** le service démarre
- **THEN** le démarrage réussit et l'application est reconnue par ce jeton

#### Scenario: JET-06-S4 — jeton suivant
- **GIVEN** un jeton courant admis et un jeton suivant qui porte un caractère refusé
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé du jeton suivant

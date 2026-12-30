# token-rotation Specification

## Purpose

Permet à l'exploitant de remplacer le jeton d'une application sans que celle-ci reçoive un refus pendant le remplacement, et sans qu'un jeton désigne jamais deux applications. Documentation durable : docs/etude/exploitation.md

## Requirements

### Requirement: JET-01 — Deux jetons valides pour une application
Le service SHALL reconnaître une application par son jeton ou par son jeton suivant, quand le serveur en déclare un, avec les mêmes droits, la même file et le même quota.

#### Scenario: JET-01-S1 — jeton suivant accepté
- **GIVEN** une application dont la configuration déclare un jeton et un jeton suivant
- **WHEN** elle soumet deux demandes valides, l'une avec chaque jeton
- **THEN** les deux demandes sont servies sous le même alias

#### Scenario: JET-01-S2 — quota commun aux deux jetons
- **GIVEN** la même application, dont le quota de l'heure est épuisé avec le premier jeton
- **WHEN** elle soumet une demande avec le jeton suivant
- **THEN** la réponse est 429 avec le code `QUOTA_EXHAUSTED`

#### Scenario: JET-01-S3 — aucun jeton suivant
- **GIVEN** une application qui ne déclare qu'un jeton
- **WHEN** elle soumet une demande avec ce jeton
- **THEN** la demande est servie, comme avant ce changement

### Requirement: JET-02 — Jeton retiré refusé
Le service SHALL répondre 401 `UNAUTHENTICATED`, sans inférence, à un jeton que la configuration ne déclare plus, qu'il ait été le jeton ou le jeton suivant d'une application.

#### Scenario: JET-02-S1 — ancien jeton après le retrait
- **GIVEN** une configuration où l'ancien jeton suivant est devenu le jeton, et où l'ancien jeton a disparu
- **WHEN** une demande porte l'ancien jeton
- **THEN** la réponse est 401 avec le code `UNAUTHENTICATED`, et le moteur ne reçoit aucun appel

#### Scenario: JET-02-S2 — nouveau jeton après le retrait
- **GIVEN** la même configuration
- **WHEN** une demande porte le jeton conservé
- **THEN** la demande est servie

### Requirement: JET-03 — Un jeton, une seule application
Le service SHALL refuser de démarrer quand un même jeton est déclaré pour deux applications, ou deux fois pour la même, quel que soit son rang, et SHALL refuser un jeton suivant vide ou dont la valeur ne se résout pas.

#### Scenario: JET-03-S1 — jeton suivant partagé
- **GIVEN** le jeton suivant d'une application égal au jeton d'une autre
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant les deux clés, sans écrire le jeton

#### Scenario: JET-03-S2 — jeton répété pour une application
- **WHEN** le jeton et le jeton suivant d'une application sont égaux
- **THEN** le démarrage échoue en nommant les deux clés

#### Scenario: JET-03-S3 — jetons distincts
- **GIVEN** trois applications dont tous les jetons, suivants compris, sont distincts
- **WHEN** le service démarre
- **THEN** le démarrage réussit

#### Scenario: JET-03-S4 — jeton suivant irrésolu
- **GIVEN** un jeton suivant qui renvoie à une variable absente
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé, sans écrire sa valeur

### Requirement: JET-04 — Rang du jeton tracé sans le jeton
Le service SHALL écrire dans la ligne de journal d'une demande le rang du jeton reconnu, courant ou suivant, et SHALL NOT y écrire un jeton ni un fragment de jeton.

#### Scenario: JET-04-S1 — bascule observable
- **GIVEN** une application qui soumet une demande avec chaque jeton
- **WHEN** les journaux sont lus
- **THEN** une ligne porte le rang courant et l'autre le rang suivant, sous le même alias

#### Scenario: T06 — sentinelle
- **GIVEN** des jetons qui portent chacun une sentinelle distincte
- **WHEN** des demandes sont servies et d'autres refusées
- **THEN** aucune sentinelle n'apparaît dans les journaux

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

# Spec Delta

## Purpose

Permet à plusieurs applications de partager un moteur local sans que la charge ou le quota de l'une bloque les autres. Documentation durable : docs/architecture/arc42/08-concepts-transverses.md

## ADDED Requirements

### Requirement: ISO-01 — Quota isolé par application
Le service SHALL appliquer à chaque application authentifiée son propre quota et refuser ses demandes au-delà, sans effet sur les autres applications.

#### Scenario: T07 — quota épuisé
- **GIVEN** deux applications autorisées, dont la première a épuisé son quota
- **WHEN** chacune envoie une demande valide
- **THEN** la première reçoit 429 et la seconde reçoit 200
- **AND** le moteur ne reçoit qu'un seul appel

### Requirement: ISO-02 — Absence de famine
Le service SHALL servir à tour de rôle les applications qui ont des demandes en attente.

#### Scenario: ISO-02-S1 — charge mixte
- **GIVEN** une application qui garde sa file pleine et un moteur à délai fixe
- **WHEN** une seconde application envoie une demande
- **THEN** cette demande est la prochaine servie après le traitement en cours
- **AND** l'ordre d'arrivée est conservé à l'intérieur de chaque file

### Requirement: ISO-03 — File bornée par application
Le service SHALL borner la file de chaque application et SHALL NOT refuser une demande parce que la file d'une autre application est pleine.

#### Scenario: ISO-03-S1 — file pleine chez un voisin
- **GIVEN** une application dont la file est pleine
- **WHEN** une autre application, sans demande en attente, envoie une demande
- **THEN** la demande est admise
- **AND** la demande suivante de la première application reçoit 429

#### Scenario: ISO-03-S2 — place rendue
- **GIVEN** une application dont la file est pleine
- **WHEN** une de ses demandes en attente est servie ou abandonnée
- **THEN** sa demande suivante est admise

### Requirement: ISO-04 — Motif de refus distinct
Le service SHALL distinguer par un code stable un quota épuisé d'une file pleine.

#### Scenario: ISO-04-S1 — deux causes de 429
- **WHEN** une demande est refusée pour quota, puis une autre pour file pleine
- **THEN** les deux réponses sont 429 avec deux codes différents
- **AND** aucune ne révèle l'état d'une autre application

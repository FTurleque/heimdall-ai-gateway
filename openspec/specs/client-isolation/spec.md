# client-isolation Specification

## Purpose

Permet à plusieurs applications de partager un moteur local sans que la charge ou le quota de l'une bloque les autres. Documentation durable : docs/architecture/arc42/08-concepts-transverses.md

## Requirements

### Requirement: ISO-01 — Quota isolé par application
Le service SHALL admettre au plus 600 demandes par heure et par application, toutes opérations confondues et sauf réglage de l'exploitant, l'heure s'ouvrant à la première demande admise, et refuser les suivantes sans effet sur les autres applications.

#### Scenario: T07 — quota épuisé
- **GIVEN** deux applications autorisées, dont la première a épuisé son quota
- **WHEN** chacune envoie une demande valide
- **THEN** la première reçoit 429 et la seconde reçoit 200
- **AND** le moteur ne reçoit qu'un seul appel

#### Scenario: ISO-01-S1 — quota à la borne
- **GIVEN** une application qui a 599 demandes admises dans l'heure
- **WHEN** elle envoie deux demandes valides l'une après l'autre
- **THEN** la première est admise et la seconde reçoit 429 avec le code `QUOTA_EXHAUSTED`

#### Scenario: ISO-01-S2 — heure écoulée
- **GIVEN** une application dont le quota est épuisé
- **WHEN** l'heure ouverte par sa première demande admise est écoulée
- **THEN** sa demande suivante est admise

#### Scenario: ISO-01-S3 — refus sans consommation
- **GIVEN** une application dont la file est pleine
- **WHEN** une de ses demandes reçoit `BUSY` parce que sa file est pleine
- **THEN** son quota restant ne change pas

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
Le service SHALL refuser un quota épuisé par le code `QUOTA_EXHAUSTED` et une file pleine par le code `BUSY`.

#### Scenario: ISO-04-S1 — deux causes de 429
- **WHEN** une demande est refusée pour quota, puis une autre pour file pleine
- **THEN** les deux réponses sont 429, avec `QUOTA_EXHAUSTED` puis `BUSY`
- **AND** aucune ne révèle l'état d'une autre application

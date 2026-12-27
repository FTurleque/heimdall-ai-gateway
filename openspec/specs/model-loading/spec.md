# model-loading Specification

## Purpose

Charge le modèle d'une demande sans qu'une échéance ni un départ de client annule ce chargement, et garde le modèle des résumés en mémoire sans évincer celui d'une autre application. Documentation durable : docs/etude/exploitation.md

## Requirements

### Requirement: CHM-01 — Chargement qui survit à la demande
Quand le modèle d'une demande admise n'est pas en mémoire, ou l'est avec un autre contexte que celui de la demande, le service SHALL le charger sous l'échéance de chargement du serveur, distincte de celle de la demande. Il SHALL NOT interrompre ce chargement à l'échéance de la demande ni au départ du client, et SHALL NOT répéter la demande.

#### Scenario: CHM-01-S1 — chargement plus long que la demande
- **GIVEN** un moteur qui met plus longtemps à charger un modèle que l'échéance d'une demande
- **WHEN** une application envoie un résumé, un lot de textes ou une génération pour ce modèle
- **THEN** la réponse est 504 avec le code `TIMEOUT`, sans inférence
- **AND** le moteur ne constate aucune coupure du chargement

#### Scenario: CHM-01-S2 — demande suivante servie
- **GIVEN** une demande refusée par `TIMEOUT` pendant un chargement
- **WHEN** le chargement aboutit, puis l'application envoie une nouvelle demande
- **THEN** la réponse est 200
- **AND** le moteur n'a reçu qu'une demande de chargement

#### Scenario: CHM-01-S3 — départ du client
- **WHEN** le client part pendant le chargement
- **THEN** le chargement va à son terme et aucune inférence ne le suit

#### Scenario: CHM-01-S4 — modèle déjà en mémoire
- **WHEN** une demande vise un modèle en mémoire, avec le même contexte
- **THEN** le moteur ne reçoit aucune demande de chargement

#### Scenario: CHM-01-S5 — chargement en échec
- **WHEN** le moteur refuse le chargement avant l'échéance de la demande
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans inférence ni nouvel essai

#### Scenario: CHM-01-S6 — modèle en mémoire avec un autre contexte
- **WHEN** une demande vise un modèle en mémoire avec un autre contexte que le sien
- **THEN** le moteur reçoit une demande de chargement avant l'inférence

### Requirement: CHM-02 — Place gardée pendant le chargement
Le service SHALL garder la place active de la demande jusqu'à la fin du chargement qu'elle déclenche, même après sa réponse, puis la rendre une seule fois, que le chargement aboutisse, échoue ou dépasse l'échéance de chargement.

#### Scenario: CHM-02-S1 — autre application pendant un chargement
- **GIVEN** un chargement en cours, dont la demande a déjà reçu sa réponse
- **WHEN** une autre application envoie une demande et que son attente maximale expire
- **THEN** la réponse est 429 avec le code `BUSY`, et le moteur ne reçoit rien pour elle

#### Scenario: CHM-02-S2 — place rendue
- **GIVEN** une demande en attente pendant un chargement
- **WHEN** le chargement aboutit
- **THEN** cette demande prend la place active

#### Scenario: CHM-02-S3 — chargement sans fin
- **GIVEN** un moteur qui ne termine jamais un chargement
- **WHEN** l'échéance de chargement tombe
- **THEN** le service interrompt le chargement et rend la place active

### Requirement: CHM-03 — Maintien sans éviction
Après l'échauffement, le service SHALL prolonger à chaque période le modèle des résumés seulement s'il est en mémoire avec le contexte des résumés et si la place active est libre. Il SHALL NOT charger, sans demande, un modèle que le moteur a évincé.

#### Scenario: CHM-03-S1 — modèle évincé
- **GIVEN** un modèle des résumés échauffé, puis évincé par une génération
- **WHEN** une période de maintien s'écoule sans demande
- **THEN** le moteur ne reçoit aucune demande de chargement

#### Scenario: CHM-03-S2 — modèle en mémoire
- **GIVEN** un modèle des résumés en mémoire, avec le contexte des résumés, et une place active libre
- **WHEN** une période de maintien s'écoule
- **THEN** le moteur reçoit une demande de prolongation de ce modèle

#### Scenario: CHM-03-S3 — demande en cours
- **GIVEN** une demande qui occupe la place active
- **WHEN** une période de maintien s'écoule
- **THEN** le moteur ne reçoit ni prolongation ni chargement de la part du maintien

#### Scenario: CHM-03-S4 — modèle en mémoire avec un autre contexte
- **GIVEN** le modèle des résumés en mémoire avec le contexte d'un usage de génération
- **WHEN** une période de maintien s'écoule
- **THEN** le moteur ne reçoit aucune demande de chargement ni de prolongation

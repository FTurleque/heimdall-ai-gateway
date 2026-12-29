# startup-configuration Specification

## Purpose

Permet à l'exploitant de découvrir une configuration fausse au démarrage, par un message qui nomme la clé, au lieu d'un droit perdu ou d'un délai sans effet pendant une demande. Documentation durable : docs/etude/exploitation.md

## Requirements

### Requirement: CFG-01 — Durées réglées strictement positives
Le service SHALL refuser de démarrer quand la période de rafraîchissement, la durée de chargement, l'attente maximale dans la file, la durée totale, la durée totale d'un usage ou la durée de lecture du corps est nulle ou négative. Il SHALL aussi refuser une durée de lecture du corps inférieure à une milliseconde.

#### Scenario: CFG-01-S1 — durée nulle
- **GIVEN** une de ces durées réglée à zéro
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé et sa valeur

#### Scenario: CFG-01-S2 — durée négative
- **GIVEN** une de ces durées réglée sous zéro
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé et sa valeur

#### Scenario: CFG-01-S3 — plus petite durée admise
- **GIVEN** la durée de lecture du corps réglée à une milliseconde
- **WHEN** le service démarre
- **THEN** le démarrage réussit

### Requirement: CFG-02 — Opérations connues seulement
Le service SHALL refuser de démarrer quand une application déclare une opération que la passerelle n'offre pas.

#### Scenario: CFG-02-S1 — faute de frappe
- **GIVEN** une application dont les opérations contiennent `sumary`
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé de l'application et la valeur `sumary`

#### Scenario: CFG-02-S2 — opérations offertes
- **GIVEN** une application qui déclare chaque opération offerte
- **WHEN** le service démarre
- **THEN** le démarrage réussit et chaque opération lui est accordée

#### Scenario: CFG-02-S3 — aucune opération
- **GIVEN** une application sans opération déclarée
- **WHEN** le service démarre et qu'elle soumet une demande
- **THEN** le démarrage réussit et la réponse est 403 avec le code `FORBIDDEN`, sans inférence

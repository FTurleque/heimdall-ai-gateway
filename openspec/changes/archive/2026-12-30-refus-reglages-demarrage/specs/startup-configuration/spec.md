# Spec Delta

## MODIFIED Requirements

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

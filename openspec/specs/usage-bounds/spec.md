# usage-bounds Specification

## Purpose

Permet au serveur de régler, pour chaque usage de génération, l'échéance d'une demande et la longueur de sa sortie, dans la limite d'un plafond commun, sans que la demande puisse les choisir. Documentation durable : docs/architecture/diagrams/local-generation.md

## Requirements

### Requirement: BRN-01 — Échéance réglée par usage
Le service SHALL appliquer à une génération l'échéance totale que le serveur déclare pour son usage, et l'échéance commune quand l'usage n'en déclare pas.

#### Scenario: BRN-01-S1 — usage à échéance longue
- **GIVEN** un usage dont l'échéance déclarée dépasse l'échéance commune, et un faux moteur qui répond entre les deux
- **WHEN** une génération autorisée est soumise sur cet usage
- **THEN** la réponse est 200

#### Scenario: BRN-01-S2 — usage sans échéance déclarée
- **GIVEN** le même faux moteur et un usage qui ne déclare pas d'échéance
- **WHEN** une génération autorisée est soumise sur cet usage
- **THEN** la réponse est 504 avec le code `TIMEOUT`, et le moteur n'a reçu qu'un appel d'inférence

#### Scenario: BRN-01-S3 — flux à l'échéance de l'usage
- **GIVEN** un usage dont l'échéance déclarée est plus courte que la commune, et un faux moteur qui rend des fragments au-delà
- **WHEN** l'échéance de l'usage tombe pendant un flux
- **THEN** le flux se termine par son événement final, qui porte le code `TIMEOUT`, et la place d'admission est rendue

### Requirement: BRN-02 — Longueur de sortie réglée par usage
Le service SHALL refuser par 502 `BAD_RESPONSE` une sortie plus longue que la longueur que le serveur déclare pour l'usage, et appliquer la longueur commune quand l'usage n'en déclare pas.

#### Scenario: BRN-02-S1 — sortie à la longueur déclarée
- **GIVEN** un usage qui déclare une longueur de sortie, et un faux moteur dont la sortie a exactement cette longueur
- **WHEN** une génération autorisée est soumise
- **THEN** la réponse est 200

#### Scenario: BRN-02-S2 — sortie au-delà
- **GIVEN** le même usage et une sortie plus longue d'un point de code
- **WHEN** une génération autorisée est soumise
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans sortie rendue

#### Scenario: BRN-02-S3 — usage sans longueur déclarée
- **GIVEN** un usage qui ne déclare pas de longueur, et une sortie plus longue que la longueur commune
- **WHEN** une génération autorisée est soumise
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, comme avant ce changement

### Requirement: BRN-03 — Plafond du serveur
Le service SHALL refuser de démarrer quand un usage déclare une échéance ou une longueur de sortie supérieure au plafond du serveur, ou une valeur nulle ou négative.

#### Scenario: BRN-03-S1 — valeur au plafond
- **GIVEN** un usage dont l'échéance égale le plafond
- **WHEN** le service démarre
- **THEN** l'usage est servi

#### Scenario: BRN-03-S2 — valeur au-delà du plafond
- **GIVEN** un usage dont l'échéance dépasse le plafond d'une seconde
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé de l'usage et la clé du plafond

#### Scenario: BRN-03-S3 — valeur nulle
- **WHEN** un usage déclare une longueur de sortie de zéro
- **THEN** le démarrage échoue en nommant la clé de l'usage

### Requirement: BRN-04 — Bornes hors de portée de la demande
Le service SHALL refuser par 400 `INVALID_INPUT`, sans inférence, une demande qui porte un champ d'échéance ou de longueur de sortie.

#### Scenario: BRN-04-S1 — échéance imposée
- **WHEN** le corps d'une génération contient un champ `timeout`, `deadline` ou `maxLength`
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: BRN-04-S2 — demande sans borne
- **WHEN** le corps ne porte que les champs du contrat
- **THEN** la demande n'est pas refusée par la validation

# Spec Delta

## MODIFIED Requirements

### Requirement: Admission
Le service SHALL limiter les traitements à un actif, et les demandes en attente à quatre par application sauf réglage de l'exploitant, attendre au plus 10 s dans un total de 30 s et retirer les travaux annulés ou expirés.

#### Scenario: T04 — file pleine
- **GIVEN** une application qui a un traitement actif et quatre demandes en attente
- **WHEN** elle envoie une sixième requête
- **THEN** la réponse est 429 avec le code `BUSY`, sans appel supplémentaire

#### Scenario: ADM-01 — échéance totale en file
- **WHEN** l'échéance totale d'une demande tombe avant la fin de son attente maximale
- **THEN** la réponse est 504 avec le code `TIMEOUT` et sa place est libérée

#### Scenario: ADM-02 — attente maximale dépassée
- **GIVEN** un traitement actif et une échéance totale plus lointaine que l'attente maximale
- **WHEN** l'attente maximale d'une demande en file expire
- **THEN** elle est refusée par le code `BUSY`, sans inférence

#### Scenario: ADM-03 — départ des clients
- **GIVEN** un traitement actif et quatre demandes en attente
- **WHEN** les clients en attente partent, puis celui du traitement actif
- **THEN** la file se vide, puis la place active est rendue
- **AND** aucune des demandes en attente n'a atteint le moteur

#### Scenario: ADM-04 — ordre d'arrivée
- **GIVEN** plusieurs demandes en attente d'une même application
- **WHEN** la place active se libère pour cette application
- **THEN** sa demande arrivée la première est servie la première

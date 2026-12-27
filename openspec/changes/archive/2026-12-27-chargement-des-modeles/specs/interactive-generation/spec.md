# interactive-generation Delta

## MODIFIED Requirements

### Requirement: DLG-07 — Flux borné et interruptible
Le service SHALL terminer un flux à l'échéance totale de la demande et rendre la place d'admission dès que le client part, ou à la fin du chargement de modèle que sa demande a déclenché (CHM-02).

#### Scenario: DLG-07-S1 — échéance pendant le flux
- **GIVEN** un moteur simulé qui rend des fragments au-delà de l'échéance
- **WHEN** l'échéance totale tombe
- **THEN** l'événement final porte le code `TIMEOUT` et la place est rendue

#### Scenario: DLG-07-S2 — départ du client
- **WHEN** le client ferme la connexion pendant le flux
- **THEN** la place est rendue sans attendre la fin de la génération
- **AND** le journal porte l'issue `CANCELLED`

#### Scenario: DLG-07-S3 — départ pendant un chargement
- **WHEN** le client part pendant que le modèle de sa demande se charge
- **THEN** la place est rendue à la fin du chargement (CHM-02), sans inférence

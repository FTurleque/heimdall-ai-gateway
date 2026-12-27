# local-generation Delta

## MODIFIED Requirements

### Requirement: GNR-08 — Admission commune
Le service SHALL faire passer une génération par la même admission que les résumés et les vecteurs, avec la file et le quota de l'application, et rendre la place d'un client qui part, au plus tard à la fin du chargement de modèle que sa demande a déclenché (CHM-02).

#### Scenario: GNR-08-S1 — place occupée
- **GIVEN** une autre demande qui garde la place active
- **WHEN** l'attente maximale d'une génération expire
- **THEN** la réponse est 429 avec le code `BUSY`, sans appel au moteur

#### Scenario: GNR-08-S2 — quota commun
- **GIVEN** une application dont les résumés ont épuisé le quota
- **WHEN** elle envoie une génération
- **THEN** la réponse est 429 avec le code `QUOTA_EXHAUSTED`, sans appel au moteur

#### Scenario: GNR-08-S3 — départ du client
- **WHEN** le client part pendant la génération
- **THEN** la place est rendue sans attendre la réponse du moteur
- **AND** le journal porte l'issue `CANCELLED`

#### Scenario: GNR-08-S4 — départ pendant un chargement
- **WHEN** le client part pendant que le modèle de sa demande se charge
- **THEN** la place est rendue à la fin du chargement (CHM-02), sans inférence

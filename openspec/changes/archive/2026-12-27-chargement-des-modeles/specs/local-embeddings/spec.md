# local-embeddings Delta

## MODIFIED Requirements

### Requirement: VEC-09 — Admission commune aux opérations
Le service SHALL faire passer les lots de vecteurs par la même admission que les résumés, avec la file et le quota de l'application, et rendre la place d'un client qui part, au plus tard à la fin du chargement de modèle que sa demande a déclenché (CHM-02).

#### Scenario: VEC-09-S1 — place occupée
- **GIVEN** une autre demande qui garde la place active
- **WHEN** l'attente maximale d'un lot expire
- **THEN** la réponse est 429 avec le code `BUSY`, sans appel au moteur

#### Scenario: VEC-09-S2 — départ du client
- **WHEN** le client part pendant le calcul de son lot
- **THEN** la place est rendue sans attendre la réponse du moteur
- **AND** le journal porte l'issue `CANCELLED`, sans aucun texte

#### Scenario: VEC-09-S3 — quota commun
- **GIVEN** une application dont les résumés ont épuisé le quota
- **WHEN** elle envoie un lot de vecteurs
- **THEN** la réponse est 429 avec le code `QUOTA_EXHAUSTED`, sans appel au moteur

#### Scenario: VEC-09-S4 — départ pendant un chargement
- **WHEN** le client part pendant que le modèle de sa demande se charge
- **THEN** la place est rendue à la fin du chargement (CHM-02), sans inférence

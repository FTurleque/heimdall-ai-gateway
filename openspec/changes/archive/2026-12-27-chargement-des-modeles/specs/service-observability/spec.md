# service-observability Delta

## MODIFIED Requirements

### Requirement: OBS-04 — État publié par opération
Le service SHALL rendre dans le corps de `/health/ready` l'état de chaque opération servie, `ready` ou `unavailable`, sans changer la règle qui fixe le statut HTTP de cette route. Le service SHALL borner à 3 secondes le relevé du moteur que demande cette route, et SHALL NOT en mener deux à la fois.

#### Scenario: OBS-04-S1 — résumé prêt, vecteurs sans politique
- **GIVEN** un modèle des résumés chargé et échauffé, et aucune politique vectorielle
- **WHEN** `/health/ready` est appelée
- **THEN** la réponse est 200 et son corps donne `summary` à `ready` et `vectors` à `unavailable`

#### Scenario: OBS-04-S2 — résumé non prêt
- **GIVEN** un modèle des résumés dont l'échauffement n'a pas réussi
- **WHEN** `/health/ready` est appelée
- **THEN** la réponse est 503 et son corps donne `summary` à `unavailable`

#### Scenario: OBS-04-S3 — aucune inférence
- **WHEN** `/health/ready` est appelée dix fois de suite
- **THEN** le moteur ne reçoit aucune demande d'inférence ni de calcul de vecteurs

#### Scenario: OBS-04-S4 — génération sans moteur
- **GIVEN** des usages de génération déclarés et un moteur arrêté
- **WHEN** `/health/ready` est appelée
- **THEN** son corps donne `generation` à `unavailable`
- **AND** il ne nomme ni application ni usage

#### Scenario: OBS-04-S5 — moteur qui cesse de répondre
- **GIVEN** un moteur qui dit son cloud désactivé, puis ne répond plus
- **WHEN** plusieurs appels simultanés demandent `/health/ready`
- **THEN** ils partagent un seul relevé du moteur, et reçoivent 503 en moins de 5 secondes

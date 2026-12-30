# Spec Delta

## ADDED Requirements

### Requirement: MOT-09 — Vérifications du moteur conclues avant l'envoi
Avant d'envoyer un texte au moteur, le service SHALL avoir lu, pendant cette même demande, l'état du cloud et, pour un profil ou un lot de vecteurs, le condensé et la version exigés. Il SHALL grouper les lectures indépendantes, et SHALL n'envoyer aucun texte tant qu'une lecture manque ou refuse. Il SHALL réemployer la longueur d'une instruction seulement pour un condensé relu égal.

#### Scenario: MOT-09-S1 — lectures groupées
- **GIVEN** un faux moteur qui retient l'état du cloud jusqu'à recevoir la lecture du condensé
- **WHEN** une génération autorisée est soumise sur une route avec profil
- **THEN** la réponse est 200
- **AND** l'inférence part après la réponse de chaque lecture

#### Scenario: MOT-09-S2 — refus pendant une autre lecture
- **GIVEN** un faux moteur au cloud actif, qui retient la lecture du condensé
- **WHEN** un résumé, un lot de vecteurs ou une génération est soumis
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans attendre la lecture retenue
- **AND** le moteur ne reçoit aucun texte et la place d'admission est rendue

#### Scenario: MOT-09-S3 — runtime remplacé entre deux demandes
- **GIVEN** une génération servie, puis un runtime remplacé sous le même nom
- **WHEN** la même génération est soumise de nouveau
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans inférence

#### Scenario: MOT-09-S4 — longueur de l'instruction
- **GIVEN** un profil dont le manifeste déclare un préfixe commun à deux condensés, et un runtime remplacé de l'un à l'autre
- **WHEN** une génération est soumise après le remplacement
- **THEN** le service relit la longueur de l'instruction avant l'inférence
- **AND** la génération suivante, au condensé égal, ne la relit pas

#### Scenario: MOT-09-S5 — échéance ou départ pendant les lectures
- **GIVEN** un faux moteur qui ne répond à aucune lecture
- **WHEN** l'échéance passe, ou le client part
- **THEN** le service abandonne toutes les lectures et rend la place d'admission
- **AND** une échéance rend 504 avec le code `TIMEOUT`, sans inférence

# local-summary Delta

## MODIFIED Requirements

### Requirement: Disponibilité
Le service SHALL charger et échauffer le modèle approuvé sans attendre une demande. Il SHALL se déclarer prêt seulement quand une inférence d'échauffement sur un texte fixe a réussi et que le moteur, joignable, détient le runtime qualifié, en mémoire ou non. Un arrêt du moteur, constaté quand le service prolonge le modèle, SHALL imposer un nouvel échauffement.

#### Scenario: RDY-01 — modèle non chargé
- **WHEN** le premier chargement du modèle n'a pas abouti
- **THEN** `/health/live` répond 200 et `/health/ready` répond 503

#### Scenario: RDY-02 — échauffement non réussi
- **WHEN** le modèle est chargé et aucune inférence d'échauffement n'a réussi
- **THEN** `/health/ready` répond 503 et l'échauffement est retenté

#### Scenario: RDY-03 — service prêt
- **WHEN** l'échauffement a réussi et le moteur tient le modèle chargé
- **THEN** `/health/ready` répond 200, sans nouvelle inférence

#### Scenario: RDY-04 — modèle évincé
- **GIVEN** un échauffement réussi
- **WHEN** le moteur a évincé le modèle et détient toujours le runtime qualifié
- **THEN** `/health/ready` répond 200, sans chargement ni inférence

#### Scenario: RDY-05 — runtime retiré
- **GIVEN** un échauffement réussi
- **WHEN** le moteur ne détient plus le runtime qualifié
- **THEN** `/health/ready` répond 503

#### Scenario: RDY-06 — moteur arrêté puis relancé
- **GIVEN** un échauffement réussi, puis un arrêt du moteur, constaté à une période de maintien
- **WHEN** le moteur répond de nouveau
- **THEN** `/health/ready` répond 503 jusqu'à la réussite d'un nouvel échauffement

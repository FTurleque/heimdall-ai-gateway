# Spec Delta

## ADDED Requirements

### Requirement: PID-06 — Version du manifeste rendue à l'identique
Le service SHALL nommer un profil par la version telle que son manifeste l'écrit, avec ou sans guillemets.

#### Scenario: PID-06-S1 — version à zéro final
- **GIVEN** un manifeste synthétique dont la version est écrite `1.10` sans guillemets
- **WHEN** une génération autorisée est servie par ce profil
- **THEN** l'en-tête `Heimdall-Profile` et la ligne de journal portent la version `1.10`

#### Scenario: PID-06-S2 — version entre guillemets
- **GIVEN** le même manifeste, dont la version est écrite `"1.10"`
- **WHEN** une génération autorisée est servie par ce profil
- **THEN** l'en-tête porte la même version

#### Scenario: PID-06-S3 — version illisible
- **GIVEN** un manifeste dont la version est une liste
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant le champ

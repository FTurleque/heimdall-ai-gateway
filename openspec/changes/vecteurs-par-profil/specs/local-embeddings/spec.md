# Spec Delta

## ADDED Requirements

### Requirement: VEC-10 — Dimension déclarée vérifiée
Le service SHALL refuser par 502 `BAD_RESPONSE`, sans rendre aucun vecteur, un lot dont la dimension diffère de celle que déclare le profil de la politique vectorielle.

#### Scenario: VEC-10-S1 — dimension égale
- **GIVEN** un manifeste synthétique de type `embedding` qui déclare 3 dimensions et un faux moteur qui rend des vecteurs de 3 composantes
- **WHEN** un lot valide est soumis
- **THEN** la réponse est 200 et `signature.dimension` vaut 3

#### Scenario: VEC-10-S2 — dimension différente
- **GIVEN** le même manifeste et un faux moteur qui rend des vecteurs de 4 composantes
- **WHEN** un lot valide est soumis
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans `vectors` ni `signature`
- **AND** la place d'admission est rendue

#### Scenario: VEC-10-S3 — politique sans manifeste
- **GIVEN** une politique vectorielle qui nomme un modèle, sans manifeste
- **WHEN** un lot valide est soumis
- **THEN** la dimension rendue par le moteur est acceptée, comme avant ce changement

### Requirement: VEC-11 — Modèle de vecteurs tiré d'un profil publié
Le service SHALL, quand la politique vectorielle nomme un manifeste, appeler le modèle que ce manifeste déclare, et SHALL refuser de démarrer quand le manifeste n'est pas de type `embedding`, ne déclare pas de dimension, ou quand la politique nomme aussi un modèle.

#### Scenario: VEC-11-S1 — manifeste d'embeddings
- **GIVEN** une politique vectorielle qui nomme un manifeste synthétique de type `embedding`
- **WHEN** un lot valide est servi par un faux moteur qui enregistre le corps reçu
- **THEN** le corps nomme le modèle du manifeste

#### Scenario: VEC-11-S2 — manifeste d'un autre type
- **GIVEN** une politique vectorielle qui nomme un manifeste de type `generation`
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé de la politique et le type attendu

#### Scenario: VEC-11-S3 — modèle et manifeste ensemble
- **WHEN** la politique vectorielle nomme à la fois un modèle et un manifeste
- **THEN** le démarrage échoue en nommant les deux clés

#### Scenario: VEC-11-S4 — dimension absente
- **GIVEN** un manifeste de type `embedding` sans dimension
- **WHEN** le service démarre
- **THEN** le démarrage échoue avec le motif `MANIFEST_INVALID` et le champ de la dimension

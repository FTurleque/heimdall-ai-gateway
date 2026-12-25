# Spec Delta

## MODIFIED Requirements

### Requirement: GNR-01 — Génération sur consigne
Le service SHALL produire une sortie pour une demande autorisée qui porte un usage, soit un texte non blanc dans `text`, soit une conversation dans `messages` (DLG-01), jamais les deux, et une consigne facultative, comptant ensemble 12 000 points de code au plus, dans un corps JSON de 65 536 octets au plus.

#### Scenario: GNR-01-S1 — consigne et texte
- **GIVEN** une application qui porte le droit `generation` et un usage déclaré, de route `INJECTED`
- **WHEN** elle envoie cet usage, une consigne et un texte synthétiques
- **THEN** la réponse est 200 avec `requestId` et une sortie `text` non blanche
- **AND** le moteur reçoit un seul appel

#### Scenario: GNR-01-S2 — demande à la borne
- **WHEN** la consigne et le texte comptent ensemble 12 000 points de code
- **THEN** la réponse est 200

#### Scenario: GNR-01-S3 — demande au-delà de la borne
- **WHEN** la consigne et le texte comptent ensemble 12 001 points de code, ou le texte est blanc, ou le corps ne porte ni `text` ni `messages`, ou il porte les deux
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: GNR-01-S4 — corps trop grand
- **WHEN** le corps dépasse 65 536 octets
- **THEN** la réponse est 413 avec le code `TOO_LARGE`, sans inférence

### Requirement: GNR-03 — Route choisie par le serveur
Le service SHALL choisir le modèle et ses paramètres d'après l'application authentifiée et l'usage nommé, et refuser toute propriété autre que `usage`, `instruction`, `text`, `messages` et `responseSchema`.

#### Scenario: GNR-03-S1 — modèle ou option imposés
- **WHEN** le corps contient `model`, `options`, `system`, `stream`, `images` ou `keep_alive`
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: GNR-03-S2 — deux applications, deux modèles
- **GIVEN** deux applications qui déclarent chacune un usage de même nom, vers deux modèles
- **WHEN** chacune soumet la même demande
- **THEN** le moteur simulé reçoit pour chacune le modèle de sa route

#### Scenario: GNR-03-S3 — une application, deux usages
- **GIVEN** une application qui déclare deux usages, de modèles et de bornes de sortie différents
- **WHEN** elle soumet une demande pour chaque usage
- **THEN** le moteur simulé reçoit pour chacune le modèle et la borne de sortie de son usage

#### Scenario: GNR-03-S4 — usage absent ou mal formé
- **WHEN** le corps ne porte pas `usage`, ou un nom hors de la forme du contrat
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

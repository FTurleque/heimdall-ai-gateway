# Spec Delta

## MODIFIED Requirements

### Requirement: GNR-02 — Sortie selon le schéma
Le service SHALL rendre, en réponse entière, un objet conforme dans `output` quand la demande porte un `responseSchema` du sous-ensemble accepté pour les résumés, et un texte dans `text` quand elle n'en porte pas ; en flux, le texte arrive par événements (DLG-04) et un `responseSchema` est refusé (DLG-06).

#### Scenario: GNR-02-S1 — tableau d'entiers et date
- **GIVEN** un schéma dont la racine est un objet, avec un tableau d'entiers et une chaîne de format `date`
- **WHEN** une application autorisée soumet la demande
- **THEN** la réponse est 200 et `output` est un objet conforme au schéma
- **AND** la réponse ne contient pas `text`

#### Scenario: GNR-02-S2 — schéma hors du sous-ensemble
- **WHEN** le schéma porte une référence, dépasse 4 096 octets ou 5 niveaux
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: GNR-02-S3 — sortie non conforme
- **GIVEN** un moteur simulé qui rend un objet contraire au schéma
- **WHEN** la demande est soumise
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans sortie ni nouvelle tentative

#### Scenario: GNR-02-S4 — texte en flux
- **GIVEN** une demande sans `responseSchema`
- **WHEN** une application autorisée la soumet en demandant un flux
- **THEN** le texte arrive par événements de fragment, et aucune réponse ne porte `text` ni `output`

#### Scenario: GNR-02-S5 — nombre non fini
- **GIVEN** un schéma qui attend un nombre et un moteur simulé qui rend `1e400`
- **WHEN** la demande est soumise
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans sortie ni nouvelle tentative

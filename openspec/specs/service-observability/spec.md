# service-observability Specification

## Purpose

Permet à l'exploitant de mesurer l'usage de la passerelle par application et par opération, et à une application de connaître l'état d'une opération et le délai d'un refus de quota, sans qu'aucun contenu ne soit enregistré. Documentation durable : docs/architecture/diagrams/service-observability.md

## Requirements

### Requirement: OBS-01 — Demandes comptées par application, opération et issue
Le service SHALL compter chaque demande que la réception traite, une fois terminée, par application, opération et issue, l'issue étant `OK`, le code d'erreur rendu ou l'abandon du client, et SHALL compter une demande une seule fois.

La réception traite une demande dès qu'elle lit son jeton. N'ont ni ligne de journal ni compteur : un type de média inattendu (415), un corps dont la longueur annoncée dépasse 262 144 octets (413), un corps reçu trop lentement, et une erreur imprévue (500).

#### Scenario: OBS-01-S1 — trois issues
- **GIVEN** une application qui obtient un résumé, puis un refus `INVALID_INPUT`, puis un refus `BUSY`
- **WHEN** l'exploitant lit les mesures
- **THEN** les compteurs `OK`, `INVALID_INPUT` et `BUSY` de cette application pour `summary` valent chacun 1

#### Scenario: OBS-01-S2 — jeton inconnu
- **WHEN** une demande porte un jeton inconnu
- **THEN** elle est comptée sous une application anonyme, avec l'issue `UNAUTHENTICATED`
- **AND** aucun compteur ne porte un fragment du jeton

#### Scenario: OBS-01-S3 — départ du client
- **GIVEN** une demande en attente dont le client ferme la connexion
- **WHEN** l'exploitant lit les mesures
- **THEN** la demande est comptée une fois, sous une issue d'abandon, et n'est comptée ni `OK` ni `TIMEOUT`

### Requirement: OBS-02 — Durées d'attente et de moteur cumulées
Le service SHALL cumuler, par application et par opération, la durée passée en file et la durée passée dans le moteur des demandes qui ont obtenu une place, avec leur nombre. L'attente d'une demande qui quitte la file sans place SHALL NOT y entrer.

#### Scenario: OBS-02-S1 — demande admise
- **GIVEN** un faux moteur qui répond après un délai connu
- **WHEN** une demande est servie puis les mesures sont lues
- **THEN** le nombre de demandes admises vaut 1 et la durée de moteur cumulée est au moins ce délai

#### Scenario: OBS-02-S2 — demande refusée avant l'admission
- **WHEN** une demande est refusée par `INVALID_INPUT`
- **THEN** ni le nombre de demandes admises ni les durées cumulées ne changent

### Requirement: OBS-03 — Mesures sans contenu, réservées à un droit
Le service SHALL rendre les mesures aux seules applications dotées du droit `metrics`, et SHALL NOT y faire figurer un texte, un vecteur, une instruction, un jeton ni un identifiant de demande.

#### Scenario: OBS-03-S1 — droit absent
- **WHEN** la route des mesures est appelée sans jeton, puis avec le jeton d'une application sans le droit `metrics`
- **THEN** les réponses sont 401 `UNAUTHENTICATED`, puis 403 `FORBIDDEN`

#### Scenario: OBS-03-S2 — droit accordé
- **GIVEN** une application dotée du droit `metrics` et d'aucun autre
- **WHEN** elle appelle la route des mesures
- **THEN** la réponse est 200 et porte les compteurs
- **AND** cette application ne peut appeler ni le résumé, ni les vecteurs, ni la génération

#### Scenario: T06 — sentinelle
- **GIVEN** des demandes dont le texte, le jeton et la réponse simulée portent chacun une sentinelle
- **WHEN** les mesures sont lues
- **THEN** aucune sentinelle n'y apparaît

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

### Requirement: OBS-05 — Délai d'un refus de quota annoncé
Le service SHALL porter dans une réponse 429 `QUOTA_EXHAUSTED` l'en-tête `Retry-After`, égal au nombre de secondes qui restent avant la fin de l'heure ouverte de l'application, et SHALL NOT le porter dans une réponse `BUSY`.

#### Scenario: OBS-05-S1 — quota épuisé
- **GIVEN** une application dont le quota est épuisé et dont l'heure s'est ouverte il y a 600 secondes, sur une horloge de test
- **WHEN** elle soumet une demande
- **THEN** la réponse est 429 `QUOTA_EXHAUSTED` avec `Retry-After: 3000`

#### Scenario: OBS-05-S2 — file pleine
- **WHEN** une demande est refusée par `BUSY`
- **THEN** la réponse ne porte pas d'en-tête `Retry-After`

#### Scenario: OBS-05-S3 — voisin épuisé
- **GIVEN** deux applications, dont une seule a épuisé son quota
- **WHEN** l'autre soumet une demande valide
- **THEN** sa réponse ne porte ni `Retry-After` ni aucune indication sur sa voisine

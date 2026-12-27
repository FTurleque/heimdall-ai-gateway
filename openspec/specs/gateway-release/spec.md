# gateway-release Specification

## Purpose

Permet à une application de désigner la version de la passerelle qu'elle a qualifiée, d'en obtenir le binaire avec son empreinte et de reprendre un client qui applique les règles du contrat. Documentation durable : docs/developer/versions.md

## Requirements

### Requirement: REL-01 — Version du service égale à celle du contrat
Le contrôle des fondations SHALL échouer quand la version du `pom.xml` du service, ou celle du `pom.xml` du client de référence, diffère de la version du contrat `docs/api/heimdall.yaml`.

#### Scenario: REL-01-S1 — versions égales
- **GIVEN** un contrat et un `pom.xml` de même version
- **WHEN** `scripts/foundation/verify` s'exécute
- **THEN** le contrôle des versions réussit en nommant la version lue

#### Scenario: REL-01-S2 — versions différentes
- **GIVEN** un `pom.xml` dont la version a été changée pour l'essai
- **WHEN** `scripts/foundation/verify` s'exécute
- **THEN** le contrôle échoue en nommant les deux versions et leurs fichiers

#### Scenario: REL-01-S3 — version illisible
- **WHEN** l'un des fichiers comparés ne porte pas de version lisible
- **THEN** le contrôle échoue ; il ne rend pas un succès sans avoir rien comparé

#### Scenario: REL-01-S4 — client d'une autre version
- **GIVEN** un `pom.xml` du client de référence dont la version a été changée pour l'essai
- **WHEN** `scripts/foundation/verify` s'exécute
- **THEN** le contrôle échoue en nommant les deux versions et leurs fichiers

### Requirement: REL-03 — Client de référence conforme au contrat
Le client Java de référence SHALL lire chaque exemple de réponse et de refus de `docs/api/exemples.json`, rendre chaque refus sous son code stable, et SHALL NOT répéter une demande.

#### Scenario: REL-03-S1 — exemples du contrat
- **GIVEN** un serveur d'essai qui rend, tour à tour, chaque exemple de réponse et de refus du contrat
- **WHEN** le client appelle chaque opération du contrat qui rend un corps, la génération sous ses deux formes
- **THEN** chaque réponse est lue, et chaque refus est rendu avec son code
- **AND** le test compte au moins un exemple lu par opération

#### Scenario: REL-03-S2 — refus de quota
- **GIVEN** un serveur d'essai qui rend 429 `QUOTA_EXHAUSTED`
- **WHEN** le client soumet une demande
- **THEN** il rend ce refus à l'appelant, et le serveur n'a reçu qu'une demande

#### Scenario: REL-03-S3 — issue inconnue
- **GIVEN** un serveur d'essai qui ferme la connexion sans répondre
- **WHEN** le client soumet une demande
- **THEN** il rend une erreur qui dit l'issue inconnue, et le serveur n'a reçu qu'une demande

### Requirement: REL-04 — Espace vectoriel vérifié par le client
Le client Java de référence SHALL comparer `signature.id` d'une réponse vectorielle à l'identifiant que l'appelant attend, et SHALL NOT lui remettre de vecteurs quand ils diffèrent.

#### Scenario: REL-04-S1 — signature attendue
- **GIVEN** un appelant qui attend un identifiant et un serveur d'essai qui rend cet identifiant
- **WHEN** le client demande des vecteurs
- **THEN** il remet les vecteurs dans l'ordre des textes

#### Scenario: REL-04-S2 — autre signature
- **GIVEN** un serveur d'essai qui rend un autre identifiant
- **WHEN** le client demande des vecteurs
- **THEN** il rend une erreur qui nomme les deux identifiants et ne remet aucun vecteur

#### Scenario: REL-04-S3 — premier relevé
- **GIVEN** un appelant qui n'attend encore aucun identifiant et le dit explicitement
- **WHEN** le client demande des vecteurs
- **THEN** il remet les vecteurs et l'identifiant relevé

### Requirement: REL-02 — Artefacts d'une version publiés avec leur empreinte
Le workflow de publication SHALL, pour une étiquette de version, construire le jar et l'image depuis le commit étiqueté et publier leurs empreintes SHA-256, et SHALL NOT publier quand l'étiquette diffère de la version du contrat ou quand un contrôle obligatoire de ce commit n'a pas réussi.

#### Scenario: REL-02-S1 — étiquette conforme
- **GIVEN** un commit de `main` dont les contrôles obligatoires ont réussi et une étiquette égale à la version du contrat
- **WHEN** l'étiquette est poussée
- **THEN** le jar et l'image sont publiés avec leurs empreintes
- **AND** l'image publiée est attendue saine avant la publication

#### Scenario: REL-02-S2 — étiquette différente de la version
- **WHEN** une étiquette qui ne correspond pas à la version du contrat est poussée
- **THEN** le workflow échoue avant toute construction et ne publie rien

#### Scenario: REL-02-S3 — contrôle non réussi
- **GIVEN** un commit dont un contrôle obligatoire a échoué ou n'a pas été exécuté
- **WHEN** une étiquette conforme est poussée sur ce commit
- **THEN** le workflow échoue et ne publie rien

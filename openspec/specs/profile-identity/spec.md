# profile-identity Specification

## Purpose

Garantit qu'une route vers un profil publié par Watchtower n'appelle qu'un profil au statut admis par le serveur, dans un runtime identique à celui qui a été qualifié, et que le profil servi est nommé sans rien révéler de son contenu. Documentation durable : docs/architecture/diagrams/prompt-strategy.md

## Requirements

### Requirement: PID-01 — Statut admis par le serveur
Le service SHALL refuser de démarrer quand une route nomme un manifeste dont le `status` est absent de la liste des statuts admis par le serveur, et SHALL NOT accepter une liste qui admet `design` ou `retired`.

#### Scenario: PID-01-S1 — statut admis
- **GIVEN** une liste qui admet `experimental` et un usage de génération dont le manifeste synthétique est `experimental`
- **WHEN** le service démarre
- **THEN** la route est servie

#### Scenario: PID-01-S2 — statut hors liste
- **GIVEN** une liste qui admet `stable` seulement et le même manifeste
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé de la route, le profil et son statut

#### Scenario: PID-01-S3 — liste qui admet design
- **WHEN** la configuration place `design` ou `retired` dans la liste des statuts admis
- **THEN** le démarrage échoue en nommant la clé de configuration

#### Scenario: PID-01-S4 — manifeste du résumé
- **GIVEN** `heimdall.engine.profile-manifest` vers un manifeste au statut `design`
- **WHEN** le service démarre
- **THEN** le démarrage échoue comme pour un usage de génération

### Requirement: PID-02 — Runtime identique au runtime qualifié
Le service SHALL comparer le condensé du runtime lu dans le moteur au condensé que le manifeste de la route déclare, et SHALL répondre 503 `UNAVAILABLE`, sans inférence, tant qu'ils diffèrent.

#### Scenario: PID-02-S1 — condensé égal
- **GIVEN** un faux moteur dont le runtime porte le condensé déclaré par le manifeste
- **WHEN** une génération autorisée est soumise sur cette route
- **THEN** la demande est servie

#### Scenario: PID-02-S2 — condensé différent
- **GIVEN** un faux moteur dont le runtime de même nom porte un autre condensé
- **WHEN** une génération autorisée est soumise sur cette route
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`
- **AND** le moteur ne reçoit aucune demande d'inférence et la place d'admission est rendue

#### Scenario: PID-02-S3 — condensé non déclaré
- **GIVEN** une route vers un manifeste qui ne déclare aucun condensé de runtime
- **WHEN** le service démarre
- **THEN** le démarrage échoue avec le motif `MANIFEST_INVALID` et le champ du condensé

#### Scenario: PID-02-S4 — profil du résumé remplacé
- **GIVEN** un résumé servi par un profil dont le runtime est remplacé sous le même nom
- **WHEN** `/health/ready` est appelée après le contrôle de disponibilité suivant
- **THEN** la réponse est 503, et une demande de résumé reçoit 503 `UNAVAILABLE`

### Requirement: PID-03 — Version minimale du moteur respectée
Le service SHALL répondre 503 `UNAVAILABLE`, sans inférence, sur une route dont le manifeste déclare une `runtime.minimum_version` supérieure à la version du moteur.

#### Scenario: PID-03-S1 — version égale à la minimale
- **GIVEN** un faux moteur dont la version égale `runtime.minimum_version`
- **WHEN** une demande autorisée est soumise sur cette route
- **THEN** la demande est servie

#### Scenario: PID-03-S2 — version inférieure
- **GIVEN** un faux moteur dont la version précède `runtime.minimum_version`
- **WHEN** une demande autorisée est soumise sur cette route
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans inférence

#### Scenario: PID-03-S3 — version non déclarée
- **GIVEN** un manifeste sans `runtime.minimum_version`
- **WHEN** une demande autorisée est soumise sur cette route
- **THEN** la version du moteur n'est pas un motif de refus

### Requirement: PID-04 — Jeu de contrat de Watchtower exécuté
Le contrôle du prototype SHALL exécuter chaque cas de portée `common` du jeu de contrat publié par Watchtower, et SHALL échouer quand le lecteur de manifestes rend un autre verdict ou un autre champ fautif que le cas.

#### Scenario: PID-04-S1 — verdicts concordants
- **GIVEN** la copie du jeu de contrat et l'identifiant du commit de Watchtower dont elle vient
- **WHEN** `mvn verify` s'exécute
- **THEN** chaque cas `common` rend son verdict et son champ fautif
- **AND** le test compte au moins un cas accepté et un cas refusé

#### Scenario: PID-04-S2 — verdict divergent
- **GIVEN** un cas dont le verdict attendu est inversé pour l'essai
- **WHEN** `mvn verify` s'exécute
- **THEN** le contrôle échoue en nommant le fichier du cas

#### Scenario: PID-04-S3 — jeu absent ou vide
- **WHEN** la copie du jeu est absente ou ne contient aucun cas `common`
- **THEN** le contrôle échoue ; il ne rend pas un succès sans avoir rien lu

### Requirement: PID-05 — Profil nommé sans contenu
Le service SHALL porter dans chaque réponse 200 servie par un profil l'en-tête `Heimdall-Profile`, formé de l'identifiant du profil et de sa version, les écrire dans la ligne de journal de la demande, et SHALL NOT y placer le nom du runtime, une instruction ni un condensé.

#### Scenario: PID-05-S1 — génération par un profil
- **GIVEN** un usage dont la route nomme le profil synthétique `essai-embedded` en version `0.1.0`
- **WHEN** une génération autorisée réussit
- **THEN** la réponse porte `Heimdall-Profile: essai-embedded@0.1.0` et la ligne de journal nomme ce profil et cette version

#### Scenario: PID-05-S2 — modèle de base
- **GIVEN** un usage dont la route nomme un modèle de base
- **WHEN** une génération autorisée réussit
- **THEN** la réponse ne porte pas l'en-tête `Heimdall-Profile`

#### Scenario: PID-05-S3 — refus
- **WHEN** une demande est refusée, quel que soit le code
- **THEN** la réponse ne porte pas l'en-tête `Heimdall-Profile`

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

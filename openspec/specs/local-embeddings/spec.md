# local-embeddings Specification

## Purpose

Permet à une application autorisée d'obtenir des vecteurs calculés localement et de vérifier qu'ils appartiennent au même espace que son index. Documentation durable : docs/etude/integration.md

## Requirements

### Requirement: VEC-01 — Lot complet et ordonné
Le service SHALL accepter un lot de 1 à 32 textes non blancs de 12 000 points de code au plus chacun, dans un corps de 262 144 octets au plus, et rendre un vecteur par texte, dans l'ordre reçu, tous de la dimension annoncée et composés de nombres finis.

#### Scenario: VEC-01-S1 — lot avec doublons et accents
- **GIVEN** un lot synthétique contenant des accents et deux textes identiques
- **WHEN** une application autorisée le soumet
- **THEN** la réponse 200 contient autant de vecteurs que de textes, dans le même ordre
- **AND** les deux textes identiques ont le même vecteur

#### Scenario: VEC-01-S2 — lot à la borne
- **WHEN** le lot compte 32 textes, ou un texte de 12 000 points de code
- **THEN** la réponse est 200 avec un vecteur par texte

#### Scenario: VEC-01-S3 — lot au-delà ou vide
- **WHEN** le lot est vide, compte 33 textes, un texte de 12 001 points de code ou un texte blanc
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: VEC-01-S4 — corps trop grand
- **WHEN** 32 textes de longueur permise dépassent ensemble 262 144 octets
- **THEN** la réponse est 413 avec le code `TOO_LARGE`, sans inférence

### Requirement: VEC-02 — Refus d'un résultat incomplet
Le service SHALL refuser en entier une réponse du moteur où un vecteur manque, change de dimension, contient une valeur non finie ou n'est pas de norme 1.

#### Scenario: VEC-02-S1 — vecteur manquant
- **GIVEN** un moteur simulé qui rend un vecteur de moins que demandé
- **WHEN** le lot est soumis
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans aucun vecteur
- **AND** aucune nouvelle tentative n'est émise

#### Scenario: VEC-02-S2 — vecteur invalide
- **GIVEN** un moteur simulé qui rend une dimension différente, une valeur non finie ou une norme différente de 1
- **WHEN** le lot est soumis
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans aucun vecteur

### Requirement: VEC-03 — Signature de l'espace
Le service SHALL joindre à chaque réponse une signature qui change dès que le modèle, la dimension, la normalisation ou la préparation des entrées change, ou que le moteur passe à une version non qualifiée équivalente.

#### Scenario: T08 — même dimension, autre digest
- **GIVEN** une signature enregistrée avec un premier modèle
- **WHEN** le modèle est remplacé par un autre de même dimension
- **THEN** la signature rendue est différente
- **AND** le client dispose de cette signature avant d'écrire dans son index

#### Scenario: VEC-03-S1 — version équivalente du moteur
- **GIVEN** une version du moteur que l'exploitant déclare équivalente à la référence
- **WHEN** un lot est soumis
- **THEN** la signature est celle de la version de référence

#### Scenario: VEC-03-S2 — version non qualifiée du moteur
- **WHEN** le moteur annonce une version absente de la politique
- **THEN** la signature porte cette version et diffère de celle de la référence

#### Scenario: VEC-03-S3 — remplacement pendant la demande
- **WHEN** le modèle ou la version du moteur change entre le début et la fin du calcul
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans vecteur ni signature

### Requirement: VEC-04 — Texte trop long refusé
Le service SHALL refuser un lot dont un texte dépasse le contexte que le moteur applique au modèle et SHALL NOT tronquer un texte en silence.

#### Scenario: VEC-04-S1 — un texte trop long
- **WHEN** un texte du lot dépasse le contexte appliqué au modèle
- **THEN** la réponse est 422 avec le code `CONTEXT_LIMIT` et désigne la position du premier texte trop long
- **AND** elle ne contient ni vecteur ni extrait du texte

#### Scenario: VEC-04-S2 — moteur contradictoire
- **WHEN** le moteur refuse le lot pour sa longueur mais accepte chaque texte seul
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans position ni vecteur

### Requirement: VEC-05 — Modèle choisi par le serveur
Le service SHALL choisir le modèle d'après l'application et l'opération, et refuser toute demande qui impose un modèle.

#### Scenario: VEC-05-S1 — modèle imposé
- **WHEN** le corps contient un champ `model`
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

### Requirement: VEC-06 — Échéance pendant la recherche de position
Le service SHALL répondre 504, sans position, quand l'échéance de la demande tombe avant que le texte trop long soit trouvé, et SHALL NOT désigner une position qu'il n'a pas établie.

#### Scenario: VEC-06-S1 — échéance avant la position
- **GIVEN** un moteur simulé lent et un lot dont le dernier texte dépasse le contexte
- **WHEN** l'échéance tombe pendant la recherche de position
- **THEN** la réponse est 504 avec le code `TIMEOUT`, sans `textIndex` ni vecteur
- **AND** la place d'admission est rendue

### Requirement: VEC-07 — Droit propre aux vecteurs
Le service SHALL exiger le droit `vectors` avant tout calcul et refuser chaque lot quand l'exploitant n'a approuvé aucun modèle de vecteurs.

#### Scenario: VEC-07-S1 — jeton ou droit absent
- **WHEN** une demande porte un jeton inconnu, puis celui d'un client sans le droit `vectors`
- **THEN** les réponses sont 401 `UNAUTHENTICATED`, puis 403 `FORBIDDEN`
- **AND** le moteur ne reçoit aucun appel

#### Scenario: VEC-07-S2 — politique vectorielle absente
- **GIVEN** une passerelle sans modèle de vecteurs approuvé
- **WHEN** un client autorisé soumet un lot valide
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans appel au moteur

### Requirement: VEC-08 — Panne du moteur sans reprise
Le service SHALL signaler une panne du moteur pendant un lot par un code stable, sans vecteur, sans nouvelle tentative et sans envoi à un autre moteur.

#### Scenario: VEC-08-S1 — moteur en erreur
- **WHEN** le moteur répond par une erreur de serveur
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, après un seul calcul demandé

#### Scenario: VEC-08-S2 — échéance dépassée
- **WHEN** le moteur ne répond pas avant l'échéance de la demande
- **THEN** la réponse est 504 avec le code `TIMEOUT`, après un seul calcul demandé
- **AND** la place d'admission est rendue

#### Scenario: VEC-08-S3 — cloud du moteur actif
- **WHEN** le moteur déclare que son cloud n'est pas désactivé
- **THEN** la demande est refusée et le moteur ne reçoit aucun texte

### Requirement: VEC-09 — Admission commune aux opérations
Le service SHALL faire passer les lots de vecteurs par la même admission que les résumés, avec la file et le quota de l'application, et rendre la place d'un client qui part, au plus tard à la fin du chargement de modèle que sa demande a déclenché (CHM-02).

#### Scenario: VEC-09-S1 — place occupée
- **GIVEN** une autre demande qui garde la place active
- **WHEN** l'attente maximale d'un lot expire
- **THEN** la réponse est 429 avec le code `BUSY`, sans appel au moteur

#### Scenario: VEC-09-S2 — départ du client
- **WHEN** le client part pendant le calcul de son lot
- **THEN** la place est rendue sans attendre la réponse du moteur
- **AND** le journal porte l'issue `CANCELLED`, sans aucun texte

#### Scenario: VEC-09-S3 — quota commun
- **GIVEN** une application dont les résumés ont épuisé le quota
- **WHEN** elle envoie un lot de vecteurs
- **THEN** la réponse est 429 avec le code `QUOTA_EXHAUSTED`, sans appel au moteur

#### Scenario: VEC-09-S4 — départ pendant un chargement
- **WHEN** le client part pendant que le modèle de sa demande se charge
- **THEN** la place est rendue à la fin du chargement (CHM-02), sans inférence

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
- **THEN** la dimension rendue par le moteur est acceptée, sans comparaison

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

### Requirement: VEC-12 — Profil de vecteurs admis et identique au runtime qualifié
Le service SHALL refuser de démarrer quand le manifeste de la politique vectorielle porte un statut que le serveur n'admet pas ou ne déclare aucun condensé, et SHALL répondre 503 `UNAVAILABLE`, sans inférence, quand le condensé du modèle ou la version du moteur ne satisfait pas ce manifeste.

#### Scenario: VEC-12-S1 — statut non admis
- **GIVEN** un manifeste synthétique de type `embedding` au statut `design`
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé de la politique et le statut

#### Scenario: VEC-12-S2 — condensé absent
- **GIVEN** un manifeste de type `embedding` sans condensé de runtime
- **WHEN** le service démarre
- **THEN** le démarrage échoue avec le motif `MANIFEST_INVALID` et le champ du condensé

#### Scenario: VEC-12-S3 — modèle remplacé
- **GIVEN** un manifeste dont le condensé diffère de celui que le faux moteur annonce
- **WHEN** un lot valide est soumis
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`
- **AND** le faux moteur ne reçoit aucune demande de vecteurs

#### Scenario: VEC-12-S4 — moteur trop ancien
- **GIVEN** un manifeste dont la version minimale dépasse celle du faux moteur
- **WHEN** un lot valide est soumis
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans inférence

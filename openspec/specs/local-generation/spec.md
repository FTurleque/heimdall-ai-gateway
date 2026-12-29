# local-generation Specification

## Purpose

Permet à une application autorisée d'obtenir du moteur local une sortie, en texte ou en objet, à partir de sa propre consigne et d'un texte, pour un usage qu'elle nomme, sans choisir ni le modèle ni ses paramètres. Documentation durable : docs/etude/integration.md

## Requirements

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

### Requirement: GNR-04 — Droit propre à la génération
Le service SHALL exiger le droit `generation` avant toute inférence et refuser la demande dont l'usage n'est pas déclaré pour l'application, sans révéler les usages d'une autre.

#### Scenario: GNR-04-S1 — jeton ou droit absent
- **WHEN** une demande porte un jeton inconnu, puis celui d'une application sans le droit `generation`
- **THEN** les réponses sont 401 `UNAUTHENTICATED`, puis 403 `FORBIDDEN`
- **AND** le moteur ne reçoit aucun appel

#### Scenario: GNR-04-S2 — usage non déclaré
- **GIVEN** une application qui porte le droit `generation`, et un usage déclaré pour une autre application seulement
- **WHEN** elle soumet une demande valide pour cet usage, puis pour un usage qu'aucune application ne déclare
- **THEN** les deux réponses sont 403 avec le code `FORBIDDEN`, identiques, sans appel au moteur

#### Scenario: GNR-04-S3 — modèle absent du moteur
- **GIVEN** un usage déclaré dont le modèle n'est pas installé dans le moteur
- **WHEN** une application autorisée soumet une demande valide
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, sans sortie

### Requirement: GNR-05 — Une seule instruction par appel
Le service SHALL transmettre au moteur une seule instruction système, celle du propriétaire déclaré par la stratégie de prompt de la route, et refuser la demande qui la contredit.

#### Scenario: GNR-05-S1 — route INJECTED
- **GIVEN** une route `INJECTED`
- **WHEN** une demande porte une consigne
- **THEN** le moteur simulé reçoit un seul message système, égal à cette consigne

#### Scenario: GNR-05-S2 — consigne absente sur une route INJECTED
- **GIVEN** une route `INJECTED`
- **WHEN** une demande ne porte aucune consigne
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: GNR-05-S3 — consigne sur une route EMBEDDED
- **GIVEN** une route `EMBEDDED`
- **WHEN** une demande porte une consigne
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: GNR-05-S4 — route EMBEDDED sans consigne
- **GIVEN** une route `EMBEDDED`
- **WHEN** une demande ne porte que le texte
- **THEN** le moteur simulé ne reçoit ni message système, ni `template`, ni option de génération

### Requirement: GNR-06 — Demande hors contexte refusée
Le service SHALL refuser une demande dont la consigne et le texte, ou la consigne et la conversation, peuvent dépasser le contexte du modèle de la route et SHALL NOT les tronquer.

#### Scenario: GNR-06-S1 — contexte dépassé
- **GIVEN** une route dont le contexte est plus petit que la demande
- **WHEN** une application autorisée la soumet
- **THEN** la réponse est 422 avec le code `CONTEXT_LIMIT`, sans inférence
- **AND** la réponse ne contient aucun extrait de la consigne ni du texte

#### Scenario: GNR-06-S2 — conversation hors contexte
- **GIVEN** une route dont le contexte est plus petit que la consigne et les messages d'une conversation
- **WHEN** une application autorisée la soumet
- **THEN** la réponse est 422 avec le code `CONTEXT_LIMIT`, sans inférence
- **AND** aucun message n'est retiré ni tronqué

### Requirement: GNR-07 — Sortie interrompue refusée
Le service SHALL refuser une sortie que le moteur interrompt à la borne de jetons de la route et SHALL NOT la rendre comme complète : en réponse entière, il ne rend aucune sortie ; en flux ouvert, l'événement final porte le code `BAD_RESPONSE` et aucun événement d'achèvement n'est envoyé (DLG-04).

#### Scenario: GNR-07-S1 — arrêt à la borne
- **GIVEN** un moteur simulé qui termine par un arrêt à la longueur
- **WHEN** la demande est soumise
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans sortie

#### Scenario: GNR-07-S2 — arrêt normal
- **GIVEN** un moteur simulé qui termine par un arrêt normal
- **WHEN** la demande est soumise
- **THEN** la réponse est 200 avec la sortie entière

#### Scenario: GNR-07-S3 — arrêt à la borne pendant un flux
- **GIVEN** un moteur simulé qui rend un fragment puis termine par un arrêt à la longueur
- **WHEN** la demande est soumise en demandant un flux
- **THEN** l'événement final porte le code `BAD_RESPONSE`, et aucun événement d'achèvement n'est envoyé

#### Scenario: GNR-07-S4 — arrêt à la borne avant tout fragment
- **GIVEN** un moteur simulé qui termine par un arrêt à la longueur sans avoir rendu de fragment
- **WHEN** la demande est soumise en demandant un flux
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans flux

### Requirement: GNR-08 — Admission commune
Le service SHALL faire passer une génération par la même admission que les résumés et les vecteurs, avec la file et le quota de l'application, et rendre la place d'un client qui part, au plus tard à la fin du chargement de modèle que sa demande a déclenché (CHM-02).

#### Scenario: GNR-08-S1 — place occupée
- **GIVEN** une autre demande qui garde la place active
- **WHEN** l'attente maximale d'une génération expire
- **THEN** la réponse est 429 avec le code `BUSY`, sans appel au moteur

#### Scenario: GNR-08-S2 — quota commun
- **GIVEN** une application dont les résumés ont épuisé le quota
- **WHEN** elle envoie une génération
- **THEN** la réponse est 429 avec le code `QUOTA_EXHAUSTED`, sans appel au moteur

#### Scenario: GNR-08-S3 — départ du client
- **WHEN** le client part pendant la génération
- **THEN** la place est rendue sans attendre la réponse du moteur
- **AND** le journal porte l'issue `CANCELLED`

#### Scenario: GNR-08-S4 — départ pendant un chargement
- **WHEN** le client part pendant que le modèle de sa demande se charge
- **THEN** la place est rendue à la fin du chargement (CHM-02), sans inférence

### Requirement: GNR-09 — Panne sans reprise
Le service SHALL signaler une panne du moteur pendant une génération par un code stable, sans nouvelle tentative et sans envoi à un autre moteur : en réponse entière, sans sortie ; en flux, après un premier fragment, par l'événement final (DLG-04).

#### Scenario: GNR-09-S1 — moteur en erreur
- **WHEN** le moteur répond par une erreur de serveur
- **THEN** la réponse est 503 avec le code `UNAVAILABLE`, après un seul appel

#### Scenario: GNR-09-S2 — échéance dépassée
- **WHEN** le moteur ne répond pas avant l'échéance de la demande
- **THEN** la réponse est 504 avec le code `TIMEOUT`, après un seul appel
- **AND** la place d'admission est rendue

#### Scenario: GNR-09-S3 — cloud du moteur actif
- **WHEN** le moteur déclare que son cloud n'est pas désactivé
- **THEN** la demande est refusée et le moteur ne reçoit ni consigne ni texte

#### Scenario: GNR-09-S4 — panne après un fragment
- **GIVEN** un moteur simulé qui échoue après avoir rendu un fragment
- **WHEN** la demande est soumise en demandant un flux
- **THEN** l'événement final porte le code `UNAVAILABLE`, après un seul appel
- **AND** la place d'admission est rendue

### Requirement: GNR-10 — Consigne et contenu hors des traces
Le service SHALL exclure la consigne, le texte, la sortie et le jeton de ses journaux et de ses réponses d'erreur.

#### Scenario: GNR-10-S1 — demande servie
- **GIVEN** une consigne et un texte qui contiennent chacun un marqueur synthétique
- **WHEN** la demande est servie
- **THEN** le journal porte l'application, l'opération, l'issue et la durée
- **AND** aucun marqueur n'apparaît dans le journal

#### Scenario: GNR-10-S2 — demande refusée
- **GIVEN** les mêmes marqueurs
- **WHEN** la demande est refusée pour sa taille, son contexte ou son schéma
- **THEN** ni le journal ni le corps de la réponse ne contiennent un marqueur

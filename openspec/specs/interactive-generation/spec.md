# interactive-generation Specification

## Purpose

Permet à une application autorisée de mener une conversation à plusieurs tours avec le moteur local et de recevoir la sortie au fil de l'eau, la passerelle ne gardant aucune conversation entre deux demandes. Documentation durable : docs/etude/integration.md

## Requirements

### Requirement: DLG-01 — Conversation bornée
Le service SHALL accepter, à la place du texte, une suite ordonnée de messages non blancs de rôle `user` ou `assistant`, terminée par un message `user`, la consigne et les messages comptant ensemble 12 000 points de code au plus.

#### Scenario: DLG-01-S1 — trois tours
- **GIVEN** une application autorisée et un usage déclaré
- **WHEN** elle envoie cinq messages alternés, terminés par un message `user`
- **THEN** la réponse est 200 et le moteur simulé reçoit les cinq messages, dans l'ordre

#### Scenario: DLG-01-S2 — conversation à la borne
- **WHEN** la consigne et les messages comptent ensemble 12 000 points de code
- **THEN** la réponse est 200

#### Scenario: DLG-01-S3 — conversation au-delà de la borne
- **WHEN** la consigne et les messages comptent ensemble 12 001 points de code
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: DLG-01-S4 — conversation mal formée
- **WHEN** la suite est vide, se termine par un message `assistant`, porte un message blanc, ou accompagne un champ `text`
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

### Requirement: DLG-02 — Rôle système réservé à la consigne
Le service SHALL refuser un message de rôle autre que `user` ou `assistant` et SHALL NOT transmettre au moteur une instruction système venue de la conversation.

#### Scenario: DLG-02-S1 — message système dans la conversation
- **WHEN** un message porte le rôle `system` ou `tool`
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: DLG-02-S2 — consigne et conversation
- **GIVEN** un usage de route `INJECTED`
- **WHEN** une demande porte une consigne et une conversation
- **THEN** le moteur simulé reçoit un seul message système, égal à la consigne

### Requirement: DLG-03 — Aucune conversation conservée
Le service SHALL NOT conserver un message ni une sortie entre deux demandes.

#### Scenario: DLG-03-S1 — deux demandes successives
- **GIVEN** une première conversation servie
- **WHEN** la même application envoie une seconde demande d'un seul message
- **THEN** le moteur simulé ne reçoit que ce message et la consigne

### Requirement: DLG-04 — Flux à issue explicite
Le service SHALL, quand le client demande un flux, envoyer la sortie par fragments ordonnés et, quand le flux est ouvert par un premier fragment, le terminer par un seul événement final qui porte soit l'achèvement, soit un code d'erreur stable.

#### Scenario: DLG-04-S1 — sortie complète
- **GIVEN** un moteur simulé qui rend trois fragments puis un arrêt normal
- **WHEN** une application autorisée demande un flux
- **THEN** elle reçoit les trois fragments dans l'ordre, puis l'événement final d'achèvement avec `requestId`

#### Scenario: DLG-04-S2 — sortie coupée à la borne
- **GIVEN** un moteur simulé qui termine par un arrêt à la longueur
- **WHEN** le flux se termine
- **THEN** l'événement final porte le code `BAD_RESPONSE`, et aucun événement d'achèvement n'est envoyé

#### Scenario: DLG-04-S3 — panne en cours de flux
- **GIVEN** un moteur simulé qui échoue après le premier fragment
- **WHEN** le flux se termine
- **THEN** l'événement final porte le code `UNAVAILABLE`, sans nouvelle tentative
- **AND** la place d'admission est rendue

### Requirement: DLG-05 — Refus avant le premier fragment
Le service SHALL rendre tout refus et toute panne antérieurs au premier fragment par une réponse HTTP ordinaire, avec son statut et son code, et SHALL NOT ouvrir de flux pour les signaler.

#### Scenario: DLG-05-S1 — demande de flux refusée
- **WHEN** une demande de flux est refusée pour son jeton, son droit, son usage, sa borne, son contexte, son quota ou la file
- **THEN** la réponse porte le statut et le code qu'aurait la même demande sans flux
- **AND** aucun fragment n'est envoyé

#### Scenario: DLG-05-S2 — panne avant le premier fragment
- **GIVEN** une demande de flux qui a obtenu sa place
- **WHEN** le moteur est indisponible, rend une réponse illisible, arrête la sortie à la longueur ou dépasse l'échéance avant tout fragment
- **THEN** la réponse porte le statut 503, 502 ou 504 et le code qu'aurait la même demande sans flux
- **AND** aucun événement n'est envoyé et la place d'admission est rendue

### Requirement: DLG-06 — Flux réservé au texte
Le service SHALL refuser une demande de flux qui porte un `responseSchema`.

#### Scenario: DLG-06-S1 — flux avec schéma
- **WHEN** une demande de flux porte un `responseSchema`
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: DLG-06-S2 — schéma sans flux
- **WHEN** la même demande est envoyée sans demander de flux
- **THEN** la réponse est 200 avec un objet conforme dans `output`

### Requirement: DLG-07 — Flux borné et interruptible
Le service SHALL terminer un flux à l'échéance totale de la demande et rendre la place d'admission dès que le client part, ou à la fin du chargement de modèle que sa demande a déclenché (CHM-02).

#### Scenario: DLG-07-S1 — échéance pendant le flux
- **GIVEN** un moteur simulé qui rend des fragments au-delà de l'échéance
- **WHEN** l'échéance totale tombe
- **THEN** l'événement final porte le code `TIMEOUT` et la place est rendue

#### Scenario: DLG-07-S2 — départ du client
- **WHEN** le client ferme la connexion pendant le flux
- **THEN** la place est rendue sans attendre la fin de la génération
- **AND** le journal porte l'issue `CANCELLED`

#### Scenario: DLG-07-S3 — départ pendant un chargement
- **WHEN** le client part pendant que le modèle de sa demande se charge
- **THEN** la place est rendue à la fin du chargement (CHM-02), sans inférence

### Requirement: DLG-08 — Conversation et fragments hors des traces
Le service SHALL exclure les messages, les fragments et la consigne de ses journaux et de ses événements d'erreur.

#### Scenario: DLG-08-S1 — flux servi
- **GIVEN** une conversation et une sortie simulée qui contiennent chacune un marqueur synthétique
- **WHEN** le flux est servi
- **THEN** le journal porte l'application, l'usage, l'issue, la durée et le nombre de fragments
- **AND** aucun marqueur n'apparaît dans le journal

#### Scenario: DLG-08-S2 — flux en erreur
- **GIVEN** les mêmes marqueurs
- **WHEN** le flux se termine par une erreur
- **THEN** l'événement final ne contient aucun marqueur

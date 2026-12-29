# prompt-strategy Specification

## Purpose

Garantit que chaque appel au moteur porte une seule instruction système, celle du propriétaire déclaré : le profil publié par Watchtower, ou l'opération de HEIMDALL. Documentation durable : docs/architecture/arc42/08-concepts-transverses.md

## Requirements

### Requirement: PRS-01 — Stratégie déclarée obligatoire
Le service SHALL refuser au chargement un manifeste de profil dont `prompt_strategy` est absent ou ne vaut ni `EMBEDDED` ni `INJECTED`, ou qui dépasse 64 Kio ou 20 niveaux, ou qui porte une ancre ou un alias, et SHALL NOT appeler ce profil.

#### Scenario: PRS-01-S1 — stratégie absente
- **GIVEN** un manifeste synthétique sans `prompt_strategy`
- **WHEN** le service charge les profils
- **THEN** le profil est refusé au chargement, avec le motif interne `MANIFEST_INVALID`, absent du contrat HTTP
- **AND** aucune demande ne l'atteint

#### Scenario: PRS-01-S2 — valeur inconnue
- **WHEN** `prompt_strategy` vaut `BOTH`
- **THEN** le profil est refusé avec le motif `MANIFEST_INVALID`

#### Scenario: PRS-01-S3 — fichier à la borne
- **WHEN** un manifeste valide compte exactement 64 Kio, ou 20 niveaux
- **THEN** le profil est chargé

#### Scenario: PRS-01-S4 — fichier hors bornes
- **WHEN** un manifeste dépasse 64 Kio ou 20 niveaux, ou porte une ancre ou un alias
- **THEN** le profil est refusé avec le motif `MANIFEST_INVALID`, sans aucune valeur du fichier dans le message

### Requirement: PRS-02 — Aucune instruction pour un profil EMBEDDED
Pour un profil `EMBEDDED`, le service MUST envoyer au moteur une demande sans message de rôle `system` et sans champ `system` ni `template`, et SHALL se déclarer non prêt si le runtime ne porte aucune instruction.

#### Scenario: PRS-02-S1 — corps envoyé
- **GIVEN** un profil `EMBEDDED` et un faux moteur qui enregistre le corps reçu
- **WHEN** une demande autorisée l'appelle
- **THEN** le corps ne contient que des messages de rôle `user`
- **AND** il ne contient ni `system` ni `template`

#### Scenario: PRS-02-S2 — runtime sans instruction intégrée
- **GIVEN** un profil `EMBEDDED` et un faux moteur qui ne déclare aucune instruction pour le modèle
- **WHEN** le service vérifie sa disponibilité
- **THEN** `GET /health/ready` répond 503
- **AND** une demande est refusée avec le code `UNAVAILABLE`, sans inférence

### Requirement: PRS-03 — Une seule instruction pour INJECTED
Pour un profil `INJECTED` ou un modèle de base, le service SHALL envoyer sa propre instruction comme unique message `system`, et SHALL se déclarer non prêt si le runtime porte déjà une instruction système.

#### Scenario: PRS-03-S1 — instruction unique
- **GIVEN** un modèle de base sans instruction intégrée
- **WHEN** une demande autorisée l'appelle
- **THEN** le corps contient exactement un message `system`, égal à l'instruction configurée

#### Scenario: PRS-03-S2 — runtime avec instruction intégrée
- **GIVEN** un faux moteur qui déclare une instruction système pour le modèle
- **WHEN** le service vérifie sa disponibilité
- **THEN** `GET /health/ready` répond 503
- **AND** une demande est refusée avec le code `UNAVAILABLE`, sans inférence

### Requirement: PRS-04 — Cumul refusé au démarrage
Le service SHALL refuser de démarrer quand une opération associe une instruction configurée à un profil `EMBEDDED`.

#### Scenario: PRS-04-S1 — configuration contradictoire
- **WHEN** l'opération de résumé désigne un profil `EMBEDDED` et une instruction
- **THEN** le démarrage échoue avec un message qui nomme l'opération et le profil, sans le texte de l'instruction

### Requirement: PRS-05 — Stratégie tracée sans contenu
Le service SHALL inscrire dans le journal de chaque demande l'identifiant et la version du profil ou du modèle, et la stratégie appliquée, sans texte d'instruction ni de demande.

#### Scenario: PRS-05-S1 — ligne de journal
- **WHEN** une demande aboutit
- **THEN** sa ligne de journal porte la stratégie et la version du profil
- **AND** elle ne contient aucun extrait de l'instruction ni du texte

### Requirement: PRS-06 — Résumé actuel inchangé
L'opération de résumé SHALL appliquer la stratégie `INJECTED` sur le modèle de base configuré et SHALL envoyer au moteur un corps identique à celui de M1.

#### Scenario: T01 — résumé nominal
- **GIVEN** la configuration de M1 et un faux moteur qui enregistre le corps reçu
- **WHEN** un client autorisé demande un résumé
- **THEN** la réponse est 200
- **AND** le corps envoyé au moteur est identique, champ pour champ, à la référence enregistrée avant le changement ; l'ordre des clés JSON n'est pas significatif

### Requirement: PRS-07 — Paramètres d'un profil EMBEDDED respectés
Pour un profil `EMBEDDED`, le service MUST n'envoyer aucune option de génération, et SHALL refuser par 422 une demande dont la borne d'entrée, établie selon PRS-08, et la sortie réservée dépassent `num_ctx` ou `num_predict` lus dans le manifeste, sauf le cas de PRS-09.

#### Scenario: PRS-07-S1 — aucune option envoyée
- **GIVEN** un profil `EMBEDDED` et un faux moteur qui enregistre le corps reçu
- **WHEN** une demande autorisée l'appelle
- **THEN** le corps ne contient pas de champ `options`

#### Scenario: PRS-07-S2 — demande trop longue pour le profil
- **GIVEN** un manifeste synthétique qui déclare un `num_ctx` réduit
- **WHEN** une demande dont la borne dépasse ce contexte est soumise
- **THEN** la réponse est 422 avec le code `CONTEXT_LIMIT`
- **AND** aucune inférence n'a lieu

### Requirement: PRS-08 — Instruction comptée par le moteur
Pour un profil `EMBEDDED`, la borne d'entrée SHALL compter l'instruction par le nombre de jetons que le moteur rapporte pour le runtime qualifié, une fois mesuré, et par un jeton par octet UTF-8 avant cette mesure. Elle MUST compter le texte de la demande par un jeton par octet.

#### Scenario: PRS-08-S1 — instruction longue acceptée après mesure
- **GIVEN** un profil dont l'instruction dépasse le contexte en octets, et un compte mesuré qui laisse exactement la place de la demande
- **WHEN** une demande autorisée l'appelle
- **THEN** la réponse est 200

#### Scenario: PRS-08-S2 — un octet de trop après mesure
- **GIVEN** le même profil et le même compte mesuré
- **WHEN** la demande porte un octet de plus
- **THEN** la réponse est 422 avec le code `CONTEXT_LIMIT`
- **AND** aucune inférence n'a lieu

#### Scenario: PRS-08-S3 — mesure sans option ni contenu
- **GIVEN** un faux moteur qui enregistre les corps reçus
- **WHEN** le service mesure l'instruction d'un profil
- **THEN** le corps ne porte ni message `system`, ni option, ni texte d'une application
- **AND** le journal ne contient aucun extrait de l'instruction

#### Scenario: PRS-08-S4 — runtime remplacé pendant la mesure
- **GIVEN** un runtime dont le condensé change entre le début et la fin de la mesure
- **WHEN** la mesure se termine
- **THEN** le compte obtenu n'est pas retenu

#### Scenario: PRS-08-S5 — instruction plus longue que le contexte
- **GIVEN** un moteur qui refuse une demande trop longue quand elle interdit la troncature
- **WHEN** le service mesure une instruction qui dépasse le contexte du runtime
- **THEN** la demande de mesure interdit la troncature
- **AND** aucun compte n'est retenu

### Requirement: PRS-09 — Mesure manquante signalée comme temporaire
Quand l'instruction d'un profil `EMBEDDED` n'est pas mesurée et qu'une demande dépasse le contexte avec l'instruction comptée en octets, mais pas sans elle, le service SHALL répondre 503 `UNAVAILABLE` sans inférence pour cette demande, et SHALL lancer la mesure, sauf si une autre est en cours ou si la dernière du profil a échoué depuis moins d'une période de rafraîchissement.

#### Scenario: PRS-09-S1 — première demande avant la mesure
- **GIVEN** un profil dont l'instruction dépasse le contexte en octets, et aucune mesure
- **WHEN** deux demandes autorisées l'appellent avant la fin de la mesure
- **THEN** les deux réponses sont 503 avec le code `UNAVAILABLE`
- **AND** le moteur reçoit une seule demande de mesure

#### Scenario: PRS-09-S2 — demande trop longue sans l'instruction
- **GIVEN** le même profil, sans mesure
- **WHEN** le texte et la sortie réservée dépassent à eux seuls le contexte
- **THEN** la réponse est 422 avec le code `CONTEXT_LIMIT`
- **AND** aucune mesure n'est lancée

#### Scenario: PRS-09-S3 — mesure sans résultat
- **GIVEN** un moteur qui échoue ou ne rapporte aucun compte de jetons
- **WHEN** la mesure se termine
- **THEN** la place active est rendue et aucun compte n'est retenu
- **AND** une demande du même cas, avant la fin de la période de rafraîchissement, reçoit 503 sans nouvelle mesure

#### Scenario: PRS-09-S4 — instruction courte
- **GIVEN** un profil dont l'instruction comptée en octets laisse la place de la demande
- **WHEN** une demande autorisée l'appelle sans mesure faite
- **THEN** la réponse est 200
- **AND** aucune mesure n'est lancée

#### Scenario: PRS-09-S5 — relance après le délai
- **GIVEN** une mesure échouée, et une période de rafraîchissement écoulée depuis
- **WHEN** une demande du même cas est soumise
- **THEN** la réponse est 503 avec le code `UNAVAILABLE` et une seule mesure est lancée

#### Scenario: PRS-09-S6 — échec d'un autre profil
- **GIVEN** la mesure d'un profil échouée depuis moins d'une période de rafraîchissement
- **WHEN** une demande vise un second profil dont l'instruction n'est pas mesurée
- **THEN** la mesure du second profil est lancée

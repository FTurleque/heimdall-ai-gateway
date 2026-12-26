# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
Quand l'instruction d'un profil `EMBEDDED` n'est pas mesurée et qu'une demande dépasse le contexte avec l'instruction comptée en octets, mais pas sans elle, le service SHALL répondre 503 `UNAVAILABLE` sans inférence pour cette demande, et SHALL lancer la mesure si aucune n'est en cours.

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
- **AND** la demande suivante du même cas reçoit 503 et relance la mesure

#### Scenario: PRS-09-S4 — instruction courte
- **GIVEN** un profil dont l'instruction comptée en octets laisse la place de la demande
- **WHEN** une demande autorisée l'appelle sans mesure faite
- **THEN** la réponse est 200
- **AND** aucune mesure n'est lancée

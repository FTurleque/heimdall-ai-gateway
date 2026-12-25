# Spec Delta

## Purpose

Permet à MINOS d'obtenir ses vecteurs par HEIMDALL, en protégeant son index existant et ses destinations approuvées. Documentation durable : docs/etude/integration.md

## ADDED Requirements

### Requirement: MIN-01 — Index initial protégé
L'intégration MINOS SHALL refuser toute lecture et toute écriture quand la signature reçue diffère de celle de l'index.

#### Scenario: T08 — même dimension, autre digest
- **GIVEN** une copie de l'index et un modèle différent de même dimension
- **WHEN** MINOS indexe un document
- **THEN** l'opération échoue en nommant les deux signatures
- **AND** aucune ligne n'est écrite dans l'index initial

#### Scenario: MIN-01-S1 — signature égale
- **GIVEN** une copie de l'index qui porte la signature reçue
- **WHEN** MINOS indexe un document
- **THEN** ses vecteurs sont écrits dans cette copie

### Requirement: MIN-02 — Signature absente bloquante
L'intégration MINOS SHALL refuser la bascule d'un index dont la signature n'est pas connue.

#### Scenario: MIN-02-S1 — index ancien
- **GIVEN** un index créé avant l'enregistrement des signatures
- **WHEN** le fournisseur HEIMDALL est activé
- **THEN** la bascule est refusée et demande une qualification sur copie

### Requirement: MIN-03 — Destination approuvée
L'intégration MINOS MUST n'envoyer du code qu'à une destination approuvée, sans suivre de redirection ni utiliser de proxy.

#### Scenario: MIN-03-S1 — destination inconnue
- **WHEN** la configuration désigne un hôte non approuvé
- **THEN** MINOS refuse de démarrer ce fournisseur
- **AND** aucun extrait de code n'est envoyé à cet hôte

#### Scenario: MIN-03-S2 — redirection
- **GIVEN** une destination approuvée qui répond par une redirection
- **WHEN** MINOS demande des vecteurs
- **THEN** la demande échoue explicitement
- **AND** l'hôte de redirection ne reçoit rien

### Requirement: MIN-04 — Retour au fournisseur initial
L'intégration MINOS SHALL permettre de rétablir le fournisseur et l'index initiaux par configuration seule.

#### Scenario: T10 — restauration
- **GIVEN** MINOS branché sur HEIMDALL et un index initial conservé
- **WHEN** la configuration antérieure est rétablie et HEIMDALL est arrêté
- **THEN** les requêtes de référence rendent les mêmes résultats qu'avant la bascule
- **AND** aucune demande n'est envoyée deux fois

### Requirement: MIN-05 — Indexation par lots bornés
L'intégration MINOS SHALL envoyer ses textes à HEIMDALL par lots de 32 textes et de 262 144 octets au plus, et vérifier le nombre, l'ordre, la dimension et la finitude des vecteurs reçus.

#### Scenario: MIN-05-S1 — passe de plusieurs lots
- **GIVEN** un dépôt synthétique de 100 documents
- **WHEN** MINOS l'indexe par HEIMDALL
- **THEN** la passerelle reçoit quatre lots, dont aucun ne dépasse 32 textes ni 262 144 octets
- **AND** chaque document reçoit le vecteur de son propre texte

#### Scenario: MIN-05-S2 — réponse incomplète
- **GIVEN** une réponse qui contient un vecteur de moins que de textes
- **WHEN** MINOS traite le lot
- **THEN** la passe échoue explicitement, sans écrire aucun vecteur du lot

### Requirement: MIN-06 — Recherche sans passerelle
L'intégration MINOS SHALL rendre des résultats lexicaux, avec une limite déclarée, quand HEIMDALL est arrêté ou refuse la demande de vecteur d'une requête.

#### Scenario: T05 — passerelle arrêtée
- **GIVEN** un index prêt et HEIMDALL arrêté
- **WHEN** une recherche hybride est demandée
- **THEN** MINOS rend les résultats lexicaux et déclare le signal sémantique indisponible
- **AND** aucune demande n'est émise deux fois

### Requirement: MIN-07 — Refus de la passerelle sans perte
L'intégration MINOS SHALL arrêter une passe d'indexation refusée par 429 ou 503 par un diagnostic qui nomme le code reçu, en conservant l'index précédent.

#### Scenario: MIN-07-S1 — quota épuisé en cours de passe
- **GIVEN** une passe d'indexation en cours et une passerelle qui répond 429 `QUOTA_EXHAUSTED`
- **WHEN** MINOS reçoit ce refus
- **THEN** la passe s'arrête avec un diagnostic qui nomme `QUOTA_EXHAUSTED`
- **AND** l'index précédent reste lisible et inchangé

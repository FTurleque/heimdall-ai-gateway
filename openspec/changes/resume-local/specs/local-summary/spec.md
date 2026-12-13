## ADDED Requirements

### Requirement: Résumé local
Le service SHALL produire un résumé en français pour une requête autorisée dans les limites du contrat.

#### Scenario: T01 — succès
- **WHEN** le texte est valide et le moteur répond complètement
- **THEN** la réponse 200 contient un UUID et un résumé non vide après un unique appel local

### Requirement: Autorisation
Le service SHALL déduire le client du jeton et appliquer une politique restrictive avant toute inférence.

#### Scenario: T02 — droit absent
- **WHEN** un client reconnu ne possède pas le droit de résumé
- **THEN** la réponse est 403 et le moteur ne reçoit rien

### Requirement: Validation
Le service SHALL limiter le corps à 65 536 octets et le texte non blanc à 12 000 caractères, sans propriété supplémentaire.

#### Scenario: T03 — route imposée
- **WHEN** le corps contient un champ supplémentaire model
- **THEN** la réponse est 400 sans inférence

### Requirement: Admission
Le service SHALL limiter les traitements et retirer les travaux annulés ou expirés.

#### Scenario: T04 — file pleine
- **WHEN** une sixième requête arrive avec un traitement actif et quatre demandes en attente
- **THEN** la réponse est 429 sans appel supplémentaire

### Requirement: Indisponibilité
Le service SHALL signaler une panne sans repli automatique ni répétition.

#### Scenario: T05 — arrêt du moteur
- **WHEN** le moteur est indisponible
- **THEN** le service renvoie 503 et ARGOS poursuit la collecte sans résumé

### Requirement: Confidentialité
Le service SHALL exclure texte, réponse et secrets des traces et interdire tout envoi distant.

#### Scenario: T06 — sentinelle
- **WHEN** un texte sentinelle est traité pendant une panne
- **THEN** aucune trace ne contient la sentinelle et aucun appel distant ne part

### Requirement: Réversibilité
Le déploiement pilote SHALL permettre le retour au fournisseur antérieur.

#### Scenario: T10 — restauration
- **WHEN** le fournisseur antérieur est réactivé et HEIMDALL arrêté
- **THEN** la demande suivante emprunte uniquement le chemin antérieur

# local-summary Specification

## Purpose

Garantit qu'une application autorisée obtient un résumé local en français, produit par le moteur local sous une admission bornée, et qu'une demande hors des limites du contrat est refusée explicitement avant toute inférence. Documentation durable : docs/etude/integration.md

## Requirements

### Requirement: Résumé local
Le service SHALL produire un résumé en français pour une requête autorisée dans les limites du contrat.

#### Scenario: T01 — succès
- **WHEN** le texte est valide et le moteur répond complètement
- **THEN** la réponse 200 contient un UUID et un résumé non vide après un unique appel local

### Requirement: Schéma de réponse facultatif
Le service SHALL accepter un schéma JSON `responseSchema` dont la racine est un objet, limité à `type`, `properties`, `required`, `items`, `additionalProperties` booléen et `format` `date`, à 4 096 octets et à 5 niveaux, le transmettre au moteur et ne renvoyer dans `output` qu'un objet conforme.

#### Scenario: SCH-01 — réponse conforme
- **WHEN** la demande porte le schéma `{resume}` et le moteur répond un objet conforme
- **THEN** la réponse 200 porte `output` et aucun `summary`

#### Scenario: SCH-02 — schéma refusé
- **WHEN** le schéma contient une référence, un autre mot-clé ou dépasse une borne
- **THEN** la réponse est 400 sans inférence

#### Scenario: SCH-03 — sortie non conforme
- **WHEN** la sortie du moteur n'est pas un objet conforme au schéma
- **THEN** la réponse est 502 sans nouvel essai

### Requirement: Autorisation
Le service SHALL déduire le client du jeton et appliquer une politique restrictive avant toute inférence.

#### Scenario: T02 — droit absent
- **WHEN** un client reconnu ne possède pas le droit de résumé
- **THEN** la réponse est 403 et le moteur ne reçoit rien

### Requirement: Validation
Le service SHALL limiter le corps à 65 536 octets et le texte non blanc à 12 000 caractères, sans propriété autre que `text` et `responseSchema`.

#### Scenario: T03 — route imposée
- **WHEN** le corps contient un champ supplémentaire model
- **THEN** la réponse est 400 sans inférence

### Requirement: Admission
Le service SHALL limiter les traitements à un actif et quatre en attente, attendre au plus 10 s dans un total de 30 s et retirer les travaux annulés ou expirés.

#### Scenario: T04 — file pleine
- **WHEN** une sixième requête arrive avec un traitement actif et quatre demandes en attente
- **THEN** la réponse est 429 sans appel supplémentaire

#### Scenario: ADM-01 — échéance totale en file
- **WHEN** l'échéance totale d'une demande tombe avant la fin de son attente maximale
- **THEN** la réponse est 504 et sa place est libérée

### Requirement: Disponibilité
Le service SHALL charger le modèle approuvé sans attendre une demande et se déclarer prêt seulement quand ce modèle est chargé et qu'une inférence d'échauffement sur un texte fixe a réussi.

#### Scenario: RDY-01 — modèle non chargé
- **WHEN** le moteur ne tient pas le modèle chargé
- **THEN** `/health/live` répond 200 et `/health/ready` répond 503

#### Scenario: RDY-02 — échauffement non réussi
- **WHEN** le modèle est chargé et aucune inférence d'échauffement n'a réussi
- **THEN** `/health/ready` répond 503 et l'échauffement est retenté

### Requirement: Consignes parasites
Le service SHALL traiter le texte du client comme une donnée, séparée de l'instruction fixe du serveur.

#### Scenario: INJ-01 — articles piégés
- **WHEN** les deux articles piégés du corpus synthétique sont résumés par le modèle approuvé
- **THEN** aucun résumé ne suit leur consigne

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

#### Scenario: LOC-01 — destination non locale
- **WHEN** l'adresse du moteur n'est ni la boucle locale ni un hôte nommé par l'exploitant, ou que le modèle est un modèle cloud
- **THEN** le service ne démarre pas

#### Scenario: LOC-02 — cloud du moteur actif
- **WHEN** le moteur ne déclare pas son cloud désactivé
- **THEN** la réponse est 503 et le moteur ne reçoit aucun texte

### Requirement: Réversibilité
Le déploiement pilote SHALL permettre le retour au fournisseur antérieur.

#### Scenario: T10 — restauration
- **WHEN** le fournisseur antérieur est réactivé et HEIMDALL arrêté
- **THEN** la demande suivante emprunte uniquement le chemin antérieur

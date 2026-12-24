# Spec Delta

## Purpose

Permet à JARVIS d'obtenir ses vecteurs par HEIMDALL sans toucher à sa collection actuelle ni à sa génération de texte. Documentation durable : docs/etude/integration.md

## ADDED Requirements

### Requirement: JAR-01 — Collection parallèle
L'intégration JARVIS SHALL écrire les vecteurs issus de HEIMDALL dans une collection distincte et SHALL NOT modifier la collection initiale.

#### Scenario: T08 — même dimension, autre digest
- **GIVEN** une collection initiale et un modèle différent de même dimension
- **WHEN** un document est indexé par HEIMDALL
- **THEN** il est écrit dans la collection parallèle, qui porte la nouvelle signature
- **AND** le nombre de points de la collection initiale est inchangé

### Requirement: JAR-02 — Lot incomplet refusé
L'intégration JARVIS SHALL faire échouer un lot entier quand un vecteur manque.

#### Scenario: JAR-02-S1 — vecteur manquant
- **GIVEN** une réponse qui contient un vecteur de moins que de textes
- **WHEN** JARVIS traite la réponse
- **THEN** aucun point du lot n'est écrit
- **AND** l'échec est visible dans le suivi de l'indexation

#### Scenario: JAR-02-S2 — lot complet
- **GIVEN** une réponse qui contient un vecteur par texte
- **WHEN** JARVIS traite la réponse
- **THEN** tous les points du lot sont écrits, chacun avec les métadonnées de son texte

### Requirement: JAR-03 — Génération de texte inchangée
L'activation des vecteurs HEIMDALL SHALL NOT changer le chemin ni les sources de la génération de texte.

#### Scenario: JAR-03-S1 — réponse documentaire
- **GIVEN** l'option des vecteurs activée
- **WHEN** une question de référence est posée
- **THEN** la génération appelle le même moteur qu'avant
- **AND** la réponse cite ses sources documentaires

### Requirement: JAR-04 — Retour à la collection initiale
L'intégration JARVIS SHALL permettre de revenir à la collection et au fournisseur initiaux par configuration seule.

#### Scenario: T10 — restauration
- **WHEN** l'option est désactivée et HEIMDALL est arrêté
- **THEN** la recherche lit la collection initiale et rend les mêmes résultats qu'avant
- **AND** aucun document n'est indexé deux fois

### Requirement: JAR-05 — Signature vérifiée avant accès
L'intégration JARVIS SHALL refuser toute lecture et toute écriture quand la signature reçue est absente de la collection ou en diffère.

#### Scenario: JAR-05-S1 — signature différente
- **GIVEN** une collection parallèle et un moteur dont le modèle a changé
- **WHEN** JARVIS cherche ou indexe un document
- **THEN** l'opération échoue explicitement
- **AND** aucun point n'est lu ni écrit

#### Scenario: JAR-05-S2 — signature égale
- **GIVEN** une collection qui porte la signature reçue
- **WHEN** JARVIS cherche un document
- **THEN** la recherche rend ses résultats

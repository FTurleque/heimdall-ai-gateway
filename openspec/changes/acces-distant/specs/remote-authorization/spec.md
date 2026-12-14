# Spec Delta

## Purpose

Permet au propriétaire de décider quelles données peuvent quitter le poste, et garantit que rien ne part sans cette décision. Documentation durable : docs/architecture/arc42/08-concepts-transverses.md

## ADDED Requirements

### Requirement: DST-01 — Autorisation positive complète
Le service MUST refuser un envoi distant sauf si une règle autorise ensemble l'application, la tâche, la catégorie de données et le fournisseur.

#### Scenario: DST-01-S1 — règle incomplète
- **GIVEN** une règle qui autorise l'application et la tâche, sans catégorie de données
- **WHEN** une demande dont la route est distante arrive
- **THEN** la réponse est 403
- **AND** le fournisseur simulé ne reçoit rien

#### Scenario: DST-01-S2 — règle complète
- **GIVEN** une règle qui nomme les quatre éléments et un budget disponible
- **WHEN** la même demande arrive
- **THEN** le fournisseur simulé reçoit exactement un appel

### Requirement: DST-02 — Politique absente
Le service MUST refuser tout envoi distant quand la politique est absente ou illisible.

#### Scenario: T06 — sentinelle et politique manquante
- **GIVEN** un texte sentinelle et aucune politique lisible
- **WHEN** une demande est traitée alors que le moteur local est arrêté
- **THEN** la demande est refusée sans connexion externe
- **AND** la sentinelle n'apparaît dans aucun journal, compteur ou erreur

### Requirement: DST-03 — Aucun repli distant
Le service SHALL NOT envoyer à un fournisseur distant une demande dont la route est locale, quelle que soit la panne.

#### Scenario: DST-03-S1 — panne locale avec distant autorisé
- **GIVEN** une application autorisée à utiliser un fournisseur distant pour une autre tâche
- **WHEN** le moteur local tombe pendant une demande de route locale
- **THEN** la réponse est 503
- **AND** aucun appel distant n'est émis

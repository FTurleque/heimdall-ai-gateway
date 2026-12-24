# Spec Delta

## Purpose

Garantit au propriétaire qu'aucune application ne dépense plus que son budget, même avec des demandes simultanées ou des réponses perdues. Documentation durable : docs/architecture/arc42/08-concepts-transverses.md

## ADDED Requirements

### Requirement: BUD-01 — Réservation avant envoi
Le service SHALL réserver le coût maximal d'une demande avant de l'envoyer, et la refuser si le budget restant ne suffit pas.

#### Scenario: T09 — dernière unité de budget
- **GIVEN** un budget qui ne couvre plus qu'une demande
- **WHEN** deux demandes arrivent en même temps
- **THEN** une seule est réservée et envoyée
- **AND** l'autre est refusée sans appel au fournisseur

#### Scenario: BUD-01-S1 — budget exactement suffisant
- **GIVEN** un budget restant égal au coût maximal d'une demande
- **WHEN** cette demande arrive seule
- **THEN** elle est réservée et envoyée une fois

#### Scenario: BUD-01-S2 — registre indisponible
- **WHEN** le registre ne peut pas enregistrer la réservation
- **THEN** la demande distante est refusée sans appel au fournisseur
- **AND** une demande de route locale est servie

### Requirement: BUD-02 — Régularisation unique
Le service SHALL remplacer une réservation par le coût réel une seule fois, même si le résultat est livré plusieurs fois.

#### Scenario: BUD-02-S1 — livraison répétée
- **GIVEN** une demande réservée et envoyée
- **WHEN** son résultat est traité deux fois
- **THEN** le budget est débité une seule fois du coût réel

### Requirement: BUD-03 — Issue inconnue conservée
Le service SHALL garder la réservation d'une demande dont l'issue est inconnue et SHALL NOT la rejouer.

#### Scenario: BUD-03-S1 — réponse perdue
- **GIVEN** une demande envoyée dont la réponse n'arrive jamais
- **WHEN** l'échéance passe
- **THEN** la réservation reste comptée et marquée à rapprocher
- **AND** aucun second appel n'est émis

#### Scenario: BUD-03-S2 — échec certain avant envoi
- **GIVEN** une demande réservée dont la connexion au fournisseur est refusée
- **WHEN** l'échec est constaté
- **THEN** la réservation est libérée et le budget disponible est rétabli

### Requirement: BUD-04 — Budget conservé au redémarrage
Le service SHALL retrouver après un redémarrage les budgets et les réservations en cours.

#### Scenario: BUD-04-S1 — arrêt brutal
- **GIVEN** une réservation en cours
- **WHEN** le service est arrêté brutalement puis relancé
- **THEN** la réservation est toujours comptée

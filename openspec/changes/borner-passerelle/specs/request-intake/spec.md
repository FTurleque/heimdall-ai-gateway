# Spec Delta

## Purpose

Borne ce qu'un processus local, reconnu ou non, peut faire lire et retenir à la passerelle avant que l'admission ne s'applique. Documentation durable : docs/architecture/arc42/08-concepts-transverses.md

## ADDED Requirements

### Requirement: ENT-01 — Corps annoncé trop grand refusé avant autorisation
Le service SHALL refuser par 413 toute demande qui annonce un corps de plus de 262 144 octets, sans lire son jeton ni conserver son corps.

#### Scenario: ENT-01-S1 — corps trop grand sans jeton
- **WHEN** une demande sans jeton annonce 262 145 octets
- **THEN** la réponse est 413 avec le code `TOO_LARGE` et un identifiant de demande
- **AND** aucune place d'admission n'est prise et le moteur ne reçoit aucun appel

#### Scenario: ENT-01-S2 — borne exacte
- **GIVEN** une application autorisée pour les vecteurs
- **WHEN** elle envoie un lot valide de 262 144 octets
- **THEN** la demande n'est pas refusée pour sa taille

### Requirement: ENT-02 — Lecture bornée dans le temps
Le service SHALL fermer une connexion dont la demande n'est pas entièrement reçue dans le délai de lecture configuré.

#### Scenario: ENT-02-S1 — corps interrompu
- **GIVEN** un client qui annonce un corps, en envoie un octet et s'arrête
- **WHEN** le délai de lecture expire
- **THEN** la connexion est fermée
- **AND** aucune place d'admission n'a été prise et le moteur n'a reçu aucun appel

#### Scenario: ENT-02-S2 — autre client pendant une lecture lente
- **GIVEN** une connexion lente encore ouverte
- **WHEN** une application autorisée envoie une demande valide
- **THEN** sa réponse est 200

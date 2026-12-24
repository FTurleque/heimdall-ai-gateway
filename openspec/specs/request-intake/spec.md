# request-intake Specification

## Purpose

Borne ce qu'un processus local, reconnu ou non, peut faire lire et retenir à la passerelle avant que l'admission ne s'applique. Documentation durable : docs/architecture/arc42/08-concepts-transverses.md

## Requirements

### Requirement: ENT-01 — Corps annoncé trop grand refusé avant autorisation
Le service SHALL refuser par 413 toute demande qui annonce un corps de plus de 262 144 octets, sans lire son jeton ni conserver son corps, et SHALL fermer la connexion quand le client envoie plus de 4 Mio du corps refusé.

#### Scenario: ENT-01-S1 — corps trop grand sans jeton
- **WHEN** une demande sans jeton annonce 262 145 octets
- **THEN** la réponse est 413 avec le code `TOO_LARGE` et un identifiant de demande
- **AND** aucune place d'admission n'est prise et le moteur ne reçoit aucun appel

#### Scenario: ENT-01-S2 — borne exacte
- **GIVEN** une application autorisée pour les vecteurs
- **WHEN** elle envoie un lot valide de 262 144 octets
- **THEN** la demande n'est pas refusée pour sa taille

#### Scenario: ENT-01-S3 — corps refusé qui continue
- **GIVEN** une demande sans jeton qui annonce 100 000 000 000 octets
- **WHEN** le client envoie son corps malgré le 413
- **THEN** la connexion est fermée après 4 Mio lus, avant le délai de lecture
- **AND** une ligne de journal donne la raison, sans rien de ce que le client a envoyé

### Requirement: ENT-02 — Lecture bornée dans le temps
Le service SHALL fermer une connexion dont la demande n'est pas entièrement reçue dans le délai de lecture configuré, et SHALL refuser de démarrer quand l'échéance totale d'une demande atteint le délai d'inactivité d'une connexion.

#### Scenario: ENT-02-S1 — corps interrompu
- **GIVEN** un client qui annonce un corps, en envoie un octet et s'arrête
- **WHEN** le délai de lecture expire
- **THEN** la connexion est fermée
- **AND** aucune place d'admission n'a été prise et le moteur n'a reçu aucun appel
- **AND** une ligne de journal donne la raison, sans rien de ce que le client a envoyé

#### Scenario: ENT-02-S2 — autre client pendant une lecture lente
- **GIVEN** une connexion lente encore ouverte
- **WHEN** une application autorisée envoie une demande valide
- **THEN** sa réponse est 200

#### Scenario: ENT-02-S3 — délais incohérents
- **GIVEN** une échéance totale égale au délai d'inactivité
- **WHEN** la passerelle démarre
- **THEN** elle s'arrête avec un message qui nomme les deux réglages

#### Scenario: ENT-02-S4 — corps envoyé octet par octet
- **GIVEN** un client jamais silencieux aussi longtemps que le délai de lecture
- **WHEN** son corps reste incomplet à l'expiration de ce délai, compté depuis les en-têtes
- **THEN** la connexion est fermée, sans place d'admission prise ni appel au moteur

#### Scenario: ENT-02-S5 — inférence plus longue que la lecture
- **GIVEN** une demande reçue en entier dans le délai de lecture
- **WHEN** l'inférence dure plus longtemps que ce délai
- **THEN** la connexion reste ouverte et la réponse est 200

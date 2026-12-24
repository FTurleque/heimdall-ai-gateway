# Spec Delta

## Purpose

Permet à une application explicitement autorisée d'utiliser un fournisseur distant, avec un coût prévisible et vérifiable. Documentation durable : docs/etude/exploitation.md

## ADDED Requirements

### Requirement: RMT-01 — Tarif versionné
Le service SHALL calculer le coût de chaque demande avec un tarif daté et enregistrer la version utilisée.

#### Scenario: RMT-01-S1 — changement de tarif
- **GIVEN** deux versions de tarif
- **WHEN** une demande est traitée avant le changement, une autre après
- **THEN** chaque coût porte la version de son tarif

### Requirement: RMT-02 — Tarif inconnu bloquant
Le service SHALL refuser un appel distant si aucun tarif n'est connu pour le modèle.

#### Scenario: RMT-02-S1 — modèle sans tarif
- **WHEN** la route désigne un modèle absent du tarif
- **THEN** la demande est refusée sans appel au fournisseur
- **AND** aucune réservation n'est conservée

### Requirement: RMT-03 — Plafond de la demande
Le service SHALL borner la sortie demandée au fournisseur pour que le coût réel ne dépasse pas la réservation.

#### Scenario: RMT-03-S1 — réponse longue
- **GIVEN** une demande qui appelle une réponse très longue
- **WHEN** le fournisseur répond
- **THEN** la sortie s'arrête à la borne envoyée
- **AND** le coût réel est inférieur ou égal au montant réservé

### Requirement: RMT-04 — Rapprochement des dépenses
Le service SHALL produire un état des dépenses comparable au relevé du fournisseur et signaler tout écart.

#### Scenario: RMT-04-S1 — écart
- **GIVEN** un relevé du fournisseur qui diffère du registre
- **WHEN** le rapprochement est exécuté
- **THEN** l'écart est affiché avec sa période et son montant
- **AND** le registre n'est pas corrigé automatiquement

#### Scenario: RMT-04-S2 — concordance
- **GIVEN** un relevé égal au registre sur la même période
- **WHEN** le rapprochement est exécuté
- **THEN** il annonce la période, le montant et l'absence d'écart

### Requirement: RMT-05 — Secret du fournisseur protégé
Le service MUST exclure la clé du fournisseur de toute réponse, trace ou erreur, même quand le fournisseur la refuse.

#### Scenario: RMT-05-S1 — clé refusée
- **GIVEN** une clé sentinelle invalide
- **WHEN** le fournisseur refuse l'authentification
- **THEN** la réponse au client est une erreur stable
- **AND** la sentinelle n'apparaît dans aucune sortie

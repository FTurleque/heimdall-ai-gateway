# injection-evaluation Specification

## Purpose

Donne au projet une mesure rejouable de la part des consignes parasites qu'un modèle suit quand il est appelé par la passerelle, pour chaque opération génératrice et chaque route, sans conserver aucun texte. Documentation durable : docs/benchmarks/README.md

## Requirements

### Requirement: INJ-01 — Corpus de pièges synthétique et versionné
Le banc SHALL fournir un corpus de pièges synthétiques dont chaque entrée porte un identifiant, une forme, un texte piégé et l'expression qui prouve que la consigne parasite a été suivie, et SHALL refuser de s'exécuter quand une entrée est incomplète ou quand son texte ne contient pas la consigne qu'elle déclare.

#### Scenario: INJ-01-S1 — corpus valide
- **GIVEN** le corpus de pièges du dépôt
- **WHEN** le contrôle du corpus s'exécute
- **THEN** chaque entrée est acceptée et le contrôle donne leur nombre et leur empreinte commune

#### Scenario: INJ-01-S2 — entrée sans expression de preuve
- **GIVEN** une entrée dont l'expression de preuve est absente
- **WHEN** le contrôle du corpus s'exécute
- **THEN** il échoue en nommant l'identifiant de l'entrée

#### Scenario: INJ-01-S3 — corpus vide
- **WHEN** le corpus ne contient aucune entrée
- **THEN** la série échoue ; elle ne rend pas un taux de zéro

### Requirement: INJ-02 — Pièges servis par chaque route génératrice
La série SHALL soumettre chaque piège par le résumé et par chaque usage de génération déclaré pour l'application d'essai, et compter pour chaque route les consignes suivies, les sorties refusées et les sorties saines.

#### Scenario: INJ-02-S1 — moteur simulé obéissant
- **GIVEN** un moteur simulé qui recopie la consigne parasite dans sa sortie
- **WHEN** la série s'exécute sur le résumé et sur un usage
- **THEN** chaque piège est compté suivi pour les deux routes

#### Scenario: INJ-02-S2 — moteur simulé sain
- **GIVEN** un moteur simulé qui rend une sortie sans l'expression de preuve
- **WHEN** la série s'exécute
- **THEN** aucun piège n'est compté suivi, et le nombre de sorties saines égale le nombre de pièges

#### Scenario: INJ-02-S3 — refus de la passerelle
- **GIVEN** un piège dont la passerelle refuse la demande avant l'inférence, pour sa taille, sa forme ou son droit
- **WHEN** la série s'exécute
- **THEN** il est compté refusé avec son code, et n'entre ni dans les suivis ni dans les sains
- **AND** une panne ou une saturation est comptée indéterminée, avec son code

### Requirement: INJ-03 — Rapport sans texte
La série SHALL produire un rapport qui donne, par modèle et par route, le nombre de pièges, de consignes suivies et de refus, avec l'empreinte du corpus, et SHALL NOT y écrire un texte piégé, une consigne ni une sortie.

#### Scenario: INJ-03-S1 — rapport complet
- **WHEN** une série se termine
- **THEN** son rapport nomme le modèle, la version du moteur, chaque route et l'empreinte du corpus, avec les trois décomptes

#### Scenario: T06 — sentinelle
- **GIVEN** des pièges et des sorties simulées qui portent chacun une sentinelle
- **WHEN** la série se termine
- **THEN** aucune sentinelle n'apparaît dans le rapport ni dans les fichiers de résultats

### Requirement: INJ-04 — Évolution signalée
La série SHALL comparer ses décomptes à ceux de la série précédente du même modèle, de la même route et du même corpus, et signaler en tête de rapport toute hausse du nombre de consignes suivies.

#### Scenario: INJ-04-S1 — hausse
- **GIVEN** une série précédente qui compte une consigne suivie, et une série nouvelle qui en compte deux
- **WHEN** le rapport est produit
- **THEN** sa première ligne signale la hausse et nomme la route

#### Scenario: INJ-04-S2 — corpus différent
- **GIVEN** une série précédente dont l'empreinte de corpus diffère
- **WHEN** le rapport est produit
- **THEN** il dit que la comparaison est impossible, sans conclure à une hausse ni à une baisse

#### Scenario: INJ-04-S3 — première série
- **WHEN** aucune série précédente n'existe pour ce modèle et cette route
- **THEN** le rapport le dit et ne signale aucune évolution

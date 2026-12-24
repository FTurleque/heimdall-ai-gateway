# delegation-evaluation Specification

## Purpose

Permet au propriétaire de décider, sur des mesures, si la délégation de tâches de développement à un modèle local vaut d'être construite. Documentation durable : docs/benchmarks/README.md

## Requirements

### Requirement: DEL-01 — Mêmes missions pour chaque chemin
L'étude SHALL exécuter les mêmes missions synthétiques, avec les mêmes entrées et les mêmes versions relevées, sur chacun des chemins comparés.

#### Scenario: DEL-01-S1 — trois chemins comparables
- **GIVEN** un jeu de missions synthétiques figé par son empreinte
- **WHEN** les chemins A (Claude seul), B (moyens d'économie de Claude Code) et C (délégation à Ollama) sont mesurés
- **THEN** chaque mission porte une mesure ou le statut indéterminé sur les trois chemins

#### Scenario: DEL-01-S2 — mission modifiée
- **WHEN** l'empreinte du jeu de missions diffère de celle de la campagne
- **THEN** la campagne est refusée avant la première mesure

### Requirement: DEL-02 — Seuils fixés avant la mesure
L'étude SHALL consigner les seuils de poursuite, datés et acceptés par le propriétaire, avant la première mesure.

#### Scenario: DEL-02-S1 — seuils absents
- **WHEN** une campagne est lancée sans seuils consignés
- **THEN** elle est refusée

### Requirement: DEL-03 — Qualité jugée contre une référence
L'étude SHALL comparer chaque réponse aux faits attendus de sa mission et SHALL compter à part les affirmations fausses qui changeraient une décision.

#### Scenario: DEL-03-S1 — affirmation inventée
- **GIVEN** une mission dont la référence liste les faits attendus
- **WHEN** une réponse cite un fichier ou un défaut absent des entrées
- **THEN** la mission compte une invention critique, même si les faits attendus sont présents

### Requirement: DEL-04 — Contenu gardé sur le poste
L'adaptateur de mesure MUST n'envoyer les entrées qu'à un moteur en boucle locale qui déclare son cloud désactivé, et MUST NOT lire un fichier hors du répertoire autorisé.

#### Scenario: DEL-04-S1 — moteur non conforme
- **WHEN** le moteur ne déclare pas son cloud désactivé, ou n'est pas en boucle locale
- **THEN** l'adaptateur rend une erreur sans transmettre d'entrée
- **AND** aucune destination de repli n'est appelée

#### Scenario: DEL-04-S2 — fichier hors du répertoire
- **WHEN** une délégation désigne un chemin absolu ou un chemin qui sort du répertoire autorisé
- **THEN** l'adaptateur rend une erreur et le moteur ne reçoit aucune entrée

### Requirement: DEL-05 — Rapport sans contenu
Le rapport SHALL ne porter que des statuts, compteurs, durées, versions et empreintes, sans texte de mission, réponse ni jeton.

#### Scenario: DEL-05-S1 — colonne non restituée
- **GIVEN** un chemin qui ne restitue pas sa consommation
- **WHEN** le rapport est produit
- **THEN** la valeur est indéterminée et n'est jamais remplacée par zéro

### Requirement: DEL-06 — Effet du partage sur ARGOS
L'étude SHALL mesurer la latence et les échecs des résumés servis par la passerelle, sans puis avec des délégations simultanées sur le même moteur.

#### Scenario: DEL-06-S1 — charge mixte
- **GIVEN** un flux synthétique de résumés ARGOS à travers la passerelle
- **WHEN** des délégations du chemin C s'exécutent en même temps
- **THEN** le rapport donne pour les deux charges la latence, les refus et les délais dépassés

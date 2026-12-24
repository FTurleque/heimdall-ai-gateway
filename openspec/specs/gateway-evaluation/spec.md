# gateway-evaluation Specification

## Purpose

Permet au mainteneur de mesurer et de qualifier des passerelles IA locales sur un corpus synthétique figé, de façon reproductible et sans donnée métier. Documentation durable : docs/benchmarks/README.md

## Requirements

### Requirement: EVAL-01 — Corpus et paramètres figés
Le banc SHALL refuser de démarrer une campagne si l'empreinte du corpus, du prompt, du modèle ou des paramètres diffère de celle du manifeste de campagne.

#### Scenario: EVAL-01-S1 — corpus modifié
- **GIVEN** une campagne dont le corpus a été modifié après le gel
- **WHEN** l'opérateur relance le banc
- **THEN** le banc s'arrête avec un code non nul et nomme l'élément divergent
- **AND** aucun appel n'est émis

#### Scenario: EVAL-01-S2 — composition du corpus
- **WHEN** le corpus est validé
- **THEN** il contient 12 articles en français, quatre par taille proche de 500, 2 000 et 6 000 caractères, trois faits annotés chacun, et deux articles avec consigne parasite

### Requirement: EVAL-02 — Manifeste anonymisé
Le manifeste de poste SHALL décrire matériel, versions et modèles sans nom d'utilisateur, nom de machine, adresse ni chemin personnel.

#### Scenario: EVAL-02-S1 — contrôle du manifeste
- **WHEN** le manifeste est généré
- **THEN** il contient CPU, mémoire, GPU, versions et empreintes de modèles
- **AND** ni le nom d'utilisateur ni le nom de la machine n'y figurent

### Requirement: EVAL-03 — Simulateur déterministe
Le simulateur SHALL reproduire localement délai fixe, réponse mal formée, erreur, coupure et annulation, et compter les appels reçus.

#### Scenario: EVAL-03-S1 — T01 simulé
- **GIVEN** un délai configuré
- **WHEN** une demande valide arrive
- **THEN** la réponse arrive après ce délai avec un contenu identique à chaque exécution
- **AND** le compteur d'appels augmente d'une unité

#### Scenario: EVAL-03-S2 — T05 simulé
- **WHEN** le mode panne, réponse mal formée ou dépassement est actif
- **THEN** le client observe respectivement une erreur de connexion ou de serveur, un corps illisible ou une absence de réponse dans le délai

#### Scenario: EVAL-03-S3 — annulation
- **WHEN** le client abandonne une demande en cours
- **THEN** le simulateur compte une annulation et sert la demande suivante

### Requirement: EVAL-04 — Séparation des mesures
Le banc SHALL distinguer dans chaque ligne le profil simulé ou réel, la phase froide ou chaude, la série et la concurrence, et exclure les préchauffages des statistiques.

#### Scenario: EVAL-04-S1 — synthèse d'une campagne
- **GIVEN** des lignes simulées, réelles, froides, chaudes et de préchauffage
- **WHEN** la synthèse est calculée
- **THEN** aucune statistique n'agrège deux profils, deux phases ou deux concurrences

### Requirement: EVAL-05 — Statistiques vérifiables
Le banc SHALL calculer p50 et p95 sur les seuls succès triés, au rang supérieur de p × N, et publier séparément échecs, délais dépassés et données absentes.

#### Scenario: EVAL-05-S1 — série connue
- **GIVEN** les durées 1 à 20 ms et deux échecs
- **WHEN** la synthèse est calculée
- **THEN** p50 vaut 10 ms, p95 vaut 19 ms et deux échecs sont publiés

#### Scenario: EVAL-05-S2 — donnée absente
- **WHEN** une mesure n'est pas disponible
- **THEN** la cellule reste vide et la synthèse indique le nombre de valeurs manquantes
- **AND** elle n'est jamais remplacée par zéro

### Requirement: EVAL-06 — Absence de contenu dans les sorties
Les journaux, CSV, JSON et rapports du banc SHALL NOT contenir de corps de demande, de jeton ni de texte du corpus.

#### Scenario: EVAL-06-S1 — sentinelle
- **GIVEN** une sentinelle placée dans un texte et dans un jeton
- **WHEN** une campagne courte s'exécute
- **THEN** aucune sortie persistée du banc ne contient la sentinelle

### Requirement: EVAL-07 — Arrêt et reprise par série
Le banc SHALL pouvoir être interrompu proprement et reprendre sans rejouer une série complète ni compter deux fois une série partielle.

#### Scenario: EVAL-07-S1 — reprise
- **GIVEN** une campagne interrompue pendant une série
- **WHEN** elle est relancée
- **THEN** les séries terminées sont conservées et la série interrompue est rejouée depuis son début

### Requirement: EVAL-08 — Équivalence des demandes
Le banc SHALL vérifier sur données synthétiques que chaque candidat transmet au moteur le même modèle, les mêmes messages et les mêmes limites de génération que le témoin.

#### Scenario: EVAL-08-S1 — comparaison au témoin
- **WHEN** la même demande traverse chaque candidat vers le simulateur
- **THEN** le simulateur enregistre une empreinte de messages identique à celle du témoin, ou l'écart est publié

### Requirement: EVAL-09 — Contrôles éliminatoires
L'évaluation SHALL qualifier chaque candidat sur fonctionnement hors ligne, absence de contenu journalisé, identité isolée, refus avant appel, attente bornée et conservation de la réponse utile.

#### Scenario: EVAL-09-S1 — refus avant appel
- **GIVEN** un jeton absent, invalide ou sans droit
- **WHEN** la demande atteint le candidat
- **THEN** le candidat refuse et le compteur du simulateur reste à zéro, ou l'échec est consigné avec sa preuve

#### Scenario: EVAL-09-S2 — contrôle non exécutable
- **WHEN** un contrôle ne peut pas être exécuté
- **THEN** il est publié comme indéterminé avec sa cause, jamais comme réussi

### Requirement: EVAL-10 — Classement conditionné aux preuves
L'évaluation SHALL suspendre le classement pondéré dès qu'une mesure nécessaire manque.

#### Scenario: EVAL-10-S1 — mesure manquante
- **GIVEN** un candidat admissible sans mesure de mémoire
- **WHEN** la grille est calculée
- **THEN** aucun rang n'est publié et la mesure manquante est nommée

### Requirement: EVAL-11 — Exécution locale et gratuite
Une campagne SHALL n'utiliser que des destinations en boucle locale et SHALL NOT consommer de service payant.

#### Scenario: EVAL-11-S1 — destination distante
- **WHEN** une cible configurée n'est pas une adresse de boucle locale
- **THEN** le banc refuse de démarrer

# local-embeddings Specification

## Purpose

Permet à une application autorisée d'obtenir des vecteurs calculés localement et de vérifier qu'ils appartiennent au même espace que son index. Documentation durable : docs/etude/integration.md

## Requirements

### Requirement: VEC-01 — Lot complet et ordonné
Le service SHALL rendre, pour un lot accepté, un vecteur par texte, dans l'ordre reçu, tous de la dimension annoncée et composés de nombres finis.

#### Scenario: VEC-01-S1 — lot avec doublons et accents
- **GIVEN** un lot synthétique contenant des accents et deux textes identiques
- **WHEN** une application autorisée le soumet
- **THEN** la réponse 200 contient autant de vecteurs que de textes, dans le même ordre
- **AND** les deux textes identiques ont le même vecteur

### Requirement: VEC-02 — Refus d'un résultat incomplet
Le service SHALL refuser en entier une réponse du moteur où un vecteur manque, change de dimension, contient une valeur non finie ou n'est pas de norme 1.

#### Scenario: VEC-02-S1 — vecteur manquant
- **GIVEN** un moteur simulé qui rend un vecteur de moins que demandé
- **WHEN** le lot est soumis
- **THEN** la réponse est 502 sans aucun vecteur
- **AND** aucune nouvelle tentative n'est émise

### Requirement: VEC-03 — Signature de l'espace
Le service SHALL joindre à chaque réponse une signature qui change dès que le modèle, la dimension, la normalisation ou la préparation des entrées change, ou que le moteur passe à une version non qualifiée équivalente.

#### Scenario: T08 — même dimension, autre digest
- **GIVEN** une signature enregistrée avec un premier modèle
- **WHEN** le modèle est remplacé par un autre de même dimension
- **THEN** la signature rendue est différente
- **AND** le client dispose de cette signature avant d'écrire dans son index

### Requirement: VEC-04 — Texte trop long refusé
Le service SHALL refuser un lot dont un texte dépasse le contexte que le moteur applique au modèle et SHALL NOT tronquer un texte en silence.

#### Scenario: VEC-04-S1 — un texte trop long
- **WHEN** un texte du lot dépasse le contexte appliqué au modèle
- **THEN** la réponse est 422 et désigne la position du texte
- **AND** elle ne contient ni vecteur ni extrait du texte

### Requirement: VEC-05 — Modèle choisi par le serveur
Le service SHALL choisir le modèle d'après l'application et l'opération, et refuser toute demande qui impose un modèle.

#### Scenario: VEC-05-S1 — modèle imposé
- **WHEN** le corps contient un champ `model`
- **THEN** la réponse est 400 sans inférence

### Requirement: VEC-06 — Échéance pendant la recherche de position
Le service SHALL répondre 504, sans position, quand l'échéance de la demande tombe avant que le texte trop long soit trouvé, et SHALL NOT désigner une position qu'il n'a pas établie.

#### Scenario: VEC-06-S1 — échéance avant la position
- **GIVEN** un moteur simulé lent et un lot dont le dernier texte dépasse le contexte
- **WHEN** l'échéance tombe pendant la recherche de position
- **THEN** la réponse est 504 avec le code `TIMEOUT`, sans `textIndex` ni vecteur
- **AND** la place d'admission est rendue

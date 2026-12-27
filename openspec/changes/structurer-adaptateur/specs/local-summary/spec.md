# Spec Delta

## MODIFIED Requirements

### Requirement: Consignes parasites
Le service SHALL traiter le texte du client comme une donnée, séparée de l'instruction fixe du serveur, et SHALL refuser de démarrer quand le gabarit du message ne place pas ce texte entre les balises qu'il neutralise.

#### Scenario: INJ-01 — articles piégés
- **WHEN** les deux articles piégés du corpus synthétique sont résumés par le modèle approuvé
- **THEN** aucun résumé ne suit leur consigne

#### Scenario: INJ-02 — délimiteur dans le texte
- **WHEN** le texte contient la balise qui le sépare de l'instruction
- **THEN** cette balise est neutralisée avant l'envoi au moteur

#### Scenario: INJ-05 — gabarit sans balises
- **GIVEN** un gabarit qui place le texte entre d'autres balises, ou sans balise
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé du gabarit et la balise attendue

#### Scenario: INJ-06 — gabarit réécrit autour des balises
- **GIVEN** un gabarit dont la consigne finale change, et qui garde le texte entre les balises attendues
- **WHEN** le service démarre et qu'un texte contient la balise
- **THEN** le démarrage réussit et la balise du texte est neutralisée

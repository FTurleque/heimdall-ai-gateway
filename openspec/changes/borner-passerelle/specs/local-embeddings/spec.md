# Spec Delta

## ADDED Requirements

### Requirement: VEC-06 — Échéance pendant la recherche de position
Le service SHALL répondre 504, sans position, quand l'échéance de la demande tombe avant que le texte trop long soit trouvé, et SHALL NOT désigner une position qu'il n'a pas établie.

#### Scenario: VEC-06-S1 — échéance avant la position
- **GIVEN** un moteur simulé lent et un lot dont le dernier texte dépasse le contexte
- **WHEN** l'échéance tombe pendant la recherche de position
- **THEN** la réponse est 504 avec le code `TIMEOUT`, sans `textIndex` ni vecteur
- **AND** la place d'admission est rendue

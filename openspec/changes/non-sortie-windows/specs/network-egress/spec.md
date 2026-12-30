# Spec Delta

## ADDED Requirements

### Requirement: EGR-02 — Aucune sortie du profil Windows
Le profil Windows SHALL servir ses opérations sans que la passerelle ni le moteur tentent une connexion hors de la boucle locale.

#### Scenario: EGR-02-S1 — sorties bloquées et relevées
- **GIVEN** un pare-feu qui bloque et consigne toute sortie des processus de la passerelle et du moteur hors de la boucle locale
- **WHEN** le modèle se charge, puis une application soumet un résumé, un lot de vecteurs et une génération
- **THEN** les trois réponses sont 200 et le journal du pare-feu ne porte aucune sortie bloquée de ces processus

#### Scenario: EGR-02-S2 — essai qui sait réussir
- **GIVEN** la même règle, appliquée à un programme témoin
- **WHEN** ce programme tente une connexion vers l'adresse du poste sur son réseau local
- **THEN** la connexion échoue et le journal du pare-feu la porte

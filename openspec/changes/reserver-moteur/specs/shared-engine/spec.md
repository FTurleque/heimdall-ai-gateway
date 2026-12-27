# Spec Delta

## ADDED Requirements

### Requirement: MOT-08 — Moteur hors de portée des applications
Le déploiement de référence SHALL empêcher une application exécutée en conteneur d'obtenir une réponse du moteur autrement que par la passerelle.

#### Scenario: MOT-08-S1 — appel direct
- **GIVEN** un conteneur placé sur le réseau d'une application, et le moteur du profil de référence démarré
- **WHEN** il appelle le moteur par chaque adresse connue de l'hôte et du projet Compose
- **THEN** aucun appel ne reçoit de réponse du moteur
- **AND** le journal du moteur ne porte aucune de ces demandes

#### Scenario: MOT-08-S2 — passerelle joignable
- **GIVEN** le même conteneur et le jeton d'une application autorisée
- **WHEN** il soumet une demande à la passerelle
- **THEN** la réponse est 200

#### Scenario: MOT-08-S3 — administration conservée
- **GIVEN** le même déploiement
- **WHEN** l'exploitant liste les modèles depuis le poste, par la commande documentée
- **THEN** le moteur répond

#### Scenario: MOT-08-S4 — moyen retiré
- **GIVEN** le moyen de fermeture désactivé
- **WHEN** le contrôle de l'accès est rejoué
- **THEN** il échoue en nommant l'adresse atteinte

# Spec Delta

## Purpose

Permet à JARVIS d'obtenir par HEIMDALL ses vecteurs et sa génération de texte, chacun sous sa propre option, sans toucher à sa collection actuelle. Documentation durable : docs/etude/integration.md

## ADDED Requirements

### Requirement: JAR-01 — Collection parallèle
L'intégration JARVIS SHALL écrire les vecteurs issus de HEIMDALL dans une collection distincte et SHALL NOT modifier la collection initiale.

#### Scenario: T08 — même dimension, autre digest
- **GIVEN** une collection initiale et un modèle différent de même dimension
- **WHEN** un document est indexé par HEIMDALL
- **THEN** il est écrit dans la collection parallèle, qui porte la nouvelle signature
- **AND** le nombre de points de la collection initiale est inchangé

### Requirement: JAR-02 — Lot incomplet refusé
L'intégration JARVIS SHALL faire échouer un lot entier quand un vecteur manque.

#### Scenario: JAR-02-S1 — vecteur manquant
- **GIVEN** une réponse qui contient un vecteur de moins que de textes
- **WHEN** JARVIS traite la réponse
- **THEN** aucun point du lot n'est écrit
- **AND** l'échec est visible dans le suivi de l'indexation

#### Scenario: JAR-02-S2 — lot complet
- **GIVEN** une réponse qui contient un vecteur par texte
- **WHEN** JARVIS traite la réponse
- **THEN** tous les points du lot sont écrits, chacun avec les métadonnées de son texte

### Requirement: JAR-03 — Bascules indépendantes
L'intégration JARVIS SHALL porter une option pour les vecteurs et une autre pour la génération, et l'activation de l'une SHALL NOT changer le chemin de l'autre.

#### Scenario: JAR-03-S1 — vecteurs seuls
- **GIVEN** l'option des vecteurs activée et celle de la génération désactivée
- **WHEN** une question de référence est posée
- **THEN** la génération appelle le même moteur qu'avant
- **AND** la réponse cite ses sources documentaires

#### Scenario: JAR-03-S2 — génération seule
- **GIVEN** l'option de la génération activée et celle des vecteurs désactivée
- **WHEN** un document est indexé
- **THEN** ses vecteurs viennent du fournisseur initial et vont dans la collection initiale

### Requirement: JAR-04 — Retour à la collection initiale
L'intégration JARVIS SHALL permettre de revenir à la collection et au fournisseur initiaux par configuration seule.

#### Scenario: T10 — restauration
- **WHEN** l'option est désactivée et HEIMDALL est arrêté
- **THEN** la recherche lit la collection initiale et rend les mêmes résultats qu'avant
- **AND** aucun document n'est indexé deux fois

### Requirement: JAR-05 — Signature vérifiée avant accès
L'intégration JARVIS SHALL refuser toute lecture et toute écriture quand la signature reçue est absente de la collection ou en diffère.

#### Scenario: JAR-05-S1 — signature différente
- **GIVEN** une collection parallèle et un moteur dont le modèle a changé
- **WHEN** JARVIS cherche ou indexe un document
- **THEN** l'opération échoue explicitement
- **AND** aucun point n'est lu ni écrit

#### Scenario: JAR-05-S2 — signature égale
- **GIVEN** une collection qui porte la signature reçue
- **WHEN** JARVIS cherche un document
- **THEN** la recherche rend ses résultats

### Requirement: JAR-06 — Génération par la passerelle
L'intégration JARVIS SHALL envoyer la génération « Approfondir » à `POST /v1/generations` quand son option est active, avec l'usage qui correspond à son profil logique et sans modèle dans la demande, et rendre son message de repli quand HEIMDALL est arrêté ou refuse.

#### Scenario: JAR-06-S1 — réponse documentaire
- **GIVEN** l'option de la génération activée
- **WHEN** une question de référence est posée
- **THEN** HEIMDALL reçoit une génération qui porte l'usage, le contexte et la question
- **AND** la réponse cite les mêmes sources documentaires qu'avec le moteur direct

#### Scenario: T05 — passerelle arrêtée
- **GIVEN** l'option de la génération activée et HEIMDALL arrêté
- **WHEN** une question est posée
- **THEN** JARVIS rend son message de repli et les extraits trouvés
- **AND** aucun autre moteur n'est appelé

### Requirement: JAR-07 — Lots réels et bornés
L'intégration JARVIS SHALL envoyer ses textes à HEIMDALL par lots de 32 textes et de 262 144 octets au plus, et faire échouer explicitement un texte de plus de 12 000 points de code, sans le tronquer.

#### Scenario: JAR-07-S1 — document de plusieurs pages
- **GIVEN** un document synthétique de 40 pages
- **WHEN** JARVIS l'indexe par HEIMDALL
- **THEN** la passerelle reçoit deux lots, dont aucun ne dépasse 32 textes ni 262 144 octets

#### Scenario: JAR-07-S2 — page trop longue
- **GIVEN** une page de 12 001 points de code
- **WHEN** JARVIS indexe son document
- **THEN** l'échec nomme la page et sa longueur, sans envoi tronqué
- **AND** aucun point du document n'est écrit

### Requirement: JAR-08 — Refus passager sans mise en erreur
L'intégration JARVIS SHALL laisser en attente, pour un passage ultérieur, un document dont le lot reçoit 429 ou 503, et SHALL NOT le marquer en erreur.

#### Scenario: JAR-08-S1 — passerelle saturée
- **GIVEN** une passerelle qui répond 429 `BUSY` à un lot
- **WHEN** JARVIS traite la réponse
- **THEN** le document reste en attente et aucun point n'est écrit
- **AND** le suivi de l'indexation porte le code reçu

#### Scenario: JAR-08-S2 — refus définitif
- **GIVEN** une passerelle qui répond 400 ou 422 à un lot
- **WHEN** JARVIS traite la réponse
- **THEN** le document passe en erreur avec le code reçu

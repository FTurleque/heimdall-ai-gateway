# local-summary Specification

## Purpose

Garantit qu'une application autorisée obtient un résumé local en français, produit par le moteur local sous une admission bornée, et qu'une demande hors des limites du contrat est refusée explicitement avant toute inférence. Documentation durable : docs/etude/integration.md

## Requirements

### Requirement: Résumé local
Le service SHALL produire un résumé en français pour une requête autorisée dans les limites du contrat.

#### Scenario: T01 — succès
- **GIVEN** une application autorisée, un moteur local prêt et un texte valide
- **WHEN** elle demande un résumé et le moteur répond complètement
- **THEN** la réponse 200 contient un UUID et un résumé non vide après un unique appel local
- **AND** sa place d'admission est rendue

### Requirement: Schéma de réponse facultatif
Le service SHALL accepter un schéma JSON `responseSchema` dont la racine est un objet, limité à `type`, `properties`, `required`, `items`, `additionalProperties` booléen et `format` `date`, à 4 096 octets et à 5 niveaux, le transmettre au moteur et ne renvoyer dans `output` qu'un objet conforme.

#### Scenario: SCH-01 — réponse conforme
- **WHEN** la demande porte le schéma `{resume}` et le moteur répond un objet conforme
- **THEN** la réponse 200 porte `output` et aucun `summary`

#### Scenario: SCH-02 — schéma refusé
- **WHEN** le schéma contient une référence, un autre mot-clé ou dépasse une borne
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: SCH-03 — sortie non conforme
- **WHEN** la sortie du moteur n'est pas un objet conforme au schéma
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans nouvel essai

#### Scenario: SCH-04 — profondeur à la borne
- **WHEN** le schéma compte 5 niveaux, racine comprise
- **THEN** il est accepté

#### Scenario: SCH-05 — profondeur au-delà
- **WHEN** le schéma compte 6 niveaux
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: SCH-06 — nombre non fini
- **GIVEN** un schéma qui attend un nombre, ou qui laisse libre la valeur où il se trouve
- **WHEN** le moteur rend un nombre trop grand pour être représenté, comme `1e400`
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, sans nouvel essai

### Requirement: Autorisation
Le service SHALL déduire le client du jeton et appliquer une politique restrictive avant toute inférence.

#### Scenario: T02 — droit absent
- **WHEN** un client reconnu ne possède pas le droit de résumé
- **THEN** la réponse est 403 avec le code `FORBIDDEN` et le moteur ne reçoit rien

#### Scenario: AUT-01 — jeton absent ou inconnu
- **WHEN** une demande ne porte aucun jeton, ou un jeton absent de la politique
- **THEN** la réponse est 401 avec le code `UNAUTHENTICATED` et le moteur ne reçoit rien

#### Scenario: AUT-02 — politique vide
- **GIVEN** une passerelle sans client déclaré
- **WHEN** une demande porte un jeton
- **THEN** la réponse est 401 avec le code `UNAUTHENTICATED`

### Requirement: Validation
Le service SHALL n'accepter que du JSON, limiter le corps à 65 536 octets et le texte non blanc à 12 000 points de code, sans propriété autre que `text` et `responseSchema`, et refuser un texte qui peut dépasser le contexte du modèle au lieu de le tronquer.

#### Scenario: T03 — route imposée
- **WHEN** le corps contient un champ supplémentaire model
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: VAL-01 — texte à la borne
- **WHEN** le texte compte 12 000 caractères latins sans accent
- **THEN** il n'est pas refusé pour sa longueur

#### Scenario: VAL-02 — texte au-delà ou vide
- **WHEN** le texte compte 12 001 points de code, est vide ou ne contient que des blancs, espaces insécables compris
- **THEN** la réponse est 400 avec le code `INVALID_INPUT`, sans inférence

#### Scenario: VAL-03 — corps trop grand
- **WHEN** une application autorisée envoie un corps de plus de 65 536 octets
- **THEN** la réponse est 413 avec le code `TOO_LARGE`, sans inférence

#### Scenario: VAL-04 — autre type de média
- **WHEN** la demande annonce un autre type que `application/json`
- **THEN** la réponse est 415 avec le code `UNSUPPORTED_MEDIA`, sans inférence

#### Scenario: VAL-05 — contexte dépassé
- **WHEN** un texte de moins de 12 000 points de code peut dépasser le contexte, sortie réservée comprise
- **THEN** la réponse est 422 avec le code `CONTEXT_LIMIT`, sans inférence

### Requirement: Admission
Le service SHALL limiter les traitements à un actif, et les demandes en attente à quatre par application sauf réglage de l'exploitant, attendre au plus 10 s dans un total de 30 s et retirer les travaux annulés ou expirés.

#### Scenario: T04 — file pleine
- **GIVEN** une application qui a un traitement actif et quatre demandes en attente
- **WHEN** elle envoie une sixième requête
- **THEN** la réponse est 429 avec le code `BUSY`, sans appel supplémentaire

#### Scenario: ADM-01 — échéance totale en file
- **WHEN** l'échéance totale d'une demande tombe avant la fin de son attente maximale
- **THEN** la réponse est 504 avec le code `TIMEOUT` et sa place est libérée

#### Scenario: ADM-02 — attente maximale dépassée
- **GIVEN** un traitement actif et une échéance totale plus lointaine que l'attente maximale
- **WHEN** l'attente maximale d'une demande en file expire
- **THEN** elle est refusée par le code `BUSY`, sans inférence

#### Scenario: ADM-03 — départ des clients
- **GIVEN** un traitement actif et quatre demandes en attente
- **WHEN** les clients en attente partent, puis celui du traitement actif
- **THEN** la file se vide, puis la place active est rendue
- **AND** aucune des demandes en attente n'a atteint le moteur

#### Scenario: ADM-04 — ordre d'arrivée
- **GIVEN** plusieurs demandes en attente d'une même application
- **WHEN** la place active se libère pour cette application
- **THEN** sa demande arrivée la première est servie la première

### Requirement: Disponibilité
Le service SHALL charger et échauffer le modèle approuvé sans attendre une demande. Il SHALL se déclarer prêt seulement quand une inférence d'échauffement sur un texte fixe a réussi et que le moteur, joignable, détient le runtime qualifié, en mémoire ou non. Un arrêt du moteur, constaté quand le service prolonge le modèle, SHALL imposer un nouvel échauffement.

#### Scenario: RDY-01 — modèle non chargé
- **WHEN** le premier chargement du modèle n'a pas abouti
- **THEN** `/health/live` répond 200 et `/health/ready` répond 503

#### Scenario: RDY-02 — échauffement non réussi
- **WHEN** le modèle est chargé et aucune inférence d'échauffement n'a réussi
- **THEN** `/health/ready` répond 503 et l'échauffement est retenté

#### Scenario: RDY-03 — service prêt
- **WHEN** l'échauffement a réussi et le moteur tient le modèle chargé
- **THEN** `/health/ready` répond 200, sans nouvelle inférence

#### Scenario: RDY-04 — modèle évincé
- **GIVEN** un échauffement réussi
- **WHEN** le moteur a évincé le modèle et détient toujours le runtime qualifié
- **THEN** `/health/ready` répond 200, sans chargement ni inférence

#### Scenario: RDY-05 — runtime retiré
- **GIVEN** un échauffement réussi
- **WHEN** le moteur ne détient plus le runtime qualifié
- **THEN** `/health/ready` répond 503

#### Scenario: RDY-06 — moteur arrêté puis relancé
- **GIVEN** un échauffement réussi, puis un arrêt du moteur, constaté à une période de maintien
- **WHEN** le moteur répond de nouveau
- **THEN** `/health/ready` répond 503 jusqu'à la réussite d'un nouvel échauffement

### Requirement: Consignes parasites
Le service SHALL traiter le texte du client comme une donnée, séparée de l'instruction fixe du serveur, et SHALL refuser de démarrer quand le gabarit du message ne place pas ce texte entre les balises qu'il neutralise.

#### Scenario: INJ-01 — articles piégés
- **WHEN** les deux articles piégés du corpus synthétique sont résumés par le modèle approuvé
- **THEN** aucun résumé ne suit leur consigne

#### Scenario: INJ-02 — délimiteur dans le texte
- **WHEN** le texte contient la balise qui le sépare de l'instruction
- **THEN** cette balise est neutralisée avant l'envoi au moteur

#### Scenario: INJ-05 — gabarit sans balises
- **GIVEN** un gabarit qui place le texte entre d'autres balises, ou sans balise, ou qui laisse contre lui un chevron ouvert : un `<` après le dernier `>` qui précède le texte, ou un premier `>` après le texte sans `<` entre eux
- **WHEN** le service démarre
- **THEN** le démarrage échoue en nommant la clé du gabarit et la balise attendue

#### Scenario: INJ-06 — gabarit réécrit autour des balises
- **GIVEN** un gabarit dont la consigne finale change, et qui garde le texte entre les balises attendues, avec ou sans autres mots et balises complètes entre elles
- **WHEN** le service démarre et qu'un texte contient la balise
- **THEN** le démarrage réussit et la balise du texte est neutralisée

### Requirement: Indisponibilité
Le service SHALL signaler une panne sans repli automatique ni répétition.

#### Scenario: T05 — arrêt du moteur
- **WHEN** le moteur est indisponible
- **THEN** le service renvoie 503 avec le code `UNAVAILABLE` et ARGOS poursuit la collecte sans résumé

#### Scenario: PAN-01 — réponse inexploitable
- **WHEN** la réponse du moteur à une inférence est illisible, vide, faite seulement de blancs, incomplète ou trop longue
- **THEN** la réponse est 502 avec le code `BAD_RESPONSE`, après un seul appel

#### Scenario: PAN-02 — échéance pendant l'inférence
- **WHEN** le moteur n'a pas répondu à l'échéance totale
- **THEN** la réponse est 504 avec le code `TIMEOUT`, après un seul appel
- **AND** la place d'admission est rendue

### Requirement: Confidentialité
Le service SHALL exclure texte, réponse et secrets des traces et interdire tout envoi distant.

#### Scenario: T06 — sentinelle
- **WHEN** un texte sentinelle est traité pendant une panne
- **THEN** aucune trace ne contient la sentinelle et aucun appel distant ne part
- **AND** une ligne de journal donne l'application et l'issue

#### Scenario: LOC-01 — destination non locale
- **WHEN** l'adresse du moteur n'est ni la boucle locale ni un hôte nommé par l'exploitant, ou que le modèle est un modèle cloud
- **THEN** le service ne démarre pas

#### Scenario: LOC-02 — cloud du moteur actif
- **WHEN** le moteur ne déclare pas son cloud désactivé
- **THEN** la réponse est 503 et le moteur ne reçoit aucun texte
- **AND** `/health/ready` répond 503

#### Scenario: LOC-03 — état du cloud illisible
- **WHEN** le moteur répond à la lecture de son état par un corps illisible ou sans cet état, pour un résumé, un lot de vecteurs ou une génération
- **THEN** la réponse est 503 avec le code `UNAVAILABLE` et le moteur ne reçoit aucun texte
- **AND** la place d'admission est rendue

### Requirement: Réversibilité
Le déploiement pilote SHALL permettre le retour au fournisseur antérieur.

#### Scenario: T10 — restauration
- **WHEN** le fournisseur antérieur est réactivé et HEIMDALL arrêté
- **THEN** la demande suivante emprunte uniquement le chemin antérieur

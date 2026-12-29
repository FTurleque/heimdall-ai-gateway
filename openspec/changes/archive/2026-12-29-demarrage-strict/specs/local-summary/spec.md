# Spec Delta

## MODIFIED Requirements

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

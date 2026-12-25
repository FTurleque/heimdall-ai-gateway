# Proposal

## Why

[Existant vérifié] Deux bornes valent pour toute génération, quel que soit l'usage : l'échéance totale `heimdall.admission.max-total`, de 30 s par défaut (`prototypes/quarkus-gateway/src/main/resources/application.properties`), et la longueur d'une sortie, `MAX_ANSWER_LENGTH`, de 4 000 points de code (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/ollama/OllamaAdapter.java`). Une sortie plus longue rend 502 `BAD_RESPONSE` ; une demande plus lente rend 504 `TIMEOUT`.

[Existant vérifié] Un usage règle déjà son modèle, son contexte et sa sortie réservée (`heimdall.clients.<alias>.generation.<usage>.*`, `GatewayConfig.Usage`). Il ne règle ni son échéance ni la longueur de sa sortie.

[Existant vérifié] Les profils de Watchtower n'ont pas les mêmes besoins. Alfred réserve 512 jetons de sortie et rend 37 jetons par seconde sur son poste de qualification ; Brainiac en réserve 1 536 (`manifests/alfred/0.1.1.yaml` et `manifests/brainiac/0.1.0.yaml` du dépôt `FTurleque/jarvis-watchtower`). À ce débit, une sortie pleine de Brainiac demande environ 41 s. Aucune durée de Brainiac n'est mesurée par la passerelle : **Non déterminé**.

Un usage de raisonnement serait donc refusé par des bornes réglées pour un résumé, et relever la borne commune l'ouvrirait aussi aux usages courts d'ARGOS.

[Décision] ARCH-010 (accepté) ouvre ce changement.

## What Changes

- Permettre à un usage de génération de déclarer son échéance totale et la longueur maximale de sa sortie.
- Borner ces deux valeurs par un plafond que le serveur fixe pour tout le moteur.
- Garder les valeurs communes pour un usage qui ne déclare rien.
- Le résumé et les vecteurs ne changent pas. Le contrat HTTP ne gagne ni opération ni champ ; la réponse d'une génération y décrit une longueur maximale réglée par usage, au lieu d'une valeur fixe.

## Capabilities

### New Capabilities

- `usage-bounds` : régler l'échéance et la longueur de sortie d'un usage de génération, sous un plafond du serveur — préfixe d'exigence `BRN`

### Modified Capabilities

Aucune : `local-generation` (GNR-09) et `interactive-generation` (DLG-07) décrivent ce qui se passe à l'échéance de la demande ; `usage-bounds` décrit d'où vient cette échéance pour un usage.

## Hors périmètre

- Les bornes du résumé et des vecteurs.
- Le contexte et la sortie réservée d'un usage, déjà réglables (GNR-03).
- Une échéance choisie par la demande : le serveur seul règle les bornes (ARCH-002, ARCH-009, acceptés).
- L'ordre de service entre applications (ARCH-008, accepté).

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Identité et admission, Moteur et disponibilité, Assemblage et configuration
- **Application et opérations** : JARVIS, pour un usage de raisonnement servi par Brainiac ; `POST /v1/generations`, flux compris. Le résumé garde des bornes fixes : son contrat publie 4 000 caractères (`docs/api/heimdall.yaml`)
- **Effets coûteux à inverser** : aucun ; deux clés facultatives s'ajoutent
- **Contrats et clients** : `docs/api/heimdall.yaml` décrit la borne de sortie d'une génération : son texte devient « réglée par usage », et `GenerationResult.text` perd son `maxLength` de 4 000 (version 0.8.0). Un client doit attendre plus longtemps que l'échéance de son usage
- **ADR** : ARCH-010 (accepté) ouvre ce travail et assume l'attente qu'un usage long impose aux autres, sous le plafond du serveur ; ARCH-008 (accepté) garde une inférence à la fois
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-39. Dépend de H-32 et H-34 (livrés) ; plus utile après H-37, qui mesure les durées
- **Documentation durable** : `docs/architecture/diagrams/local-generation.md`, `docs/etude/exploitation.md`, `docs/etude/integration.md`

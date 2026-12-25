# Proposal

## Why

Le propriétaire veut un seul Ollama pour ARGOS, MINOS et JARVIS, joint à travers HEIMDALL (demande du 25 décembre 2026). [Existant vérifié] Le contrat offre `POST /v1/summaries` et `POST /v1/vectors` (`docs/api/heimdall.yaml`). Cinq usages n'y entrent pas, parce qu'ils portent leur propre consigne (`docs/etude/integration.md`) :

- ARGOS : `analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire` et `suggestion-standard`, par `POST /api/chat` avec un schéma de sortie ;
- JARVIS : la génération « Approfondir », par `POST /api/generate`, en texte libre.

Tant que ces usages appellent Ollama directement, ARGOS et JARVIS gardent chacun un moteur.

[Existant vérifié] Une application ne se contente pas d'un modèle : ARGOS règle un modèle et une borne de sortie par tâche (`argos.ia.modeles.<tâche>`, `argos.ia.jetons-sortie-max.<tâche>`), et JARVIS choisit entre un profil par défaut et un profil de raisonnement (`jarvis.models.default-profile`, `jarvis.models.reasoning-profile`).

[Décision] ARCH-009 (accepté) ouvre ce changement.

## What Changes

- Ajouter l'opération `POST /v1/generations` : un usage nommé, une consigne facultative, un texte, un schéma de sortie facultatif ; une sortie en texte ou en objet.
- Ajouter le droit `generation` et les usages d'une application, déclarés par le serveur : chaque usage a sa route, soit un modèle, un contexte, une borne de sortie et une stratégie de prompt.
- Faire passer l'opération par la réception, l'admission, la file et le quota communs.
- Refuser une demande dont la consigne contredit la stratégie de prompt de sa route (ARCH-005, accepté).

Aucune rupture : les deux opérations en vigueur gardent leur contrat.

## Capabilities

### New Capabilities

- `local-generation` : produire localement une sortie à partir de la consigne et du texte d'une application autorisée — préfixe d'exigence `GNR`

### Modified Capabilities

Aucune. `request-intake` (ENT-01, ENT-02) et `client-isolation` (ISO-01 à ISO-04) valent pour toute opération et s'appliquent sans changer. `local-summary` › Disponibilité garde son modèle unique à charger ; le chargement d'un modèle de génération est traité par GNR-04 et par une [Question] du design.

## Hors périmètre

- Conversation à plusieurs tours et réponse au fil de l'eau : changement `generation-interactive` (H-34), qui suit celui-ci.
- Images et vision, appel d'outils par le modèle : aucune application n'en a l'usage.
- Modèle par tâche pour les résumés : `POST /v1/summaries` garde son modèle unique ; une tâche de résumé qui en veut un autre passe par la génération.
- Choix du modèle, d'une option de génération ou d'une durée de maintien par le client.
- Déploiement du moteur unique et droits de chaque application : changement `moteur-unique` (H-33).
- Adaptateurs d'ARGOS et de JARVIS : PR dans leurs dépôts, cadrées par `moteur-unique` et `qualification-jarvis`.
- Priorité entre demandes interactives et lots : ARCH-008 (accepté) sert les files à tour de rôle, sans pondération.

## Impact

- **Type et jalon** : fonctionnel et architectural, M2
- **Parties touchées** : Réception HTTP (ressource et contrat), Identité et admission (droit `generation`), une partie nouvelle « Génération » (`application`, `domain`), Profils et instruction, Moteur et disponibilité, Assemblage et configuration, Banc de mesure
- **Application et opérations** : ARGOS (quatre tâches) et JARVIS (« Approfondir ») ; `POST /v1/generations`. MINOS n'en a pas l'usage
- **Effets coûteux à inverser** : une opération et un champ libre de plus dans le contrat HTTP ; les consignes des applications transitent par la passerelle
- **Contrats et clients** : `docs/api/heimdall.yaml` et `docs/api/exemples.json` ; ARGOS et JARVIS écrivent chacun un adaptateur
- **ADR** : ARCH-009 (accepté) ; ARCH-002, ARCH-005, ARCH-007 et ARCH-008 (acceptés) s'appliquent
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-32. Dépend de H-11 (`isolation-clients`, terminé)
- **Documentation durable** : `docs/etude/integration.md`, `docs/architecture/diagrams/local-generation.md`

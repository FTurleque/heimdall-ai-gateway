# Proposal

## Why

Le propriétaire veut que la passerelle serve aussi une conversation à plusieurs tours et une réponse affichée au fil de l'eau, pour ARGOS et JARVIS (décision du 25 décembre 2026).

[Existant vérifié] Aucune application n'en a l'usage à ce jour : ARGOS et JARVIS envoient une demande et attendent une réponse entière (`docs/etude/integration.md`). Deux faits annoncent le besoin : le profil Alfred de Watchtower déclare une capacité de conversation, et la génération « Approfondir » de JARVIS fait attendre l'utilisateur jusqu'à l'échéance, sans rien afficher.

[Décision] Ce travail se cadre à part de `generation-locale` (H-32) et le suit (décision du propriétaire du 25 décembre 2026).

[Décision] ARCH-009 (accepté) ouvre ce changement à la suite de H-32. Le propriétaire nomme son premier usage le 25 décembre 2026 : « approfondir » de JARVIS, pour afficher la réponse au fil de l'eau, puis une conversation.

## What Changes

- Accepter dans `POST /v1/generations` une conversation : une suite ordonnée de messages de l'utilisateur et de l'assistant, à la place du texte seul.
- Rendre la sortie au fil de l'eau quand le client le demande, par un flux d'événements qui se termine toujours par une issue explicite.
- Garder la passerelle sans état : l'application renvoie la conversation à chaque demande.

Aucune rupture : une demande à texte seul et à réponse entière garde son contrat.

## Capabilities

### New Capabilities

- `interactive-generation` : converser avec le moteur local et recevoir sa sortie au fil de l'eau, sans que la passerelle garde la conversation — préfixe d'exigence `DLG`

### Modified Capabilities

Aucune dans `openspec/specs/`. Ce changement étend `local-generation`, que `generation-locale` livre : ses exigences GNR-01 à GNR-10 valent pour une conversation comme pour un flux, sauf GNR-07, que DLG-04 précise pour un flux. Le delta `MODIFIED` de GNR-01 et de GNR-03 s'écrit quand `local-generation` est en vigueur (tâche 1.2).

## Hors périmètre

- Images et vision, appel d'outils par le modèle : aucune application n'en a l'usage.
- Mémoire de conversation dans la passerelle, reprise d'un flux interrompu.
- Flux pour les résumés et les vecteurs.
- Brancher un assistant de programmation sur la passerelle : l'étude H-19 s'est conclue par un arrêt.
- Écrans de conversation d'ARGOS et de JARVIS : PR dans leurs dépôts.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Réception HTTP (ressource, contrat, flux), Génération, Moteur et disponibilité, Identité et admission (place tenue pendant le flux), Banc de mesure
- **Application et opérations** : JARVIS d'abord (« Approfondir », puis une conversation) ; ARGOS n'a pas d'usage relevé ; `POST /v1/generations`
- **Effets coûteux à inverser** : un second format de réponse dans le contrat HTTP ; une connexion tenue ouverte pendant toute la génération
- **Contrats et clients** : `docs/api/heimdall.yaml` et `docs/api/exemples.json` ; JARVIS adapte son client et son écran
- **ADR** : ARCH-009 (accepté) ; ARCH-005, ARCH-007 et ARCH-008 (acceptés) s'appliquent
- **Dépendances et licences** : aucune prévue ; le support des flux d'événements par l'extension REST déclarée est à vérifier avant toute conception à la main (tâche 1.3)
- **Tâches du backlog** : H-34. Dépend de H-32 (`generation-locale`)
- **Documentation durable** : `docs/etude/integration.md`, `docs/architecture/diagrams/local-generation.md`

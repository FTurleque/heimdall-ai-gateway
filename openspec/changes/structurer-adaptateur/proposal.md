# Proposal

## Why

L'audit du dépôt au commit `723c00f` (rapport hors dépôt) relève cinq défauts de structure, nés de l'ajout des vecteurs puis de la génération à une passerelle écrite pour le résumé, et une mesure manquante. Chacun est relu sur `main` au commit `c6fb1f6`.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-ARC-11 | Faible | `ollama/OllamaAdapter.java` porte la borne de sortie du résumé (`MAX_SUMMARY_LENGTH`), le contrôle de la sortie et la neutralisation de la balise. La valeur 4 000 y double `GenerationRoute.COMMON_OUTPUT_LENGTH` |
| AUD-ARC-16 | Faible | `heimdall.engine.message-template` est réglable, mais la balise neutralisée, `article`, est écrite dans le code. Un gabarit à une autre balise ouvre une injection (INJ-02) sans message |
| AUD-ARC-12 | Faible | `ModelProfile` et `GenerationRoute` répètent `sendsOptions` et `acceptsRuntime`. Le corps de `/api/chat` se construit deux fois, dans `summarize` et dans `chatOf` |
| AUD-ARC-13 | Faible | `rest/GatewayFactory.java` compte 329 lignes : elle assemble les blocs, lit les clients, les usages, les profils et les bornes |
| AUD-ARC-14 | Faible | Des éléments communs portent le nom du résumé : `Answer.Text(String summary)` et `SummaryResource.MAX_SCHEMA_BYTES`, employé par la génération. ARCH-007 (accepté) demande un nom commun |
| AUD-PER-11 | Faible | Une demande servie par un profil lit le moteur jusqu'à cinq fois, en série et sous la place active, avant l'inférence : `/api/status`, `/api/tags`, `/api/version`, `/api/show` et `/api/ps` (`ollama/EngineModels.java`, `ollama/OllamaAdapter.java`). Leur coût n'est pas publié |

## What Changes

- Refuser de démarrer avec un gabarit qui ne place pas le texte entre ses balises.
- Placer dans `domain` les règles de sortie et de balisage, communes aux opérations.
- Construire le corps de `/api/chat` et les règles du runtime une seule fois.
- Sortir de `GatewayFactory` la lecture des clients et celle des usages.
- Donner un nom commun à ce que deux opérations partagent.
- Mesurer et publier le coût des lectures qui précèdent l'inférence.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `local-summary` : Consignes parasites, qui refuse un gabarit sans balises

## Hors périmètre

- Réduire les lectures avant l'inférence : la mesure d'abord ; une réduction toucherait SEC-001 ou PID-02 et ferait l'objet d'un autre changement.
- Renommer `InferencePort` : ARCH-007 (accepté) le nomme.
- Rendre la balise réglable : aucune application ne le demande.

## Impact

- **Type et jalon** : fonctionnel pour le gabarit, structure sans effet pour le reste ; audit
- **Parties touchées** : Moteur et disponibilité, Résumé, Profils et instruction, Assemblage et configuration, Réception HTTP, Banc de mesure
- **Application et opérations** : ARGOS pour le gabarit des résumés ; `summary` et `generation` pour la structure. Les vecteurs n'emploient pas `/api/chat`
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun ; les corps envoyés au moteur restent identiques à l'octet près
- **ADR** : aucun nouvel ADR ; ARCH-002, ARCH-005 et ARCH-007 (acceptés) s'appliquent
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-50. Dépend de H-48 et de H-49, qui modifient les mêmes classes ; précède H-52
- **Documentation durable** : `docs/architecture/arc42/05-vue-blocs.md`, `docs/architecture/diagrams/local-summary.md`, `docs/architecture/diagrams/local-generation.md`

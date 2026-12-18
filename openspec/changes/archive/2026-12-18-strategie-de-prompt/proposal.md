# Proposal

## Why

[Existant vérifié] HEIMDALL envoie toujours son instruction dans un message `system` (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/ollama/OllamaAdapter.java`). JARVIS Watchtower publie des profils dont le prompt système est intégré au runtime Ollama par le `Modelfile`, qualifié sans réinjection par l'évaluateur, et demande à l'application de ne pas le réinjecter.

[Hypothèse à valider] Avec `/api/chat`, un message `system` envoyé par l'appelant remplace le `SYSTEM` du `Modelfile` ; la documentation d'Ollama l'affirme pour le champ `system` de `/api/generate`. Appeler un profil publié comme aujourd'hui remplacerait donc en silence le comportement qualifié par Watchtower.

[Décision] Le propriétaire a retenu, le 16 décembre 2026, que le prompt d'un profil publié vit dans son `Modelfile`, et que HEIMDALL garde le prompt de ses propres opérations sur un modèle de base. Le même jour, il a retenu qu'un profil `EMBEDDED` s'exécute avec ses propres paramètres de génération, et que l'instruction de référence d'un profil `INJECTED` appartient à Watchtower.

## What Changes

- Le contrat des manifestes porte `prompt_strategy`, de valeur `EMBEDDED` ou `INJECTED`, sans valeur par défaut.
- Pour un profil `EMBEDDED`, HEIMDALL n'envoie ni instruction système ni option de génération ; il borne la demande avec `num_ctx` et `num_predict` lus dans le manifeste.
- Pour un profil `INJECTED` ou un modèle de base, HEIMDALL envoie sa seule instruction et refuse un runtime qui en porte déjà une.
- Le cumul des deux est refusé avant toute inférence, et prouvé par des tests de non-régression.
- L'opération de résumé actuelle est `INJECTED` et ne change pas.

## Capabilities

### New Capabilities

- `prompt-strategy` : appliquer la stratégie de prompt déclarée pour chaque modèle appelé — préfixe d'exigence `PRS`

### Modified Capabilities

Aucune : le résumé garde ses exigences ; PRS-06 prouve qu'il ne change pas.

## Hors périmètre

- Le chargement du catalogue de Watchtower, le routage par capacité et le choix d'un profil par client : ils attendent un usage autorisé et un ADR.
- Le versionnement et la qualification des prompts des profils, y compris l'instruction de référence d'un profil `INJECTED` : ils restent dans Watchtower.

## Impact

- **Contrats et clients** : aucun changement de `docs/api/heimdall.yaml` ; le client ne choisit ni profil ni stratégie (ARCH-002)
- **ADR** : ARCH-005 (accepté), partagé avec la décision 0009 de Watchtower ; ARCH-006 (accepté) pour la lecture des manifestes ; ARCH-003 (accepté) borne le code à la fin de H-10
- **Dépendances et licences** : `jackson-dataformat-yaml` et SnakeYAML (Apache-2.0), versions du BOM de Quarkus, pour lire le manifeste publié : [ARCH-006](../../../../docs/architecture/adr/ARCH-006-lecture-des-manifestes-de-watchtower.md), proposé
- **Tâches du backlog** : H-20. Code après H-10
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`

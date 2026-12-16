# Proposal

## Why

[Exigence] Le porteur veut réduire la consommation de son abonnement Claude en confiant à des modèles locaux une partie des tâches de développement menées dans Claude Code.

[Existant vérifié] La passerelle n'offre qu'un résumé français de trois phrases au plus, sur 12 000 caractères au plus, en 30 s au total, avec une inférence active et quatre en attente (`prototypes/quarkus-gateway/src/main/resources/application.properties`, `application/SummarizeUseCase.java`). Elle ne couvre aucune tâche de développement.

[Question] Ni le gain, ni la qualité d'un modèle local sur du code, ni l'intérêt d'une passerelle dans ce parcours ne sont mesurés. La mesure précède toute construction.

## What Changes

- Comparer, sur les mêmes missions synthétiques, Claude Code seul, Claude Code avec ses propres moyens d'économie, et Claude Code avec un adaptateur de mesure vers Ollama.
- Mesurer l'effet de la délégation sur les résumés ARGOS servis par la passerelle quand les deux partagent le moteur.
- Conclure par une décision de poursuite ou d'arrêt, selon des seuils fixés avant la première mesure.

## Capabilities

### New Capabilities

- `delegation-evaluation` : mesurer si la délégation locale depuis Claude Code vaut d'être construite — préfixe d'exigence `DEL`

### Modified Capabilities

Aucune.

## Hors périmètre

- Toute opération nouvelle de la passerelle, et tout serveur MCP livré : ils attendent le résultat de l'étude et un ADR du propriétaire.
- Les profils publiés et leur prompt : changement `strategie-de-prompt`.
- Le remplacement de Claude par un modèle local dans Claude Code : hors comparaison.
- Tout fournisseur distant autre que Claude lui-même.

## Impact

- **Contrats et clients** : aucun ; `docs/api/heimdall.yaml` inchangé
- **ADR** : ARCH-003 (accepté) borne la construction à M1 et attend à H-10 une deuxième application ; ARCH-002 et SEC-001 sont des [Proposition]
- **Dépendances et licences** : aucune dépendance de la passerelle ; l'adaptateur de mesure vit dans `benchmarks/`
- **Tâches du backlog** : H-19, à autoriser par le propriétaire. La mesure de partage utilise la passerelle de H-10
- **Documentation durable** : `docs/benchmarks/`

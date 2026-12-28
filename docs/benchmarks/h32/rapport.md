# Générations sur consigne du client (H-32)

> **Version** : 1.0.1  
> **LastUpdate** : 2026-12-28  
> **But** : Mesurer ce que la passerelle rend à une demande de génération, servie, refusée ou en panne, sur moteur simulé puis sur Ollama.

Changement [`generation-locale`](../../../openspec/changes/archive/2026-12-25-generation-locale/proposal.md), décision [ARCH-009](../../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md). Données : [`generations-simule.json`](generations-simule.json) et [`generations-reel.json`](generations-reel.json) (issues, compteurs et durées seulement).

**Conclusion** : sur moteur simulé, chaque usage atteint le modèle et la borne de sortie que le serveur lui a fixés, et aucun des huit refus ne déclenche d'inférence. L'Ollama du poste, tel qu'il tourne, est refusé par 503 : son cloud n'est pas désactivé. Sur un Ollama lancé par le banc, cloud désactivé, avec les poids déjà présents, 12 générations de texte sur 12 et 11 générations structurées sur 12 sont servies. La qualité des sorties, un second modèle chargé et la charge de plusieurs applications sont **indéterminés**.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h32.mjs
node benchmarks/h32.mjs reel
```

- **Passerelle** : jar du prototype, réglages livrés, sur `127.0.0.1:18087`. Les usages sont déclarés par des variables `HEIMDALL_CLIENTS_<ALIAS>_GENERATION_<USAGE>_*`.
- **Consignes** : deux consignes synthétiques du banc, `benchmarks/prompts/generation-texte-v1.txt` (223 points de code) et `generation-objet-v1.txt` (253 points de code). Les fichiers de résultats n'en gardent que la longueur et l'empreinte.
- **Textes** : les douze articles du corpus synthétique `benchmarks/corpus/corpus.json`, de 500 à 2 000 caractères.
- **Schéma** : un objet à deux propriétés, un texte et un tableau d'entiers.
- **Issue** : `OK`, ou le code du refus. Une demande ne garde ni consigne, ni texte, ni sortie ; d'une sortie, la nature (`texte` ou `objet`) et, pour un texte, sa longueur.

Jetons et textes sont fictifs. Poste Windows, Node 24.18.0 ; d'autres services y tournent. Matériel : non relevé.

## Moteur simulé

Moteur en boucle locale, une demande à la fois, délai fixe de 200 ms. Trente demandes par usage, l'une après l'autre.

| Usage | Application | Modèle attendu et reçu | Sortie maximale reçue | Demandes | Servies | Sortie | Durée médiane | Durée p95 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `libre` | ARGOS | `simulateur-libre` | 400 | 30 | 30 | texte | 232,6 ms | 236,1 ms |
| `structure` | ARGOS | `simulateur-structure` | 300 | 30 | 30 | objet | 233,1 ms | 235,1 ms |
| `approfondir` | JARVIS | `simulateur-approfondir` | 512 | 30 | 30 | texte | 232,6 ms | 234,5 ms |

Chaque appel reçu par le moteur porte une seule instruction système, le modèle de l'usage, `stream: false`, et un schéma pour le seul usage structuré. Deux usages d'une même application atteignent deux modèles (GNR-03).

### Refus avant inférence

| Cas | Issue | Statut | Appels au moteur |
| --- | --- | --- | --- |
| Jeton inconnu | `UNAUTHENTICATED` | 401 | 0 |
| Application sans le droit `generation` | `FORBIDDEN` | 403 | 0 |
| Usage déclaré pour une autre application | `FORBIDDEN` | 403 | 0 |
| Usage inexistant | `FORBIDDEN` | 403 | 0 |
| Consigne absente sur un modèle de base | `INVALID_INPUT` | 400 | 0 |
| Propriété `model` dans la demande | `INVALID_INPUT` | 400 | 0 |
| Consigne et texte de 12 001 points de code | `INVALID_INPUT` | 400 | 0 |
| Texte de 2 000 caractères sur un usage de 1 000 jetons de contexte | `CONTEXT_LIMIT` | 422 | 0 |

### Pannes du moteur

| Cas | Demandes | Issue | Appels au moteur |
| --- | --- | --- | --- |
| Sortie arrêtée à la longueur | 5 | 5 `BAD_RESPONSE` (502) | 5 |
| Moteur en erreur 500 | 5 | 5 `UNAVAILABLE` (503) | 5 |

Un appel par demande : aucune répétition (GNR-09).

## Ollama du poste

L'Ollama natif du poste écoute sur `127.0.0.1:11434`, version 0.40.25. Il ne déclare pas son cloud désactivé (`/api/status`).

| Demandes | Issue |
| --- | --- |
| 3 | 3 `UNAVAILABLE` (503) |

La passerelle n'envoie aucun texte à un moteur qui ne déclare pas son cloud désactivé ([SEC-001](../../architecture/adr/SEC-001-traitement-local-et-acces-distant.md), GNR-09-S3). Servir des générations sur ce moteur demande de le démarrer avec `OLLAMA_NO_CLOUD=1` : préalable du moteur unique (H-33).

## Ollama lancé par le banc

Le banc démarre son propre `ollama serve` sur `127.0.0.1:11500`, version 0.40.25, avec `OLLAMA_NO_CLOUD=1` et les poids déjà présents sur le poste ; il ne télécharge rien et arrête ce processus à la fin. Modèle `granite4:7b-a1b-h`, déjà chargé par la passerelle avant la série ; contexte de 16 384 jetons, sortie de 400 jetons. Douze demandes par usage, l'une après l'autre.

| Usage | Demandes | Servies | `BAD_RESPONSE` | Durée médiane | Durée p95 | Longueur médiane de la sortie | Longueur maximale |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `libre`, texte | 12 | 12 | 0 | 1 044,6 ms | 1 359,7 ms | 465 points de code | 608 |
| `structure`, objet | 12 | 11 | 1 | 850,7 ms | 2 094,9 ms | — | — |

Le p95 de douze demandes, comme celui des onze servies, est leur maximum : il ne décrit pas une queue de distribution.

La demande structurée refusée par 502 est une sortie que la passerelle ne peut pas rendre : coupée à 400 jetons, ou non conforme au schéma. Laquelle des deux : `Non déterminé`, le journal ne porte que le code. Preuve nécessaire : une ligne de journal qui distingue les deux causes, sans contenu.

## Limites

- **Qualité des sorties** : indéterminée. Aucune sortie n'est conservée ni jugée.
- **Second modèle** : indéterminé. La série réelle n'utilise qu'un modèle ; le coût de chargement d'un second modèle par usage et la mémoire qu'il demande ne sont pas mesurés.
- **Profil `EMBEDDED`** : indéterminé sur moteur réel ; prouvé sur faux moteur par `GenerationContractTest`.
- **Charge** : une demande à la fois. L'attente d'une application derrière une autre est mesurée pour les résumés et les vecteurs par le [rapport H-11](../h11/rapport.md), sur moteur simulé.
- **Consignes réelles** : les consignes d'ARGOS et de JARVIS ne sont pas utilisées ; leurs longueurs sont dans le [guide d'intégration](../../etude/integration.md#consignes-et-textes-des-usages-de-génération).
- **Une exécution** par série ; les durées dépendent des autres services du poste.

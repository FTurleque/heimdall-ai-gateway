# Conversations et réponses au fil de l'eau (H-34)

> **Version** : 1.1.0  
> **LastUpdate** : 2026-12-28  
> **But** : Mesurer la durée jusqu'au premier fragment et la durée totale d'une génération en flux, seule puis sous charge mixte, sur moteur simulé puis sur Ollama.

Changement [`generation-interactive`](../../../openspec/changes/archive/2026-12-25-generation-interactive/proposal.md), décision [ARCH-009](../../architecture/adr/ARCH-009-moteur-mutualise-et-generation.md). Données : [`flux-simule.json`](flux-simule.json) et [`flux-reel.json`](flux-reel.json) (issues, compteurs et durées seulement).

**Conclusion** : sur moteur simulé comme sur un Ollama lancé par le banc, chaque flux demandé est servi et finit par l'événement `done`, seul et pendant qu'une autre application sature sa file. Sur Ollama, le premier fragment arrive en 207,7 ms en médiane, pour une réponse entière rendue en 670,8 ms. Le flux le plus long dure 1 223,6 ms : l'échéance de 30 s suffit à cette série, d'une sortie de 400 jetons au plus sur un modèle déjà chargé. Un modèle à charger, une sortie plus longue, la qualité des sorties et un second modèle sont **indéterminés**.

## Méthode

```powershell
mvn -f prototypes/quarkus-gateway/pom.xml package   # JDK 21
node benchmarks/h34.mjs
node benchmarks/h34.mjs reel
```

- **Passerelle** : jar du prototype, réglages livrés, sur `127.0.0.1:18088`. JARVIS porte le droit `generation` et l'usage `dialogue` ; ARGOS porte le droit `summary`.
- **Demande** : une conversation de trois tours, `user`, `assistant`, `user`. Le premier tour est un article du corpus synthétique `benchmarks/corpus/corpus.json`, de 500 à 2 000 caractères ; les deux autres sont deux phrases synthétiques du banc. Consigne : `benchmarks/prompts/generation-texte-v1.txt` (223 points de code). Les fichiers de résultats n'en gardent que la longueur et l'empreinte.
- **Flux** : la demande porte `Accept: text/event-stream`. La durée jusqu'au premier fragment et la durée totale courent depuis l'envoi de la demande ; la durée totale s'arrête à la fermeture du flux, après l'événement final.
- **Charge mixte** : huit connexions d'ARGOS demandent des résumés, plus que sa place et sa file n'en tiennent, pendant que JARVIS demande ses flux l'un après l'autre. Une connexion redemande aussitôt après un résumé servi, et 50 ms après un refus.
- **Issue** : `OK` après l'événement `done`, le code de l'événement `error` ou du refus, `SANS_ISSUE` pour un flux clos sans événement final. Une demande ne garde ni consigne, ni message, ni fragment ; d'une sortie, le nombre de fragments et de points de code.

Jetons et textes sont fictifs. Poste Windows, Node 24.18.0 ; d'autres services y tournent. Matériel : non relevé. Une exécution par série.

## Moteur simulé

Moteur en boucle locale, délai fixe de 200 ms avant la sortie, puis huit fragments à 20 ms d'intervalle. Trente demandes par série.

| Série | Demandes | Servies | Premier fragment, médiane | Premier fragment, p95 | Durée totale, médiane | Durée totale, p95 |
| --- | --- | --- | --- | --- | --- | --- |
| Flux, seul | 30 | 30 | 232,9 ms | 236,0 ms | 451,1 ms | 452,6 ms |
| Flux, charge mixte | 30 | 30 | 421,2 ms | 437,2 ms | 639,2 ms | 654,6 ms |
| Réponse entière, seule | 30 | 30 | — | — | 232,4 ms | 235,2 ms |

Chaque appel reçu par le moteur pour un flux porte `stream: true`, une seule instruction système et aucun schéma. La réponse entière du simulateur ne compte pas l'intervalle entre fragments : sa durée ne se compare pas à celle du flux.

Sous charge mixte, le premier fragment vient environ 190 ms plus tard : la durée d'un résumé d'ARGOS, le traitement en cours quand le flux se présente ([ARCH-008](../../architecture/adr/ARCH-008-isolation-des-applications.md)). Pendant la série, ARGOS reçoit 36 résumés et 992 refus `BUSY` ; le moteur ne traite jamais plus d'une inférence à la fois avant la sortie.

### Refus avant le flux

| Cas | Issue | Statut | Flux ouvert | Appels au moteur |
| --- | --- | --- | --- | --- |
| `responseSchema` dans une demande de flux | `INVALID_INPUT` | 400 | Non | 0 |
| `text` et `messages` ensemble | `INVALID_INPUT` | 400 | Non | 0 |
| Message de rôle `system` | `INVALID_INPUT` | 400 | Non | 0 |
| Conversation finie par un message `assistant` | `INVALID_INPUT` | 400 | Non | 0 |

### Pannes après le premier fragment

| Cas | Demandes | Flux ouverts | Événement final | Appels au moteur |
| --- | --- | --- | --- | --- |
| Sortie arrêtée à la longueur | 5 | 5 | 5 `error`, `BAD_RESPONSE` | 5 |
| Connexion du moteur coupée après deux fragments | 5 | 5 | 5 `error`, `UNAVAILABLE` | 5 |

Aucun de ces flux ne finit par `done`, et un appel par demande : aucune répétition.

### Départ du client

Le moteur espace ses fragments de 1 500 ms ; le client ferme la connexion après le premier. La demande suivante de la même application est servie sans attente (0 ms dans la file) : la place est rendue sans attendre la fin de la sortie.

## Ollama lancé par le banc

Le banc démarre son propre `ollama serve` sur `127.0.0.1:11500`, version 0.40.25, avec `OLLAMA_NO_CLOUD=1` et les poids déjà présents sur le poste ; il ne télécharge rien et arrête ce processus à la fin. Modèle `granite4:7b-a1b-h`, déjà chargé par la passerelle avant la série ; sortie de 400 jetons au plus. Douze demandes par série, une par article. L'Ollama natif du poste n'est pas mesuré : la passerelle le refuse par 503 ([rapport H-32](../h32/rapport.md#ollama-du-poste)).

| Série | Demandes | Servies | Premier fragment, médiane | Premier fragment, p95 | Durée totale, médiane | Durée totale, p95 | Fragments, médiane | Longueur médiane de la sortie |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Flux, seul | 12 | 12 | 207,7 ms | 435,9 ms | 819,7 ms | 1 223,6 ms | 97 | 386 points de code |
| Flux, charge mixte | 12 | 12 | 218,9 ms | 225,5 ms | 795,6 ms | 1 058,0 ms | 97 | 386 points de code |
| Réponse entière, seule | 12 | 12 | — | — | 670,8 ms | 932,0 ms | — | 386 points de code |

Le p95 de douze demandes est leur maximum. Sous charge mixte, ARGOS reçoit 35 résumés et 723 refus `BUSY`, et aucune autre issue. L'attente d'un flux dans la file n'est pas isolée de sa durée jusqu'au premier fragment : `Non déterminé`. Preuve nécessaire : la durée d'attente du journal de la passerelle, relevée par flux.

La médiane du flux, seul, dépasse de 148,9 ms celle de la réponse entière des mêmes conversations. La cause est **indéterminée** : les deux séries se suivent, une fois chacune, et ces données ne décomposent pas la durée du flux. La médiane du premier fragment est inférieure de 463,1 ms à celle de la réponse entière. Le script présent relève chaque étape d'un flux : ouverture, premier fragment, suite des fragments, événement final, fermeture ; ce relevé reste à faire sur moteur réel ([séries à rejouer](../README.md#séries-réelles-à-rejouer)). Il donnera la durée de chaque étape, pas la cause de l'écart : la réponse entière n'est pas décomposée.

**Départ du client** : après un départ au premier fragment, la demande suivante est servie sans attente (0 ms dans la file).

### Échéance de 30 s

| Flux mesurés | Arrêtés à l'échéance | Durée totale maximale | Verdict |
| --- | --- | --- | --- |
| 24 | 0 | 1 223,6 ms | Suffisante pour cette série |

L'échéance de la demande borne le flux entier ([ARCH-008](../../architecture/adr/ARCH-008-isolation-des-applications.md)). Elle reste **indéterminée** pour un flux dont le modèle est à charger, pour une sortie au-delà de 400 jetons et pour un poste sans GPU : aucune de ces séries n'est exécutée.

## Limites

- **Qualité des sorties** : indéterminée. Aucune sortie n'est conservée ni jugée.
- **Second modèle** : indéterminé. Résumés et générations appellent le même modèle ; le coût d'un modèle évincé puis rechargé pendant un flux n'est pas mesuré ([R-16](../../architecture/risks/register.md#r-16), [R-17](../../architecture/risks/register.md#r-17)).
- **Conversation longue** : indéterminée. Trois tours par demande ; la durée jusqu'au premier fragment d'une conversation proche de 12 000 points de code n'est pas mesurée.
- **Pannes et refus sur Ollama** : indéterminés sur moteur réel ; prouvés sur faux moteur par `InteractiveGenerationContractTest` et mesurés sur moteur simulé.
- **Profil `EMBEDDED`** : indéterminé sur moteur réel.
- **Consignes réelles** : les consignes d'ARGOS et de JARVIS ne sont pas utilisées.
- **Une exécution** par série ; les durées dépendent des autres services du poste.

# Design

## Context

Besoin : `proposal.md`. Invariant de lecture et d'écriture : `docs/etude/integration.md`. [Existant vérifié] Les clients appellent `POST /api/embed` ; MINOS demande la troncature et JARVIS ignore en silence un vecteur manquant. [Existant vérifié] À modèle, dimension et normalisation égaux, Ollama 0.12.6 et 0.32.0 produisent des espaces différents pour trois modèles sur quatre, et aucun condensé du modèle ne change ([comparaison entre versions](../../../docs/benchmarks/m2/signature-vectorielle.md)).

## Goals / Non-Goals

**Goals:** rendre une incompatibilité visible avant écriture.

**Non-Goals:** juger la pertinence d'une recherche.

## Composants et contrats

[Proposition] Le contrat est décrit dans [`contrat/vectors.yaml`](contrat/vectors.yaml), avec ses [exemples valides et invalides](contrat/exemples.json). La tâche 2.1 le fusionne dans `docs/api/heimdall.yaml` après H-04 ; `POST /v1/summaries` ne change pas.

| Élément | Contenu |
| --- | --- |
| Opération | `POST /v1/vectors`, jeton Bearer de l'application |
| Demande | `texts` : 1 à 32 textes non blancs de 12 000 caractères au plus ; corps de 262 144 octets au plus ; aucune autre propriété |
| Réponse 200 | `requestId`, `signature`, `vectors` dans l'ordre des textes |
| Erreur | `requestId`, `code`, et `textIndex` pour `CONTEXT_LIMIT` seulement |

### Signature

| Champ | Contenu | Change quand |
| --- | --- | --- |
| `format` | `1`, version de la composition | un champ entre dans la signature ou en sort |
| `model` | `sha256` du manifeste du modèle (`digest` de `/api/tags`) | les poids, le gabarit, les paramètres ou la licence du modèle changent |
| `dimension` | nombre de composantes | le modèle change de taille de sortie |
| `normalization` | `l2` : vecteurs de norme 1 | le service rend d'autres normes |
| `preparation` | `raw-1` : le service transmet le texte tel qu'il l'a reçu | le service ajoute un préfixe, rogne ou normalise |
| `engine` | version de référence du moteur, par exemple `ollama/0.32.0` | le moteur passe à une version non qualifiée équivalente |
| `id` | `sha256` des six champs précédents | l'un d'eux change |

`id` se calcule sur le texte UTF-8 formé de six lignes terminées par `\n`, dans cet ordre : `format=1`, `model=sha256:…`, `dimension=…`, `normalization=l2`, `preparation=raw-1`, `engine=ollama/…`. L'exemple de réponse du contrat donne un `id` calculé ainsi. Le client compare `id` et conserve les autres champs pour expliquer une différence.

Le découpage et la distance appartiennent à l'index du client : il les ajoute à sa propre signature ([DATA-001](../../../docs/architecture/adr/DATA-001-compatibilite-vectorielle.md), proposé). Le préfixe de tâche qu'attendent certains modèles fait partie du texte envoyé : il relève de la même signature d'index.

### Erreurs

Statuts, codes et conditions : [`contrat/vectors.yaml`](contrat/vectors.yaml). Les codes sont ceux du contrat des résumés ; `textIndex` est le seul ajout, sur un schéma propre aux vecteurs.

## Flux et états

### Que se passe-t-il quand le modèle change ?

Portée : cible · Exigences : VEC-02, VEC-03, VEC-04

```mermaid
sequenceDiagram
    participant C as Application
    participant H as HEIMDALL
    participant O as Ollama
    C->>H: lot de textes
    H->>O: lire le condensé du modèle et la version
    H->>O: vecteurs du lot, troncature interdite
    alt un texte dépasse le contexte
        O-->>H: erreur sans position
        H->>O: soumettre les textes un à un, dans l'ordre
        H-->>C: 422 CONTEXT_LIMIT et position
    else vecteurs rendus
        O-->>H: vecteurs
        H->>O: relire le condensé et la version
        H->>H: contrôler condensé, version, nombre, dimension, finitude et norme
        H-->>C: vecteurs et signature
        alt id égal à celui de l'index
            C->>C: lire ou écrire
        else id différent
            C->>C: refuser avant toute écriture
        end
    end
```

Le service annonce la signature ; l'application décide, car elle seule possède l'index.

## Decisions

- **D1 — Signature dans la réponse, comparée par le client.** Écarté : signature attendue dans la demande, qui ferait porter au service l'état des index.
- **D2 — Condensé du manifeste**, pas le nom : une étiquette peut désigner un autre contenu demain. Il couvre les poids, le gabarit et les paramètres. Écarté : condensé des seuls poids, qui laisserait passer un changement de paramètre dont l'effet sur les vecteurs n'est pas mesuré. Coût accepté : un changement de licence seul impose aussi une réindexation. Le service le lit avant et après l'inférence : un modèle remplacé sous la même étiquette fait échouer le lot (503).
- **D3 — `truncate=false`** vers Ollama, pour transformer un dépassement en erreur.
- **D4 — Refus du lot entier** plutôt qu'un résultat partiel : un décalage entre textes et vecteurs ne se voit pas.
- **D5 — Chemin `/v1/vectors`.** Écarté : `/v1/embeddings`, qui est aussi le chemin de l'API compatible OpenAI d'Ollama et laisse croire à une façade générique ([ARCH-002](../../../docs/architecture/adr/ARCH-002-frontiere-entre-metier-et-inference.md), proposé).
- **D6 — Un seul appel au moteur par lot ; position cherchée après l'erreur.** Le moteur ne dit pas quel texte dépasse. Les textes sont alors soumis un à un, sous la même place d'admission et la même échéance, et aucun vecteur de ce passage n'est rendu. Le dépassement se reconnaît aux statuts 400 et 413 et aux deux libellés relevés ; un autre refus 400 ou 413 donne 502. Écarté : un appel par texte pour chaque lot, qui multiplie les appels en régime normal. Écarté : compter les jetons dans le service, qui dupliquerait le découpage en jetons de chaque modèle.
- **D7 — La version de référence du moteur entre dans la signature.** La politique du serveur liste, par modèle, les versions qualifiées équivalentes à une référence ; 0.32.0 et 0.40.21 le sont pour les quatre modèles mesurés. Une version absente de la liste porte son propre numéro : l'`id` change et l'application bloque avant d'écrire. Elle rejoint la liste après comparaison de vecteurs témoins : cosinus d'au moins 0,999 pour chaque texte, à matériel égal, témoins longs et NFD compris. Cette qualification est manuelle, avec le script de la mesure. Écarté pour commencer : des témoins rejoués par la passerelle au démarrage, qui demandent du code et des vecteurs de référence à conserver. Écarté : ignorer la version du moteur, qui déclare compatibles des espaces différents. Écarté : la version exacte, qui impose une réindexation à chaque mise à jour, même sans effet. Écarté : un condensé de vecteurs témoins, instable d'un matériel à l'autre. Le matériel (GPU ou processeur) n'entre pas dans la signature : son écart reste au niveau du bruit mesuré.

## Sécurité et confidentialité

Les textes peuvent contenir du code ou des documents privés : mêmes règles que les résumés, aucun contenu journalisé, boucle locale seulement, moteur démarré avec `OLLAMA_NO_CLOUD=1` (SEC-001, proposé). Une politique absente ou illisible, qui fixe le modèle et les versions de moteur équivalentes, refuse la demande. Un vecteur permet de retrouver une partie de son texte : il n'entre ni dans un journal ni dans un rapport.

## Concurrence et admission

Un lot occupe une place d'admission, y compris la recherche de position. [Proposition] 32 textes correspondent au lot de JARVIS (`docs/etude/integration.md`) et 12 000 caractères à la borne des résumés. Trente-deux textes à la borne dépassent 262 144 octets : la borne du corps s'applique la première, avec un 413. **Hypothèse à valider** : la borne du corps et le nombre de textes tiennent sous l'échéance de 30 s ; preuve nécessaire, la durée d'un lot maximal mesurée à la tâche 3.2.

## Observabilité

Nombre de textes, dimension, `id` de signature, durée et issue. Jamais de texte ni de vecteur.

## Vérification

| Exigence | Preuve |
| --- | --- |
| VEC-01 | Test de contrat sur moteur simulé : ordre, nombre, doublons |
| VEC-02 | Moteur simulé : vecteur manquant, dimension différente, valeur non finie, norme différente de 1 |
| VEC-03 | Test avec deux condensés de même dimension et avec une version de moteur non listée, puis deux modèles réels (T08) |
| VEC-04 | Moteur simulé qui refuse un texte ; essai réel avec un texte plus long que le contexte |
| VEC-05 | Exemples invalides du contrat et test sans inférence |

Corpus : synthétique, avec accents, doublons, texte long et cas limites.

## Migration Plan

Nouvelle opération, sans effet sur les résumés. Avant de servir un index réel, qualifier la version d'Ollama déployée : Ollama 0.40.22 sous Windows n'est pas comparé aux versions mesurées. Retour : désactiver l'opération ; chaque application garde son fournisseur direct et son index.

## Risks / Trade-offs

- [Une mise à jour d'Ollama bloque lectures et écritures tant qu'elle n'est pas qualifiée] → qualifier avant de mettre à jour ; le blocage est préféré à une recherche fausse.
- [Des témoins qui ne couvrent pas le cas divergent] → témoins longs et NFD ; un écart non couvert reste possible.
- [Deux constructions d'une même version, Windows et image Linux, diffèrent] → non mesuré ; qualifier la construction déployée.
- [La limite de contexte appliquée change avec la version] → `bge-m3` passe de 4 096 à 2 048 jetons ; la borne de 12 000 caractères du contrat dépasse ces limites, et le 422 reste la réponse au texte trop long.
- [MINOS demande aujourd'hui la troncature] → un texte accepté par son appel direct est refusé par HEIMDALL ; à traiter dans `qualification-minos`.
- [Lots trop gros] → borne mesurée, refus explicite.
- [Recherche de position coûteuse] → bornée à 32 appels, seulement après une erreur.

## Open Questions

- [Question] Quel modèle pour chaque application ? La politique du serveur le fixe ; JARVIS utilise `nomic-embed-text`, ARIANE `bge-m3` (`docs/etude/integration.md`).

# Design

## Context

Motivation : `proposal.md`. Protocole de référence : `docs/etude/validation.md`, grille : `docs/etude/comparatif.md`. [Existant vérifié] Une instance Ollama personnelle écoute sur `127.0.0.1:11434` ; elle ne doit être ni arrêtée ni reconfigurée. Le poste dispose de Node.js, Java 21, Maven, uv et Docker (`docs/benchmarks/m0/manifest.json`).

## Goals / Non-Goals

**Goals:** des mesures comparables, rejouables par série, dont chaque chiffre remonte à une ligne brute.

**Non-Goals:** qualité de production du prototype, réglage fin de chaque produit, mesure du NAS.

## Composants et contrats

| Composant | Emplacement | Responsabilité |
|---|---|---|
| Corpus et prompt | `benchmarks/corpus/`, `benchmarks/prompts/` | données synthétiques gelées (EVAL-01) |
| Simulateur | `benchmarks/src/simulator.mjs` | API Ollama et OpenAI minimales, délais, pannes, compteurs, empreinte des messages (EVAL-03, EVAL-08) |
| Banc | `benchmarks/src/` | lancement des candidats, charge, échantillonnage des ressources, reprise (EVAL-04, EVAL-07) |
| Synthèse | `benchmarks/src/report.mjs` | CSV, JSON, Markdown (EVAL-05, EVAL-06) |
| Candidats | `benchmarks/candidates/` | versions et configurations épinglées |
| Prototype | `prototypes/quarkus-gateway/` | `POST /v1/summaries`, admission bornée, politique locale |

Chaque candidat garde son propre contrat d'entrée : API Ollama pour le témoin, API compatible OpenAI pour LiteLLM et Portkey, contrat HEIMDALL pour le prototype. Le banc traduit la même demande logique ; le simulateur compare ce qui arrive au moteur.

## Flux et états

### Comment une demande est-elle mesurée ?

Portée : cible M0 · Exigences : EVAL-03, EVAL-04, EVAL-08

```mermaid
sequenceDiagram
    participant B as Banc
    participant C as Candidat
    participant M as Moteur (simulé ou Ollama dédié)
    B->>C: demande i, horloge de départ
    alt refus du candidat
        C-->>B: 401, 403 ou 429
    else demande admise
        C->>M: message équivalent
        M-->>C: réponse et durées du moteur
        C-->>B: réponse utile
    end
    B->>B: écrire une ligne brute sans contenu
```

Le temps fournisseur vient du moteur quand le candidat le restitue ; sinon la cellule reste vide. Un temps au premier jeton n'est jamais déduit d'une réponse non diffusée.

### Que devient une série interrompue ?

Portée : cible M0 · Exigences : EVAL-07

```mermaid
stateDiagram-v2
    [*] --> EnCours
    EnCours --> Terminee: dernière ligne écrite
    EnCours --> Interrompue: arrêt demandé ou panne
    Interrompue --> EnCours: reprise, série rejouée
    Terminee --> [*]
```

Une série est écrite dans un fichier temporaire puis renommée : seul un fichier final compte comme terminé.

## Decisions

- **D1 — Un moteur Ollama dédié** sur `127.0.0.1:11500`, avec `OLLAMA_NO_CLOUD=1`, `OLLAMA_NUM_PARALLEL=1`, `OLLAMA_MAX_LOADED_MODELS=1` et `OLLAMA_NOPRUNE=1`, qui lit les poids déjà présents. Alternative écartée : reconfigurer l'instance personnelle.
- **D2 — Modèle `granite4:7b-a1b-h`** (Apache-2.0, Q4_K_M), déjà présent et sans mode de raisonnement à neutraliser à travers chaque proxy. Alternatives : `qwen3` (raisonnement actif par défaut), `gemma3:12b` (conditions Gemma, 8 Go).
- **D3 — Banc en Node.js sans dépendance.** Le même exécutable sert aux contrôles de fondation et fonctionne sous Windows et Linux.
- **D4 — Boucle fermée avec barrière.** Chaque client envoie sa demande suivante dès la fin de la précédente. Les demandes sont réparties d'avance entre les clients. Un refus compte comme un échec et n'est pas rejoué. Le surcoût n'est calculé qu'à nombre de succès égal au témoin.
- **D5 — Deux profils.** Le simulateur à délai fixe isole le surcoût de la passerelle ; le moteur réel mesure l'usage.
- **D6 — Client HTTP du JDK dans le prototype**, pas Quarkus LangChain4j : une seule opération non diffusée, sans outil ni mémoire. LangChain4j redevient pertinent si plusieurs fournisseurs sont retenus.

Décisions structurantes : ARCH-001 (accepté, Ollama direct) et SEC-001 (proposé).

## Sécurité et confidentialité

Cibles limitées à la boucle locale (EVAL-11). Jetons générés à chaque campagne et transmis par variable d'environnement. Les lignes brutes portent des durées, des statuts et des identifiants de cas. La fidélité est calculée en mémoire ; seul le nombre de faits reconnus est persisté.

## Concurrence et admission

Le moteur traite une demande à la fois. Le prototype applique une active, quatre en file, attente maximale configurable (2 s dans `openspec/changes/resume-local/design.md`). La recette vérifie ces bornes ; la campagne relève les refus qu'elles produisent.

## Observabilité

Mémoire résidente et CPU de l'arbre de processus du candidat, hors moteur ; mémoire GPU globale par `nvidia-smi`. La mémoire GPU inclut les applications du poste : seule la différence avec le repos est interprétable.

## Vérification

| Exigences | Preuve |
|---|---|
| EVAL-01 à EVAL-07, EVAL-10, EVAL-11 | `node --test "benchmarks/tests/*.test.mjs"` |
| EVAL-08, EVAL-09 | `docs/benchmarks/m0/controls.json` |
| Mesures | `docs/benchmarks/m0/` |

La fidélité automatique recherche les faits annotés par expressions ; l'absence d'invention critique exige un jugement humain.

## Migration Plan

Rien n'est déployé. Retour : supprimer `.cache/` et `benchmarks/work/`, arrêter les processus lancés par le banc. Les applications clientes continuent d'appeler leur fournisseur direct.

## Risks / Trade-offs

- [Poste partagé] → charge et VRAM au repos consignées, ordre des candidats permuté.
- [Temps fournisseur masqué par un proxy] → profil simulé à délai connu.
- [Corpus court] → conclusions limitées à un résumé local en français.

## Open Questions

- Quel taux horaire et quel tarif d'électricité appliquer au calcul de coût de `docs/etude/comparatif.md` ?

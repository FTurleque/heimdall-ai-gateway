# Design

## Context

Besoin : `proposal.md`. Invariant de lecture et d'écriture : `docs/etude/integration.md`. [Existant vérifié] Les clients appellent `POST /api/embed` ; MINOS demande la troncature et JARVIS ignore en silence un vecteur manquant.

## Goals / Non-Goals

**Goals:** rendre une incompatibilité visible avant écriture.

**Non-Goals:** juger la pertinence d'une recherche.

## Composants et contrats

| Élément | Contenu |
| --- | --- |
| Demande | Liste de textes ; ni modèle, ni URL, ni dimension |
| Réponse | Vecteurs, dimension, signature |
| Signature | Empreinte du modèle, dimension, normalisation, préparation des entrées, version du format |

Le découpage et la distance appartiennent à l'index du client : il les ajoute à sa propre signature (DATA-001, proposé). Erreurs : codes existants du contrat.

## Flux et états

### Que se passe-t-il quand le modèle change ?

Portée : cible · Exigences : VEC-03

```mermaid
sequenceDiagram
    participant C as Application
    participant H as HEIMDALL
    participant O as Ollama
    C->>H: lot de textes
    H->>O: vecteurs, troncature interdite
    O-->>H: vecteurs
    H->>H: contrôler nombre, dimension, valeurs finies
    H-->>C: vecteurs et signature
    alt signature égale à celle de l'index
        C->>C: lire ou écrire
    else signature différente
        C->>C: refuser avant toute écriture
    end
```

Le service annonce la signature ; l'application décide, car elle seule possède l'index.

## Decisions

- **D1 — Signature dans la réponse, comparée par le client.** Écarté : signature attendue dans la demande, qui ferait porter au service l'état des index.
- **D2 — Empreinte immuable du modèle**, pas son nom : une étiquette peut désigner un autre contenu demain.
- **D3 — `truncate=false`** vers Ollama, pour transformer un dépassement en erreur.
- **D4 — Refus du lot entier** plutôt qu'un résultat partiel : un décalage entre textes et vecteurs ne se voit pas.

## Sécurité et confidentialité

Les textes peuvent contenir du code ou des documents privés : mêmes règles que les résumés, aucun contenu journalisé, boucle locale seulement (SEC-001, proposé).

## Concurrence et admission

Un lot occupe une place d'admission. La taille maximale du lot se fixe par la mesure, sinon un client monopolise le moteur.

## Observabilité

Nombre de textes, dimension, durée et issue. Jamais de vecteur : il peut révéler le texte.

## Vérification

| Exigence | Preuve |
| --- | --- |
| VEC-01, VEC-02, VEC-04, VEC-05 | Tests de contrat sur moteur simulé |
| VEC-03 | Test avec deux empreintes de même dimension, puis deux modèles réels |

Corpus : synthétique, avec accents, doublons, texte long et cas limites.

## Migration Plan

Nouvelle opération, sans effet sur les résumés. Retour : désactiver l'opération ; chaque application garde son fournisseur direct et son index.

## Risks / Trade-offs

- [Résultats différents à modèle égal selon la version du moteur] → comparer les vecteurs avant et après mise à jour du moteur.
- [Lots trop gros] → borne mesurée, refus explicite.

## Open Questions

- [Question] Chemin de l'opération : `/v1/embeddings` est le candidat naturel, mais laisse croire à une compatibilité OpenAI.
- [Question] La version du moteur entre-t-elle dans la signature ? Répondre par une comparaison de vecteurs entre deux versions.

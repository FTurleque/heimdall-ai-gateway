# Design

## Context

Besoin : `proposal.md`. Le moteur traite une demande à la fois dans le réglage mesuré ; à six clients, le p95 passe de 2,1 s à 9,3 s (`docs/benchmarks/m0/rapport-m0.md`).

## Goals / Non-Goals

**Goals:** équité entre applications, refus compréhensible.

**Non-Goals:** augmenter le débit du moteur.

## Composants et contrats

| Bloc | Responsabilité |
| --- | --- |
| Politique par application | Quota et taille de file, lus dans la configuration du serveur |
| Admission | Une file par application, tour de rôle, retrait des demandes annulées ou expirées |
| Compteurs | Demandes admises et refusées, par application et par motif |

Codes 429 : `BUSY` existe ; un code propre au quota s'ajoute au contrat.

## Flux et états

### Quelle demande est servie ensuite ?

Portée : cible · Exigences : ISO-01, ISO-02, ISO-03

```mermaid
flowchart TD
    D["Demande authentifiée"] --> Q{"Quota restant ?"}
    Q -->|Non| RQ["429, quota épuisé"]
    Q -->|Oui| F{"File de l'application pleine ?"}
    F -->|Oui| RF["429, file pleine"]
    F -->|Non| E["En attente dans sa file"]
    E --> T["Tour de rôle entre files non vides"]
    T --> M["Moteur"]
```

Le quota se vérifie avant l'attente : une demande refusée n'occupe jamais une place.

## Decisions

- **D1 — Tour de rôle simple**, sans poids. Écarté : pondération par application, sans besoin mesuré.
- **D2 — Quota compté en demandes admises.** Écarté : jetons du moteur, connus seulement après l'inférence.
- **D3 — Compteurs en mémoire**, remis à zéro au redémarrage. [Proposition] Suffisant en local et gratuit ; `acces-distant` impose un stockage durable pour l'argent.

## Sécurité et confidentialité

L'application vient du jeton, jamais du corps. Un refus ne dit rien des autres applications.

## Concurrence et admission

Le total en attente est la somme des files : le borner aussi, pour garder une attente maximale annoncée. La valeur vient d'une mesure à charge mixte.

## Observabilité

Étiquettes : alias de l'application, motif. Jamais de texte ni d'identifiant de demande.

## Vérification

| Exigence | Preuve |
| --- | --- |
| ISO-01, ISO-04 | Test de contrat à deux jetons sur moteur simulé |
| ISO-02, ISO-03 | Test à horloge et moteur simulés, puis charge mixte du banc |

PIT sur l'admission : aucune mutation qui supprime un refus ne survit.

## Migration Plan

Configurer quota et file de chaque application, puis activer. Retour : rétablir la file commune par configuration, ou le fournisseur direct de chaque application.

## Risks / Trade-offs

- [Quota perdu au redémarrage] → accepté en local, documenté.
- [Files trop courtes] → mesurer avant de fixer, comme pour l'attente de 2 s jugée trop courte en M0.

## Open Questions

- [Question] Quel quota et quelle période par application ? Réponse par le relevé d'usage qui précède l'ADR.
- [Question] Quel nom pour le code de quota épuisé ?

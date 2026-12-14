# Design

## Context

Profil facultatif décrit dans `docs/etude/exploitation.md`. Les mesures de M0 viennent d'un PC avec GPU et ne se transposent pas.

## Goals / Non-Goals

**Goals:** une décision fondée sur des mesures.

**Non-Goals:** rendre ce profil obligatoire.

## Composants et contrats

Banc existant (`benchmarks/`), passerelle en conteneur, moteur simulé puis réel. Aucun contrat modifié.

## Flux et états

### Quand abandonner ce profil ?

Portée : cible

```mermaid
flowchart TD
    A["Relever mémoire, charge et espace libres"] --> B{"Passerelle avec moteur simulé acceptable ?"}
    B -->|Non| X["Abandonner et consigner"]
    B -->|Oui| C["Petit modèle, mémoire bornée"]
    C --> D{"Pagination, ou services du NAS ralentis ?"}
    D -->|Oui| X
    D -->|Non| E{"Latence compatible avec ARGOS ?"}
    E -->|Non| X
    E -->|Oui| F["Proposer un ADR de déploiement"]
```

L'abandon est un résultat valable, pas un échec du changement.

## Decisions

- **D1 — Moteur simulé d'abord** : il isole le coût de la passerelle.
- **D2 — Mémoire bornée par le conteneur**, pour protéger les autres services.
- **D3 — PC éteint pendant l'essai** : sinon le profil n'apporte rien.

## Sécurité et confidentialité

Aucun port du moteur publié. Corpus synthétique seulement. Un accès depuis le réseau local demanderait chiffrement et authentification : hors de ce changement.

## Concurrence et admission

Un client, une demande active : la capacité du NAS ne justifie pas davantage avant mesure.

## Observabilité

Mémoire, processeur et latence des services du NAS, avant, pendant et après.

## Vérification

Rapport de mesure avec machine, versions et limites. Une mesure absente reste marquée absente.

## Migration Plan

Rien ne reste installé : supprimer conteneurs, images et poids ajoutés par l'essai. Les clients gardent leur fournisseur direct.

## Risks / Trade-offs

- [NAS en service] → essai sur un créneau choisi par le propriétaire, arrêt immédiat en cas de pagination.

## Open Questions

- [Question] Quelle latence ARGOS accepte-t-il pour un résumé produit la nuit ? Son délai actuel est de 60 s.

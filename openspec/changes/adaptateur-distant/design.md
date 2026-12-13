# Design

## Context

Règles de destination et de budget : `openspec/changes/acces-distant/`.

## Goals / Non-Goals

**Goals:** un fournisseur, une tâche, une facture qui concorde.

**Non-Goals:** généraliser à plusieurs fournisseurs.

## Composants et contrats

Un adaptateur derrière le même port que le moteur local ; un fichier de tarif versionné ; une commande de rapprochement.

## Flux et états

### Qui peut arrêter une demande distante ?

Portée : cible · Exigences : RMT-01, RMT-02, RMT-03

```mermaid
sequenceDiagram
    participant C as Application
    participant H as HEIMDALL
    participant R as Registre de budget
    participant F as Fournisseur distant
    C->>H: demande
    H->>H: politique et tarif connus ?
    H->>R: réserver le coût maximal
    alt refus
        H-->>C: erreur stable, aucun envoi
    else réservé
        H->>F: demande bornée
        F-->>H: réponse et consommation
        H->>R: régulariser au coût réel
        H-->>C: résultat
    end
```

Politique, tarif et budget se vérifient tous avant l'envoi.

## Decisions

- **D1 — Choix du fournisseur par ADR**, avec trois critères éliminatoires : absence d'entraînement sur les données, durée de conservation connue, plafond de dépense côté fournisseur.
- **D2 — Plafond des deux côtés** : le registre local et celui du compte. Une erreur du premier reste limitée par le second.
- **D3 — Rapprocher sans corriger** : un écart est un incident à comprendre.

## Sécurité et confidentialité

Clé lue dans l'environnement, limitée à ce projet et révocable. Aucune donnée privée avant la fin de la qualification.

## Concurrence et admission

Une demande à la fois pendant la qualification.

## Observabilité

Dépense par application, modèle et version de tarif ; écarts du rapprochement.

## Vérification

| Exigence | Preuve |
| --- | --- |
| RMT-01, RMT-02, RMT-03, RMT-05 | Tests de contrat sur fournisseur simulé |
| RMT-04 | Rapprochement d'une campagne réelle, sur corpus synthétique |

La campagne réelle dépense de l'argent : le propriétaire en fixe le montant et la lance.

## Migration Plan

Activer une seule règle, pour une application et une tâche. Retour : désactiver la route, révoquer la clé, rapprocher les dernières dépenses ; le traitement local et les fournisseurs directs continuent.

## Risks / Trade-offs

- [Tarif modifié par le fournisseur] → plafond du compte et rapprochement.
- [Conditions modifiées] → relecture datée avant chaque renouvellement.

## Open Questions

- [Question] Quelle tâche justifie un modèle distant ? Sans réponse, ce changement n'a pas lieu d'être.

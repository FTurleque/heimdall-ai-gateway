# Design

## Context

Règle de destination : SEC-001, dont la partie M3 est proposée. [Existant vérifié] Le prototype ne stocke rien ; un budget en argent impose une mémoire durable.

## Goals / Non-Goals

**Goals:** aucune donnée ni aucune dépense sans décision préalable.

**Non-Goals:** choisir un fournisseur.

## Composants et contrats

| Bloc | Responsabilité |
| --- | --- |
| Politique de destination | Quatre éléments exigés, refus par défaut |
| Registre de budget | Réserver, régulariser, libérer, conserver |
| Fournisseur simulé | Coût connu, réponse perdue, livraison répétée |

## Flux et états

### Que devient l'argent réservé ?

Portée : cible · Exigences : BUD-01, BUD-02, BUD-03

```mermaid
stateDiagram-v2
    [*] --> Reservee: budget suffisant
    Reservee --> Regularisee: résultat reçu, coût réel
    Reservee --> Liberee: échec certain avant envoi
    Reservee --> ARapprocher: issue inconnue
    ARapprocher --> Regularisee: coût confirmé
    ARapprocher --> Liberee: absence de coût confirmée
    Regularisee --> [*]
    Liberee --> [*]
```

Un doute garde l'argent réservé : un refus de trop vaut mieux qu'une dépense de trop.

## Decisions

- **D1 — Refus par défaut**, sans règle implicite (SEC-001, partie M3 proposée).
- **D2 — Réserver le coût maximal**, puis corriger. Écarté : compter après coup, qui laisse deux demandes simultanées dépasser le budget.
- **D3 — Route fixée avant l'appel au moteur.** Une panne ne la change pas : le repli distant n'a pas de chemin dans le code.
- **D4 — Stockage du registre par ADR**, déjà annoncé dans `docs/architecture/arc42/09-decisions.md`.

## Sécurité et confidentialité

La catégorie de données vient de la politique du serveur : une application ne peut pas déclarer elle-même ses données non confidentielles. Aucune clé de fournisseur n'existe dans ce changement.

## Concurrence et admission

Réservation atomique : deux demandes simultanées ne voient jamais le même solde. Vérification par test concurrent répété.

## Observabilité

Budget consommé, réservé et à rapprocher, par application et fournisseur. Aucun contenu.

## Vérification

| Exigence | Preuve |
| --- | --- |
| DST-01 à DST-03 | Tests de contrat, fournisseur simulé, connexions externes observées |
| BUD-01, BUD-02 | Test concurrent, mutation ciblée sur la réservation |
| BUD-03, BUD-04 | Réponse perdue et arrêt brutal simulés |

## Migration Plan

Livrer avec toutes les routes distantes désactivées. Retour : désactiver les routes ; le traitement local et les fournisseurs directs ne dépendent pas du registre.

## Risks / Trade-offs

- [Registre indisponible] → refuser le distant, garder le local.
- [Réservations oubliées] → liste à rapprocher, jamais libérée par simple délai.

## Open Questions

- [Question] Quel stockage ? Objet d'un ADR.
- [Question] Budget par jour, par mois, ou les deux ? Décision du propriétaire.

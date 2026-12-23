# Design

## Context

Besoin et preuves : `proposal.md`. ARCH-004 (accepté) place les règles dans `domain` ou `application`, et la borne sur les octets reçus dans `rest`. `OversizedBody` répond déjà 413 avec le corps du contrat quand la longueur annoncée dépasse la limite du serveur.

## Goals / Non-Goals

**Goals:** un seul chemin de lecture et de refus ; une charge bornée avant autorisation ; un contrat qui dit ce qu'un client observera sur processeur.

**Non-Goals:** accélérer un lot ou qualifier un profil sans GPU.

## Composants et contrats

| Élément | Changement |
| --- | --- |
| `domain/SummaryFailure` | Renommé `GatewayFailure` ; codes et statuts inchangés |
| `rest` | Une classe commune reçoit la demande : identifiant, annulation, autorisation, refus, journal ; `HttpSupport` lit un objet JSON strict sous une borne |
| `SummaryResource`, `VectorResource` | Gardent leur borne, leur entrée, leur réponse et leur ligne de journal |
| `application.properties` | Limite de 256K, délais de lecture et d'inactivité |
| `docs/api/heimdall.yaml` | Descriptions de 413 et 504, profil qualifié des vecteurs |

## Flux et états

### Où une demande s'arrête-t-elle avant l'admission ?

Portée : cible · Exigences : ENT-01, ENT-02

```mermaid
flowchart TD
    D["Connexion"] --> L{"Longueur annoncée au-delà de 262 144 octets ?"}
    L -->|Oui| T["413 TOO_LARGE"]
    T -->|Plus de 4 Mio envoyés| F
    L -->|Non| R{"Corps reçu dans le délai de lecture ?"}
    R -->|Non| F["Connexion fermée"]
    R -->|Oui| A{"Jeton et opération autorisés ?"}
    A -->|Non| X["401 ou 403"]
    A -->|Oui| B{"Borne de l'opération et entrée valides ?"}
    B -->|Non| V["413 ou 400"]
    B -->|Oui| E["Admission"]
```

## Decisions

- **D1 — Un nouvel ADR (préfixe ARCH) réévalue ARCH-004**, au statut proposé, avant tout remaniement. Son numéro se prend au registre à la rédaction. Il compare au moins : garder un module et cinq paquets, découper en modules Maven. Le propriétaire tranche ; s'il choisit le découpage, les tâches 2.1 et 2.2 sont revues. ARCH-004 ne se réécrit pas.
- **D2 — Composition, pas de ressource abstraite.** Écarté : une classe mère JAX-RS, qui cacherait les annotations de chaque route.
- **D3 — Les bornes par opération restent des constantes de `rest`.** Elles font partie du contrat publié : les rendre configurables permettrait à un déploiement de le contredire. Un test les compare à `docs/api/heimdall.yaml`. Écarté : la liaison à `GatewayConfig` que propose l'audit.
- **D4 — Limite du serveur à 262 144 octets**, la plus grande borne du contrat.
- **D5 — Recherche de position inchangée.** Écarté : la dichotomie que propose l'audit. Elle réduit le nombre d'appels, pas les textes recalculés : pour un texte fautif en dernière position, 16 + 8 + 4 + 2 + 1 textes, soit autant qu'un lot. Le rapport établit que la durée suit ce volume. Le contrat annonce donc le 504 (VEC-06).
- **D6 — Le profil qualifié s'écrit dans le contrat et le guide d'intégration**, sans refus au démarrage : la passerelle ne sait pas si le moteur calcule sur GPU.
- **D7 — Un corps refusé se lit jusqu'à 4 Mio, puis la connexion est fermée.** Fermer sur des octets non lus fait perdre le 413 : la marge, 16 fois la plus grande borne du contrat, le laisse au client qui envoie tout son corps avant de lire. Écarté : lire jusqu'au délai, qui laisse absorber plusieurs gibioctets.
- **D8 — Une fermeture termine la connexion entière, HTTP/2 compris.** Écarté après essai : réinitialiser le seul flux. Avec Vert.x 4.5.36, Quarkus continue d'attendre le corps du flux réinitialisé, puis ferme la connexion à son propre délai de lecture.
- **D9 — Des délais incohérents arrêtent le démarrage**, comme les autres réglages invalides : le délai d'inactivité court pendant l'inférence.

## Sécurité et confidentialité

Le 413 anticipé ne dit rien de la validité d'un jeton. L'absence de limitation du débit entre au registre des risques comme risque accepté en boucle locale (SEC-001, accepté). Aucun corps refusé n'est journalisé.

## Concurrence et admission

Une connexion lente n'occupe pas de place d'admission : le corps est reçu avant `Admitter.admit`. Ce changement ne modifie ni la file ni les échéances.

## Observabilité

Les lignes de journal gardent leur format : un test les compare avant et après le remaniement. Une fermeture pour dépassement d'une borne de lecture ajoute une ligne `connection closed reason=…`, limitée à sa raison.

## Vérification

| Exigence | Preuve |
| --- | --- |
| ENT-01 | Tests de contrat à la borne et au-delà, sans jeton, compteur d'appels du moteur simulé |
| ENT-02 | Test avec un client TCP qui s'interrompt et un délai court ; test des deux côtés de la borne des délais |
| VEC-06 | `EmbedUseCaseTest` et test de contrat avec un moteur simulé lent |
| Remaniement | Tests de contrat existants inchangés, ArchUnit, PIT au seuil |

## Migration Plan

Renommage et factorisation d'abord, sans changement de comportement ; bornes ensuite. Retour : annuler le second lot. Retour au fournisseur direct : arrêter la passerelle et rétablir le fournisseur Ollama d'ARGOS (T10) ; aucun client ne dépend des vecteurs.

## Risks / Trade-offs

- [Le renommage touche presque tout le prototype] → un commit mécanique, sans autre changement.
- [Un envoi fragmenté au-delà de la limite reçoit un 413 sans corps, parfois perdu] → dette D-06, dont le seuil passe de 1 Mio à 256 Kio ; mettre à jour le registre et le contrat.
- [Délai de lecture trop court pour un client chargé] → valeur mesurée avec un lot de 262 144 octets.

## Open Questions

Aucune. Les délais viennent de la [mesure](../../../../docs/benchmarks/h25/rapport.md) : 10 s de lecture, 5 min d'inactivité. `quarkus.http.read-timeout` couvre un corps interrompu, mais s'applique à chaque attente d'octets : le filtre `BodyDeadline` étend la même valeur au corps entier.

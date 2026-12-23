# Proposal

## Why

L'opération vectorielle (H-12) s'est ajoutée à une décomposition écrite pour une seule opération, et la passerelle lit jusqu'à 1 Mio par demande avant de savoir qui parle. Source : audit du 19 décembre 2026 (commit `67ab1d2`, rapport hors dépôt).

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-PER-01 | Moyenne | Un lot maximal dure de 61 s à 233 s sur processeur seul, pour une échéance de 30 s, et au plus 6,6 s sur GPU (`docs/benchmarks/m2/essai-reel-vecteurs.md`) |
| AUD-PER-02 | Faible | Même essai, écart E2 : `EmbedUseCase.positionOfFirstOverflow` soumet les textes un à un ; sur processeur, l'échéance tombe avant la position et le client reçoit 504 au lieu de 422 |
| AUD-SEC-11 | Faible | `quarkus.http.limits.max-body-size=1M` alors que la plus grande borne du contrat est de 262 144 octets ; aucun délai de lecture réglé ; l'admission ne protège qu'après l'autorisation |
| AUD-ARC-05 | Faible | `SummaryResource` et `VectorResource` répètent la lecture JSON stricte, la borne d'octets, l'autorisation, la traduction des refus et le journal |
| AUD-ARC-04 | Faible | `SummaryFailure` porte les refus de toutes les opérations, dans les paquets `domain`, `application`, `ollama` et `rest` |
| AUD-ARC-10 | Faible | ARCH-004 (accepté) se remet en cause à « une deuxième opération » ; `POST /v1/vectors` existe et aucune réévaluation n'est écrite |

[Décision] AUD-PER-01 est tranché par le propriétaire le 18 décembre 2026, dans le rapport de l'essai : le profil qualifié pour les vecteurs a un GPU, le contrat garde 32 textes et 30 s, le processeur seul n'est pas qualifié. Ce changement publie cette décision là où un client la lit ; il ne la rouvre pas.

## What Changes

- Faire réévaluer ARCH-004 par un ADR proposé.
- Donner aux refus un nom commun aux opérations, et une seule implémentation à la lecture d'une demande.
- Abaisser la limite du serveur à 262 144 octets et fermer une connexion trop lente. **RUPTURE** limitée : un corps de 256 Kio à 1 Mio envoyé sans jeton reçoit 413 au lieu de 401, et le même corps envoyé par morceaux peut perdre le corps JSON de sa réponse.
- Annoncer dans le contrat le profil qualifié et le 504 possible pendant la recherche de position.

## Capabilities

### New Capabilities

- `request-intake` : borner ce qu'un client peut faire lire à la passerelle avant d'être reconnu — préfixe d'exigence `ENT`

### Modified Capabilities

- `local-embeddings` : ajout de VEC-06. La capacité vient du changement ouvert `contrat-vectoriel`, qui s'archive avant celui-ci

## Hors périmètre

- Borne de lot ou échéance propre au processeur seul : nouvelle décision du propriétaire.
- Limitation du débit et comptage des échecs d'authentification : risque accepté en boucle locale, écrit au registre.
- Quotas et files par application : `isolation-clients`.
- Règle ArchUnit entre `ollama` et `watchtower` (AUD-ARC-03, information) : l'ADR de la tâche 1.1 décrit les cinq paquets.

## Impact

- **Contrats et clients** : descriptions de 413 et 504 dans `docs/api/heimdall.yaml` ; aucun champ ni code nouveau ; ARGOS envoie moins de 64 Kio
- **ADR** : ARCH-004 (accepté) ; un nouvel ADR (préfixe ARCH) à rédiger au statut proposé ; DATA-001 (proposé)
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-25. Dépend de H-21 (mutation du code vectoriel) et de H-12
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`, `docs/etude/integration.md`

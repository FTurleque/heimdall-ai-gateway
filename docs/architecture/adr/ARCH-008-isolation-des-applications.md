---
id: ARCH-008
title: Isolation des applications
domain: architecture
rules: false
---

# Isolation des applications

## Context

La passerelle a une seule file, servie par ordre d'arrivée : un actif et quatre demandes en attente pour toutes les applications. Une application qui garde la file pleine fait refuser les autres ([R-06](../risks/register.md#r-06)).

[ARCH-003](ARCH-003-reprise-jusqu-a-m1.md) construit la passerelle jusqu'à la fin de M1 et n'ouvre pas H-11.

Faits établis :

- Le [relevé d'usage](../../benchmarks/m1/releve-usage.md) du 14 décembre 2026 compte 284 demandes d'ARGOS et aucune de MINOS ni de JARVIS. Aucun moteur ne sert deux applications.
- Le [relevé de partage](../../benchmarks/m2/releve-partage.md#7-clôture), validé le 23 décembre 2026, fixe le but : MINOS et JARVIS calculent leurs vecteurs à travers HEIMDALL. Leur charge est `Non déterminé`.

Le besoin est donc un partage décidé, pas un partage observé.

### Critères de décision

- Une application ne retarde pas les autres au-delà du traitement en cours.
- Une seule personne exploite le service.
- Une valeur non mesurée se change sans code.

Le premier critère prime.

### Alternatives

Analyse du 25 décembre 2026.

- **Attendre l'arrivée d'une deuxième application** — aucun coût immédiat, mais la première qualification de MINOS ou de JARVIS se ferait sur une file commune.
- **Files par application, sans quota** — suffit contre la famine ; une application en boucle garde le moteur occupé sans limite.
- **Tour de rôle pondéré** — aucun besoin mesuré de priorité.
- **Quota compté en jetons du moteur** — connu seulement après l'inférence.

## Decision

**Statut : Accepté (2026-12-25).** Décideur : propriétaire du projet.

Ouvrir H-11 (`isolation-clients`) et compléter ARCH-003 sur ce seul point.

- **File** : chaque application a la sienne, de quatre demandes au plus. Les files non vides sont servies à tour de rôle, une demande à la fois. Le total en attente est borné par la somme des files, et chaque attente par 10 s dans un total de 30 s.
- **Quota** : 600 demandes admises par heure et par application, résumés et lots de vecteurs confondus. L'heure s'ouvre à la première demande admise. Le compteur vit en mémoire et repart de zéro au redémarrage.
- **Réglage** : file et quota ont une valeur commune, qu'une application peut remplacer dans la configuration du serveur.
- **Refus** : un quota épuisé répond 429 avec le code `QUOTA_EXHAUSTED`, une file pleine 429 avec `BUSY`.

Les valeurs 4 et 600 sont provisoires : la file reprend la borne de M1, le quota est un garde-fou contre une application en boucle. Elles se révisent avec la charge relevée par H-13 et H-14.

Périmètre : l'admission de `prototypes/quarkus-gateway/` et le contrat `docs/api/heimdall.yaml`. Hors périmètre : H-13, H-14, H-15 et M3.

## Do's and Don'ts

### Do

- Déduire l'application du jeton.
- Vérifier le quota avant l'attente, et le rendre si la file est pleine.
- Garder l'échauffement du modèle hors de tout quota.

### Don't

- Refuser une application parce que la file d'une autre est pleine.
- Révéler dans un refus l'état d'une autre application.
- Accepter dans la demande un quota, une priorité ou une identité.

## Consequences

### Positive

- L'attente d'une application occasionnelle se limite au traitement en cours et à un tour de rôle.
- Un client distingue une saturation passagère d'un quota épuisé.

### Negative

- Un code d'erreur de plus dans le contrat : chaque client le traite.
- Une admission plus complexe à maintenir, avant tout partage observé.
- Le nombre total de demandes en attente croît avec le nombre d'applications.

### Neutral

- Le débit du moteur ne change pas.

### Risks

- **Quota trop bas pour une réindexation** — le client reçoit `QUOTA_EXHAUSTED` ; la valeur se règle par application, sans code.
- **Réévaluation** : la charge réelle de MINOS ou de JARVIS, ou un refus de quota en usage normal.

### Réversibilité

Le retour au fournisseur direct de chaque application reste possible. Annuler l'isolation demande de retirer un code du contrat et de rétablir la file commune par un nouvel ADR.

## Compliance and Enforcement

### Automated Enforcement

- Aucun à la date de la proposition. H-11 livre les tests de contrat à deux jetons et les tests d'admission, exécutés par `mvn -f prototypes/quarkus-gateway/pom.xml verify`.

### Manual Enforcement

- Vérifier en revue qu'aucun refus ne cite une autre application.
- Preuve de réussite : T07 et ISO-01 à ISO-04, charge mixte du banc.

## References

- Changement OpenSpec : `isolation-clients` (H-11)
- Vues arc42 : [§5 Vue des blocs](../arc42/05-vue-blocs.md) · [§6 Vue d'exécution](../arc42/06-vue-execution.md) · [§8 Concepts transverses](../arc42/08-concepts-transverses.md) · Risque : [R-06](../risks/register.md#r-06)
- Décisions liées : [ARCH-002](ARCH-002-frontiere-entre-metier-et-inference.md) · [ARCH-003](ARCH-003-reprise-jusqu-a-m1.md) · [ARCH-007](ARCH-007-passerelle-a-deux-operations.md)
- Remplace : — · Remplacé par : —

---
id: ARCH-015
title: Chargement des modèles par la passerelle
domain: architecture
rules: false
---

# Chargement des modèles par la passerelle

## Context

Un seul moteur sert les résumés, les vecteurs et les générations ([ARCH-009](ARCH-009-moteur-mutualise-et-generation.md)). La passerelle charge le modèle des résumés au démarrage, puis redemande son chargement toutes les 30 s, sans passer par la file. Les autres modèles se chargent à leur première demande, dans l'échéance de celle-ci.

Mesuré le 27 décembre 2026 sur le poste, carte de 12 Gio ([rapport H-33](../../benchmarks/h33/rapport.md)) :

- **Éviction** : le modèle des résumés (4 350 Mio) et Alfred (7 679 Mio) ne sont jamais chargés ensemble. Le rechargement périodique évince Alfred, même pendant ses demandes.
- **Chargement sans fin** : quand la passerelle coupe à 30 s, le moteur abandonne le chargement et le reprend au début. Alfred, qui demande 85,3 s à la première lecture du disque, échoue quatre fois de suite.
- **Sonde** : `/health/ready` rend 200 à 4 sondes sur 142, car elle exige le modèle des résumés en mémoire.

### Critères de décision

- Une demande finit par être servie sans intervention de l'exploitant.
- Un modèle ne s'évince que pour servir une demande.
- La sonde dit si le service peut servir, pas quel modèle est en mémoire.
- Aucun changement du contrat des opérations.

### Alternatives

Analyse du 27 décembre 2026.

- **Précharger tous les modèles** — aucune attente à la première demande, mais ils ne tiennent pas ensemble sur la carte.
- **Garder le rechargement périodique, dans la file** — aucune éviction pendant une demande, mais une éviction entre deux demandes, et le chargement sans fin demeure.
- **Allonger l'échéance des demandes** — le chargement aboutit, mais chaque client attend plusieurs minutes, et une panne met autant de temps à se voir.
- **Un seul modèle pour les résumés et les générations** — aucun changement de modèle, mais Alfred est qualifié pour son usage, et le chargement à froid demeure.

## Decision

**Statut : Accepté (2026-12-27).** Décideur : propriétaire du projet.

Ouvrir H-44 (`chargement-des-modeles`) : la passerelle conduit elle-même le chargement du modèle d'une demande.

- **Chargement à la demande** : quand le modèle d'une demande admise n'est pas en mémoire, la passerelle le charge sous `heimdall.engine.load-timeout`, 5 min par défaut. L'échéance ou le départ du client n'interrompt pas ce chargement.
- **Réponse** : la demande garde son échéance. Elle reçoit 504 `TIMEOUT` si le chargement dure plus longtemps ; une demande envoyée après le chargement est servie. La passerelle ne répète rien.
- **Place active** : elle reste prise jusqu'à la fin du chargement. Les autres demandes attendent, puis reçoivent 429 `BUSY`.
- **Maintien** : après l'échauffement, la passerelle prolonge le modèle des résumés seulement s'il est en mémoire et si la place est libre. Elle ne recharge pas un modèle évincé sans demande.
- **Disponibilité** : `/health/ready` rend 200 quand l'échauffement a réussi et que le moteur, joignable, détient le runtime qualifié, en mémoire ou non. Un arrêt constaté du moteur impose un nouvel échauffement.

Périmètre : les trois opérations de la passerelle, sous Windows et Compose. Hors périmètre : l'ordre de service entre applications, les valeurs d'[ARCH-008](ARCH-008-isolation-des-applications.md), le choix des modèles et le nombre de modèles que le moteur garde.

## Do's and Don'ts

### Do

- Appliquer la même règle au résumé, aux vecteurs et à la génération.
- Rendre la place à la fin du chargement, réussi ou non.

### Don't

- Charger un modèle hors de la place active.
- Répéter une demande après un chargement.

## Consequences

### Positive

- Un chargement long se paie une fois ; l'exploitant ne charge plus les modèles à la main.
- Alfred n'est évincé que par une demande d'un autre modèle.

### Negative

- Un chargement peut occuper la place active jusqu'à 5 min : les trois applications reçoivent alors `BUSY`.
- Un résumé demandé après une génération attend le chargement de son modèle : de 5,2 à 12,3 s mesurées, à froid.
- Chaque demande ajoute une lecture locale des modèles en mémoire.

### Neutral

- Les routes, les champs et les codes d'erreur ne changent pas. Le contrat change la description de `/health/ready`.

### Risks

- **Modèle qui ne se charge jamais** — chaque demande de ce modèle reprend la place jusqu'à 5 min. Signal : issues `BUSY` et échec de chargement journalisé.
- **Charge commune** — les changements de modèle gardent leur coût : cette décision ne promet pas que les trois applications soient servies en continu.
- **Réévaluation** : la charge commune rejouée après H-44 reste en majorité refusée, ou une carte tient tous les modèles.

### Réversibilité

Revenir à la version précédente de la passerelle. Aucune donnée ni aucun client n'est à migrer.

## Compliance and Enforcement

### Automated Enforcement

- Aucun à ce jour. H-44 livre les tests de CHM-01 à CHM-03 et de la disponibilité, exécutés par `mvn -f prototypes/quarkus-gateway/pom.xml verify`.

### Manual Enforcement

- Relire tout nouvel appel au moteur : aucun ne charge un modèle hors de la place active.
- Preuve de réussite : Alfred, non chargé et absent du cache du disque, finit par répondre 200 par la passerelle seule.

## References

- Changement OpenSpec : `chargement-des-modeles` (H-44)
- Vues arc42 : [§6 Vue d'exécution](../arc42/06-vue-execution.md) · [§8 Concepts transverses](../arc42/08-concepts-transverses.md)
- Risques : [R-15](../risks/register.md#r-15) · [R-16](../risks/register.md#r-16) · [R-17](../risks/register.md#r-17)
- Décisions liées : [ARCH-007](ARCH-007-passerelle-a-deux-operations.md) · [ARCH-008](ARCH-008-isolation-des-applications.md) · [ARCH-009](ARCH-009-moteur-mutualise-et-generation.md) · [ARCH-010](ARCH-010-exploitation-de-la-passerelle-partagee.md)
- Remplace : — · Remplacé par : —

---
id: ARCH-012
title: Version unique et client de référence
domain: architecture
rules: false
---

# Version unique et client de référence

## Context

Le contrat `docs/api/heimdall.yaml` porte la version `0.6.0` ; le service qui le réalise porte `0.0.0-SNAPSHOT`. Une application ne peut pas dire quelle version elle a qualifiée.

Chaque application écrit aussi son adaptateur à partir de `docs/etude/integration.md` : jeton, délai, aucune répétition, traitement des deux 429, comparaison de la signature vectorielle. ARGOS a le sien ; MINOS et JARVIS ont à écrire le leur (H-13, H-14).

[ARCH-007](ARCH-007-passerelle-a-deux-operations.md) garde un seul module Maven pour la passerelle et place les adaptateurs des clients hors de son périmètre.

### Critères de décision

- Un seul numéro à citer.
- Des règles d'appel écrites et testées une fois.
- Aucun couplage entre le service et ses clients, hors du contrat.

### Alternatives

Analyse du 25 décembre 2026.

- **Deux numérotations, contrat et service** — chacun évolue seul, mais une table de correspondance est à tenir.
- **Client généré depuis le contrat** — aucun code à écrire, mais ni la règle de non-répétition ni la garde de signature.
- **Client dans un dépôt distinct** — livraison indépendante, mais il dérive du contrat sans qu'un contrôle le voie.

## Decision

**Statut : Accepté (2026-12-25).** Décideur : propriétaire du projet.

Donner au service la version de son contrat, et fournir un client Java de référence dans ce dépôt.

- **Version** : `docs/api/heimdall.yaml` fait foi. Le `pom.xml` du service porte la même version ; un contrôle des fondations échoue quand elles diffèrent.
- **Client** : un module Maven séparé, `prototypes/java-client/`, en Java 21, sans dépendance d'exécution hors du JDK et de Jackson. Il ne dépend d'aucun paquet du service, et le service ne dépend pas de lui.
- **Règles du client** : il ne répète aucune demande, rend chaque refus sous son code et ne remet pas de vecteurs d'une signature inattendue.
- **ARCH-007** : il reste en vigueur. La passerelle garde un module et cinq paquets ; le client est un second artefact, hors de ce découpage.

Périmètre : version du service, contrôle des fondations et client. Hors périmètre : la publication du jar, de l'image et de leurs empreintes (H-42), les droits accordés aux tiers sur le client et la compatibilité entre versions en `0.x`.

## Do's and Don'ts

### Do

- Changer la version du contrat et celle du service dans le même commit.
- Tester le client contre les exemples de `docs/api/exemples.json`.

### Don't

- Partager une classe entre le service et le client.
- Ajouter au client une reprise automatique ou un fournisseur de secours.
- Pousser une étiquette de version avant H-42.

## Consequences

### Positive

- Une application nomme la version du contrat qu'elle a qualifiée.
- MINOS et JARVIS reprennent des règles déjà testées.

### Negative

- Un second module est à construire, à analyser et à tenir à jour.
- Une version du contrat change celle du service, même quand son code ne change pas.

### Neutral

- Reprendre le client reste un choix de chaque application.

### Risks

- **Client en retard sur le contrat** — réduit par les tests, qui lisent chaque exemple du contrat.
- **Réévaluation** : une application dans un autre langage, ou un contrat en `1.0`.

### Réversibilité

Le client se retire sans effet sur le service. Le contrôle de version se retire seul.

## Compliance and Enforcement

### Automated Enforcement

- `verify --only=versions` et les tests du client, livrés par H-38.

### Manual Enforcement

- Vérifier en revue que le client ne dépend que du JDK et de Jackson.
- Preuve de réussite : REL-01, REL-03 et REL-04.

## References

- Changements OpenSpec : `publication-versionnee` (H-38) · `publication-artefacts` (H-42, non ouvert)
- Vues arc42 : [§5 Vue des blocs](../arc42/05-vue-blocs.md) · [§8 Concepts transverses](../arc42/08-concepts-transverses.md)
- Décisions liées : [ARCH-007](ARCH-007-passerelle-a-deux-operations.md) · [ARCH-009](ARCH-009-moteur-mutualise-et-generation.md) · [ARCH-010](ARCH-010-exploitation-de-la-passerelle-partagee.md)
- Remplace : — · Remplacé par : —

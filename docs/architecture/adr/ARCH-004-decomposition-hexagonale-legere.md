---
id: ARCH-004
title: Décomposition hexagonale légère de la passerelle
domain: architecture
rules: false
---

# Décomposition hexagonale légère de la passerelle

## Context

[ARCH-003](ARCH-003-reprise-jusqu-a-m1.md) construit une passerelle Quarkus étroite jusqu'à M1 : une opération, un moteur, un processus. Le code grandit à partir du prototype M0, et son style de décomposition détermine ce qu'un changement de moteur ou de transport oblige à réécrire.

### Critères de décision

- Tester l'admission et les refus sans serveur ni moteur.
- Remplacer le moteur sans toucher au contrat.
- Rester lisible pour un seul mainteneur.

Les deux premiers critères écartent les couches par technique. Le coût de build, sans deuxième fournisseur, écarte les modules multiples.

### Alternatives

Options étudiées pour la décision du 14 décembre 2026.

- **Couches par technique (ressource, service, client)** — essai sans serveur ni moteur partiel seulement ; le service connaît le client HTTP et la frontière n'est pas contrôlée.
- **Hexagonal en plusieurs modules Maven** — mêmes garanties que l'option retenue, mais un coût de build sans deuxième fournisseur.

L'option retenue, l'hexagonal léger en un module, coûte quelques interfaces et types en plus.

## Decision

**Statut : Remplacé (2026-12-23).** Remplacé par [ARCH-007](ARCH-007-passerelle-a-deux-operations.md). Décision acceptée le 14 décembre 2026. Décideur : propriétaire du projet.

Un seul module Maven, quatre paquets dont les dépendances vont vers le domaine :

| Paquet | Responsabilité | Dépend de |
| --- | --- | --- |
| `domain` | Valeurs, refus, port d'inférence | JDK seul |
| `application` | Cas d'usage, admission, maintien du modèle | `domain` |
| `rest` | Transport HTTP, identité, assemblage Quarkus | `application`, `domain`, `ollama` |
| `ollama` | Adaptateur du moteur | `domain` |

Un découpage en plusieurs modules attend un deuxième fournisseur ou une deuxième opération.

Périmètre : `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`. Hors périmètre : le banc de mesure et les adaptateurs des clients.

## Do's and Don'ts

### Do

- Placer une règle métier dans `domain` ou `application` ; une borne sur les octets reçus reste dans `rest`.
- Exprimer un besoin envers le moteur sur `InferencePort`, puis le réaliser dans `ollama`.

### Don't

- Importer Quarkus, Jakarta ou Jackson dans `domain` ou `application`.
- Faire dépendre `ollama` de `rest`.
- Ajouter un port qui n'a ni second adaptateur prévu ni doublure de test.

## Consequences

### Positive

- L'admission, les échéances et le schéma de réponse se testent sans serveur.
- Les appels propres à Ollama restent dans un paquet.

### Negative

- La validation du schéma de réponse vit dans le domaine et manipule des `Map`, sans bibliothèque de schéma JSON.

### Neutral

- `rest` porte aussi l'assemblage et connaît donc l'adaptateur.

### Risks

- **Règle du contrat écrite dans `rest` ou `ollama`** — les tests d'architecture ne la voient pas ; la revue humaine la cherche.
- **Réévaluation** : un deuxième fournisseur ou une deuxième opération. `POST /v1/vectors` est une deuxième opération : la réévaluation est cadrée par la tâche 1.1 de `borner-passerelle` (H-25).

### Réversibilité

Les frontières de paquets tiennent dans un seul module : les déplacer est un remaniement interne, sans effet sur le contrat ni sur les clients. Coût : `Non déterminé`.

## Compliance and Enforcement

### Automated Enforcement

- `ArchitectureTest` (ArchUnit), exécuté par `mvn -f prototypes/quarkus-gateway/pom.xml verify` sur tout le paquet `io.heimdall.gateway` : `domain` ne dépend que du JDK, `application` que du JDK et de `domain`, et `ollama` ni d'`application` ni de `rest`.

### Manual Enforcement

- Vérifier en revue qu'aucune règle du contrat ne s'écrit dans `rest` ou `ollama` quand le domaine peut la porter.
- Preuve de réussite : H-05 à H-07 testés sur simulateur et moteur réel sans dépendance inverse.

## References

- Changements OpenSpec : [`resume-local`](../../../openspec/changes/archive/2026-12-18-resume-local/design.md), archivé · `borner-passerelle` (H-25)
- Vues arc42 : [§4 Stratégie de solution](../arc42/04-strategie-solution.md) · [§5 Vue des blocs](../arc42/05-vue-blocs.md)
- Décision liée : [ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md), qui introduit le paquet `watchtower`, absent du tableau ci-dessus
- Étude : [mesures M1](../../benchmarks/m1/mesures-passerelle.md) · Code : `prototypes/quarkus-gateway/`
- Remplace : — · Remplacé par : [ARCH-007](ARCH-007-passerelle-a-deux-operations.md)

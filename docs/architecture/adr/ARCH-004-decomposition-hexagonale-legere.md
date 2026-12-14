---
id: ARCH-004
title: Décomposition hexagonale légère de la passerelle
domain: architecture
rules: false
---

# Décomposition hexagonale légère de la passerelle

## Context

[ARCH-003](ARCH-003-reprise-jusqu-a-m1.md) construit une passerelle Quarkus étroite jusqu'à M1 : une opération, un moteur, un processus. Le code grandit à partir du prototype M0, et son style de décomposition détermine ce qu'un changement de moteur ou de transport oblige à réécrire.

**Critères de décision** : tester l'admission et les refus sans serveur ni moteur ; remplacer le moteur sans toucher au contrat ; rester lisible pour un seul mainteneur.

**Options envisagées**

| Option | Essai sans serveur ni moteur | Remplacement du moteur | Limite principale |
| --- | --- | --- | --- |
| Couches par technique (ressource, service, client) | Partiel | Le service connaît le client HTTP | Frontière non contrôlée |
| Hexagonal léger, un module Maven | Oui | Un adaptateur | Quelques interfaces et types en plus |
| Hexagonal en plusieurs modules Maven | Oui | Un adaptateur | Coût de build sans deuxième fournisseur |

## Decision

**Statut : Proposé (2026-12-14).** Décideur : propriétaire du projet.

Un seul module Maven, quatre paquets dont les dépendances vont vers le domaine :

| Paquet | Responsabilité | Dépend de |
| --- | --- | --- |
| `domain` | Valeurs, refus, port d'inférence | JDK seul |
| `application` | Cas d'usage, admission, maintien du modèle | `domain` |
| `rest` | Transport HTTP, identité, assemblage Quarkus | `application`, `domain`, `ollama` |
| `ollama` | Adaptateur du moteur | `domain` |

Un découpage en plusieurs modules attend un deuxième fournisseur ou une deuxième opération.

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

## Compliance and Enforcement

### Automated Enforcement

- `ArchitectureTest` (ArchUnit) vérifie les dépendances de `domain` et `application`, et qu'`ollama` ne dépend ni d'`application` ni de `rest`.

### Manual Enforcement

- Vérifier en revue qu'aucune règle du contrat ne s'écrit dans `rest` ou `ollama` quand le domaine peut la porter.

### Validation de la décision

- Preuve de réussite : H-05 à H-07 testés sur simulateur et moteur réel sans dépendance inverse.
- Remise en cause : un deuxième fournisseur ou une deuxième opération.

## References

- `prototypes/quarkus-gateway/` · [Vue des blocs](../arc42/05-vue-blocs.md) · [Stratégie de solution](../arc42/04-strategie-solution.md)
- Changement OpenSpec `resume-local`
- Remplace : — · Remplacé par : —

---
id: ARCH-007
title: Décomposition de la passerelle à deux opérations
domain: architecture
rules: false
---

# Décomposition de la passerelle à deux opérations

## Context

La passerelle offre deux opérations, `POST /v1/summaries` et `POST /v1/vectors`, sur un seul fournisseur, Ollama. [ARCH-004](ARCH-004-decomposition-hexagonale-legere.md) fait dépendre le découpage en modules Maven d'un deuxième fournisseur ou d'une deuxième opération, et décrit quatre paquets. Le code en compte cinq : [ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md) introduit `watchtower`.

Faits établis dans `prototypes/quarkus-gateway/` au 23 décembre 2026 :

- `EmbedUseCase` et `SummarizeUseCase` partagent l'admission (`Admitter`) ; le paquet `application` n'importe que `domain`.
- `EmbeddingPort` et `InferencePort` ont chacun un adaptateur dans `ollama`.
- `SummaryResource` et `VectorResource` répètent la réception d'une demande : cette répétition se corrige dans `rest` et ne dépend pas du découpage en modules.
- `ArchitectureTest` contrôle les dépendances de `domain`, `application`, `ollama` et `watchtower`.

### Critères de décision

- Garder les frontières contrôlées à chaque build.
- Ajouter une opération sans toucher aux autres.
- Rester lisible pour un seul mainteneur.

### Alternatives

Analyse du 23 décembre 2026.

- **Un module Maven par couche** — la compilation interdit les dépendances inverses, ce qu'ArchUnit contrôle déjà. Coût : plusieurs `pom.xml`, et JaCoCo, PIT et SpotBugs à configurer par module.
- **Un module Maven par opération** — les deux opérations partagent l'admission, l'identité des clients et le moteur : un module commun serait nécessaire, sans livraison séparée à la clé.

## Decision

**Statut : Accepté (2026-12-23).** Décideur : propriétaire du projet.

Garder un seul module Maven et cinq paquets, dont les dépendances vont vers le domaine :

| Paquet | Responsabilité | Dépend de |
| --- | --- | --- |
| `domain` | Valeurs, règles, refus communs aux opérations, ports | JDK seul |
| `application` | Cas d'usage, admission, maintien du modèle | `domain` |
| `rest` | Transport HTTP, identité, réception commune d'une demande, assemblage Quarkus | `application`, `domain`, `ollama`, `watchtower` |
| `ollama` | Adaptateur du moteur | `domain` |
| `watchtower` | Lecture des manifestes de profils | `domain` |

Une opération se compose d'un cas d'usage dans `application` et d'une ressource dans `rest`. Ce que deux opérations partagent a un nom commun et une seule implémentation.

Un découpage en modules se réexamine avec un deuxième fournisseur, ou quand une opération doit se livrer séparément.

Périmètre : `prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/`. Hors périmètre : le banc de mesure et les adaptateurs des clients.

## Do's and Don'ts

### Do

- Placer une règle métier dans `domain` ou `application` ; une borne sur les octets reçus reste dans `rest`.
- Exprimer un besoin envers le moteur sur un port de `domain`, puis le réaliser dans `ollama`.
- Partager entre ressources par composition.

### Don't

- Importer Quarkus, Jakarta ou Jackson dans `domain` ou `application`.
- Faire dépendre `ollama` d'`application`, de `rest` ou de `watchtower`.
- Nommer d'après une seule opération un type que plusieurs opérations utilisent.
- Ajouter un port qui n'a ni second adaptateur prévu ni doublure de test.

## Consequences

### Positive

- Les frontières restent contrôlées sans configuration de build supplémentaire.
- Une troisième opération suit un modèle écrit.

### Negative

- La compilation seule n'empêche pas une dépendance inverse : `ArchitectureTest` porte ce contrôle.
- La validation du schéma de réponse vit dans le domaine et manipule des `Map`, sans bibliothèque de schéma JSON.

### Neutral

- `rest` porte aussi l'assemblage et connaît donc les adaptateurs.

### Risks

- **Règle du contrat écrite dans `rest` ou `ollama`** — les tests d'architecture ne la voient pas ; la revue humaine la cherche.
- **Réévaluation** : un deuxième fournisseur, ou une opération à livrer séparément.

### Réversibilité

Les paquets tiennent dans un seul module : les découper est un remaniement interne, sans effet sur le contrat ni sur les clients. Coût : `Non déterminé`.

## Compliance and Enforcement

### Automated Enforcement

- `ArchitectureTest` (ArchUnit), exécuté par `mvn -f prototypes/quarkus-gateway/pom.xml verify` : `domain` ne dépend que du JDK, `application` que du JDK et de `domain`, `watchtower` que du JDK, de `domain`, de Jackson et de SnakeYAML, et `ollama` ni d'`application` ni de `rest`. Aucune règle ne contrôle la dépendance d'`ollama` vers `watchtower`.

### Manual Enforcement

- Vérifier en revue qu'aucune règle du contrat ne s'écrit dans `rest` ou `ollama` quand le domaine peut la porter.
- Vérifier qu'un type partagé porte un nom commun aux opérations.

## References

- Changement OpenSpec : `borner-passerelle` (H-25)
- Vues arc42 : [§4 Stratégie de solution](../arc42/04-strategie-solution.md) · [§5 Vue des blocs](../arc42/05-vue-blocs.md)
- Décision liée : [ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md)
- Code : `prototypes/quarkus-gateway/`
- Remplace : [ARCH-004](ARCH-004-decomposition-hexagonale-legere.md) · Remplacé par : —

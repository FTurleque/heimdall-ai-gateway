---
id: ARCH-013
title: Politique vectorielle tirée d'un profil
domain: architecture
rules: false
---

# Politique vectorielle tirée d'un profil

## Context

Un résumé ou une génération peut nommer un manifeste de Watchtower ; la passerelle en vérifie alors le statut, le condensé et la version minimale du moteur ([ARCH-011](ARCH-011-identite-du-profil-servi.md)). Les vecteurs ne le peuvent pas : leur modèle vient de `heimdall.vectors.model`, et la passerelle accepte la dimension que le moteur rend.

[ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md) fixe les champs lus et exige des bornes de génération, qu'un profil d'embeddings n'a pas. ARCH-011 laisse les manifestes d'embeddings hors de son périmètre, et [ARCH-010](ARCH-010-exploitation-de-la-passerelle-partagee.md) garde H-36 fermé.

Relevé dans Watchtower, commit `1302b00` : aucun manifeste d'embeddings n'est publié. Le jeu de contrat contient un cas `embedding` qui déclare `vector_dimension` à la racine. Le profil prévu, Cerebro, est au statut `design`.

### Critères de décision

- Servir le modèle qualifié, ou refuser.
- Garder la signature des index existants.
- Ne pas dépendre de la publication de Cerebro.

### Alternatives

Analyse du 27 décembre 2026.

- **Attendre Cerebro** — format confirmé avant tout code, mais les vecteurs restent le seul usage sans modèle qualifié, sans date.
- **Déclarer la dimension dans la configuration** — aucun manifeste à lire, mais une copie manuelle, écartée par ARCH-006.
- **Rendre le manifeste obligatoire** — une seule forme de réglage, mais aucun lot ne serait servi tant que Cerebro n'est pas publié.

## Decision

**Statut : Accepté (2026-12-27).** Décideur : propriétaire du projet.

Ouvrir H-36 (`vecteurs-par-profil`), et compléter ARCH-006 et ARCH-011 pour les manifestes de type `embedding`.

- **Réglage** : la politique vectorielle nomme un modèle ou un manifeste, jamais les deux. Le manifeste reste facultatif.
- **Champs lus** : ceux d'ARCH-006 et d'ARCH-011, plus `type` et `vector_dimension`, sans `prompt_strategy`, `generation.num_ctx` ni `generation.num_predict`. Un autre type, ou une dimension absente ou non positive, arrête le démarrage.
- **Dimension** : un lot d'une autre dimension rend 502, sans aucun vecteur.
- **Identité** : le statut admis, le condensé et la version minimale suivent les règles d'ARCH-011. Un écart de condensé ou de version rend 503, sans inférence.
- **Contrat HTTP** : inchangé. La signature garde son format et ne nomme pas le profil ; les vecteurs n'ont pas l'en-tête `Heimdall-Profile`.
- **Versions équivalentes du moteur** : elles restent un réglage du serveur.

Périmètre : politique vectorielle et lecture des manifestes. Hors périmètre : un modèle par application, la préparation des textes et la qualification de Cerebro.

## Do's and Don'ts

### Do

- Prouver que la clé et le manifeste d'un même modèle rendent la même signature.
- Relire `vector_dimension` quand Watchtower publie son premier manifeste d'embeddings.

### Don't

- Déduire une dimension absente de celle que le moteur rend.
- Présenter un manifeste synthétique comme un profil qualifié.

## Consequences

### Positive

- Un modèle de vecteurs remplacé sous le même nom ne sert plus sans contrôle.
- Une dimension inattendue est refusée avant d'atteindre un index.

### Negative

- Le lecteur de manifestes traite deux types, avec des champs obligatoires différents.
- Seul un manifeste synthétique prouve la règle tant que Cerebro n'est pas publié.

### Neutral

- Une politique qui nomme un modèle se comporte à l'identique.

### Risks

- **Champ renommé par Watchtower** — la passerelle refuse alors de démarrer avec ce manifeste ; elle ne sert pas une dimension fausse.
- **Réévaluation** : un second modèle de vecteurs, ou un profil qui impose une préparation des textes.

### Réversibilité

Remettre `heimdall.vectors.model` à la place du manifeste. Aucun index n'est à reconstruire quand le modèle est le même.

## Compliance and Enforcement

### Automated Enforcement

- Aucun à ce jour. H-36 livre les tests de VEC-10 à VEC-12, exécutés par `mvn -f prototypes/quarkus-gateway/pom.xml verify`.

### Manual Enforcement

- Relire toute évolution du format des manifestes d'embeddings au regard des champs lus.
- Preuve de réussite : VEC-10 à VEC-12, et l'égalité des deux signatures sur Ollama réel.

## References

- Changement OpenSpec : `vecteurs-par-profil` (H-36)
- Vues arc42 : [§5 Vue des blocs](../arc42/05-vue-blocs.md) · [§8 Concepts transverses](../arc42/08-concepts-transverses.md)
- Décisions liées : [ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md) · [ARCH-009](ARCH-009-moteur-mutualise-et-generation.md) · [ARCH-010](ARCH-010-exploitation-de-la-passerelle-partagee.md) · [ARCH-011](ARCH-011-identite-du-profil-servi.md) · [DATA-001](DATA-001-compatibilite-vectorielle.md) (proposé)
- Remplace : — · Remplacé par : —

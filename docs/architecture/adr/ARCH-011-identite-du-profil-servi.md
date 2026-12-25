---
id: ARCH-011
title: Identité du profil servi
domain: architecture
rules: false
---

# Identité du profil servi

## Context

[ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md) fixe les huit champs qu'un manifeste de Watchtower fournit à la passerelle, « et eux seuls ». Le statut du profil, le condensé de son runtime et la version minimale du moteur n'en font pas partie : la passerelle sert donc un profil retiré, ou un runtime du même nom qui n'est pas celui que Watchtower a qualifié, sans que rien ne le montre.

Le manifeste d'Alfred `0.1.1` déclare le statut `experimental`, douze caractères de condensé (`runtime.digest_prefix`) et une version minimale. Celui de Brainiac `0.1.0` déclare le statut `design` et un condensé complet (`runtime.full_digest`).

### Critères de décision

- Servir le runtime qualifié, ou refuser.
- Ne pas exclure le seul profil dont la génération est qualifiée.
- Laisser à l'exploitant le choix des statuts servis.

### Alternatives

Analyse du 25 décembre 2026.

- **Garder les huit champs** — aucun écart avec ARCH-006, mais l'identité du runtime reste une vérification manuelle.
- **Exiger le condensé complet** — comparaison plus forte, mais Alfred `0.1.1` ne le déclare pas.
- **Fixer les statuts dans le code** — aucun réglage, mais une liste réduite à `stable` ne sert aucun profil publié.

## Decision

**Statut : Accepté (2026-12-25).** Décideur : propriétaire du projet.

Compléter ARCH-006 : la passerelle lit aussi `status`, `runtime.full_digest`, `runtime.digest_prefix` et `runtime.minimum_version`.

- **Statut** : l'exploitant règle les statuts admis. Un profil d'un autre statut arrête le démarrage. `design` et `retired` ne peuvent pas être admis.
- **Condensé** : celui que le moteur annonce doit commencer par la valeur déclarée, `full_digest` d'abord, `digest_prefix` à défaut. Un écart rend 503, sans inférence. Un manifeste sans condensé arrête le démarrage.
- **Version** : un moteur plus ancien que la version minimale rend 503, sans inférence.
- **Nom du profil** : la réponse porte l'identifiant et la version du profil dans l'en-tête `Heimdall-Profile`. Elle ne révèle ni le nom du runtime ni son condensé.
- **Jeu de contrat** : les cas communs publiés par Watchtower sont copiés dans les tests, avec le commit d'origine.

Les bornes de lecture et les refus d'ARCH-006 s'appliquent à ces champs.

Périmètre : lecture du manifeste, appel d'un profil et en-tête de réponse. Hors périmètre : les manifestes d'embeddings (H-36).

## Do's and Don'ts

### Do

- Nommer le champ fautif ou le profil dans le journal du serveur.
- Copier le jeu de contrat sans le modifier.

### Don't

- Journaliser une valeur lue dans un manifeste.
- Traiter un condensé absent comme un condensé conforme.
- Copier dans ce dépôt une instruction ou un manifeste réel de Watchtower.

## Consequences

### Positive

- Un runtime reconstruit sous le même nom ne sert plus sans contrôle.
- Un écart de lecture avec Watchtower fait échouer un test.

### Negative

- Un profil au statut `design`, comme Brainiac `0.1.0`, ne peut pas être servi par son manifeste.
- La copie du jeu de contrat est à refaire quand Watchtower le modifie.

### Neutral

- Un usage sans manifeste ne change pas.

### Risks

- **Préfixe court** — douze caractères hexadécimaux distinguent les runtimes d'un poste, sans valeur de sécurité.
- **Réévaluation** : Watchtower rend le condensé complet obligatoire, ou change de `schema_version`.

### Réversibilité

Retirer la lecture des quatre champs et l'en-tête rend le comportement d'ARCH-006. Aucune donnée n'est à migrer.

## Compliance and Enforcement

### Automated Enforcement

- `ManifestReaderTest` et le test du jeu de contrat, livrés par H-35 et exécutés par `mvn -f prototypes/quarkus-gateway/pom.xml verify`.

### Manual Enforcement

- Relire toute évolution du format des manifestes au regard des champs lus.
- Preuve de réussite : PID-01 à PID-05.

## References

- Changement OpenSpec : `identite-des-profils` (H-35)
- Vues arc42 : [§8 Concepts transverses](../arc42/08-concepts-transverses.md) · Risque : [registre](../risks/register.md)
- Décisions liées : [ARCH-005](ARCH-005-strategie-de-prompt-des-profils.md) · [ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md) · [ARCH-010](ARCH-010-exploitation-de-la-passerelle-partagee.md) · JARVIS Watchtower, décision 0011 au statut proposé, dépôt privé `FTurleque/jarvis-watchtower`
- Remplace : — · Remplacé par : —

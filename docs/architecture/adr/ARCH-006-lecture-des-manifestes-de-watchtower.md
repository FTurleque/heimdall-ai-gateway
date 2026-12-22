---
id: ARCH-006
title: Lecture des manifestes de Watchtower
domain: architecture
rules: false
---

# Lecture des manifestes de Watchtower

## Context

[ARCH-005](ARCH-005-strategie-de-prompt-des-profils.md) impose à HEIMDALL de respecter la stratégie de prompt déclarée par un profil de JARVIS Watchtower, et de borner une demande avec `num_ctx` et `num_predict` lus dans son manifeste.

Watchtower publie ses manifestes en YAML (`manifests/<profil>/<version>.yaml`, `schema_version: 1`). Le reste de la passerelle ne lit que du JSON, avec Jackson, et sa règle interdit toute dépendance nouvelle sans ADR (`.claude/rules/java-prototype.md`).

Le propriétaire a retenu le 17 décembre 2026 que la passerelle lit le fichier publié par Watchtower, plutôt qu'une copie de ses champs dans la configuration.

### Critères de décision

| Critère | Pourquoi il compte |
| --- | --- |
| Fidélité au manifeste publié | Une copie manuelle peut diverger du profil qualifié sans que personne ne le voie |
| Entrée bornée | Un manifeste est un fichier extérieur à la passerelle |
| Licence compatible | Le prototype n'embarque que des licences permissives |
| Coût de sortie | Un seul mainteneur |

Analyse du 22 décembre 2026 : le choix du propriétaire ci-dessus fait primer la fidélité, et l'entrée bornée départage les options restantes.

### Alternatives

Options étudiées pour la décision du 17 décembre 2026.

- **Extension `quarkus-config-yaml`** (Apache-2.0) — lit le fichier comme une configuration de confiance, sans le borner ; mêle le manifeste d'un tiers à la politique du serveur.
- **Champs recopiés dans `application.properties`** — copie manuelle ; écart possible avec le profil qualifié.
- **Analyseur YAML écrit pour la passerelle** — lit le fichier publié, mais ses bornes sont à prouver et le code d'analyse d'une entrée extérieure est à maintenir.

L'option retenue ajoute deux bibliothèques à l'image. Jackson n'utilise que l'analyseur de SnakeYAML : les limites de chargement de SnakeYAML (profondeur, alias) ne s'appliquent pas, et la passerelle pose les siennes.

## Decision

**Statut : Accepté (2026-12-17).** Décideur : propriétaire du projet.

La passerelle lit un manifeste de Watchtower avec `jackson-dataformat-yaml` (Apache-2.0, comme SnakeYAML), dans la version que gère le BOM de Quarkus (2.21.8 avec SnakeYAML 2.5 pour Quarkus 3.33.5). Seul le paquet `watchtower` en dépend.

- **Source** : le chemin du manifeste vient de la configuration du serveur (`heimdall.engine.profile-manifest`) ; il est lu au démarrage. Sans manifeste, la passerelle appelle son modèle de base.
- **Bornes** : 64 Kio, mesurés avant la lecture ; 20 niveaux d'imbrication, racine comprise (`StreamReadConstraints` de Jackson) ; aucune ancre ni alias, car Jackson lit un alias comme le nom de son ancre ; aucune clé en double.
- **Champs lus, et eux seuls** : `schema_version` (1), `id`, `version`, `runtime.provider` (`ollama`), `runtime.model_name`, `prompt_strategy`, `generation.num_ctx` et `generation.num_predict`.
- **Refus** : un manifeste refusé arrête le démarrage avec le motif interne `MANIFEST_INVALID` et le nom du champ fautif, jamais une valeur du fichier.

Périmètre : `prototypes/quarkus-gateway/`, paquet `watchtower` et `pom.xml`. Hors périmètre : le chargement du catalogue de Watchtower et le choix d'un profil par client.

## Do's and Don'ts

### Do

- Lire le manifeste publié tel quel, sans le recopier dans la configuration.
- Refuser un manifeste dont un champ lu est absent, mal formé ou hors bornes.
- Garder la lecture YAML dans le paquet `watchtower`.

### Don't

- Lire une valeur par défaut à la place d'un champ absent.
- Journaliser le contenu d'un manifeste.
- Lire un manifeste désigné par une demande : seul le serveur le désigne.

## Consequences

### Positive

- Le profil appelé est celui que Watchtower a publié, sans copie intermédiaire.
- Un manifeste incomplet arrête la passerelle au démarrage plutôt qu'à la première demande.

### Negative

- Deux bibliothèques de plus dans l'image, dont SnakeYAML, à suivre dans la veille de vulnérabilités.
- Le manifeste est analysé deux fois : une fois par SnakeYAML pour refuser les ancres, une fois par Jackson pour le lire. Le coût est négligeable sur 64 Kio, lus une fois au démarrage.
- Un changement de `schema_version` chez Watchtower arrête la passerelle jusqu'à son adaptation.

### Neutral

- Sans manifeste configuré, le résumé appelle son modèle de base, comme en M1.

### Risks

- **Vulnérabilité de l'analyseur YAML** (analyse du 22 décembre 2026) — réduite par les bornes ci-dessus et par la version que gère le BOM de Quarkus.
- **Réévaluation** : Watchtower publie ses manifestes dans un autre format, ou la passerelle charge un catalogue complet.

### Réversibilité

Retirer la dépendance et le paquet `watchtower` ; la configuration sans manifeste reste valide. Aucune donnée n'est à migrer. Les profils de Watchtower ne sont alors plus appelables.

## Compliance and Enforcement

### Automated Enforcement

`mvn -f prototypes/quarkus-gateway/pom.xml verify` exécute :

- `ArchitectureTest` (ArchUnit) : le paquet `watchtower` ne dépend que du JDK, du domaine, de Jackson et de SnakeYAML.
- `ManifestReaderTest` : refus des champs absents, inconnus ou hors bornes, d'un fichier trop grand ou illisible, d'une imbrication au-delà de 20 niveaux, d'une ancre ou d'un alias, d'une clé en double, et lecture d'un extrait du manifeste d'Alfred. Chaque borne est testée à sa limite et au-delà.

### Manual Enforcement

- Relire toute évolution du format des manifestes de Watchtower au regard des champs lus.
- Preuve de réussite : PRS-01 du changement `strategie-de-prompt` passe et le manifeste publié d'Alfred est lu.

## References

- Changement OpenSpec : [`strategie-de-prompt`](../../../openspec/changes/archive/2026-12-18-strategie-de-prompt/proposal.md), archivé
- Vues arc42 : [§4 Stratégie de solution](../arc42/04-strategie-solution.md) · [§8 Concepts transverses](../arc42/08-concepts-transverses.md)
- Décisions liées : [ARCH-005](ARCH-005-strategie-de-prompt-des-profils.md) · [ARCH-004](ARCH-004-decomposition-hexagonale-legere.md) · JARVIS Watchtower, décision 0009, dépôt privé `FTurleque/jarvis-watchtower`
- Étude : [rapport H-20](../../benchmarks/h20/rapport.md)
- Remplace : — · Remplacé par : —

---
id: ARCH-006
title: Lecture des manifestes de Watchtower
domain: architecture
rules: false
---

# Lecture des manifestes de Watchtower

## Context

[ARCH-005](ARCH-005-strategie-de-prompt-des-profils.md) impose à HEIMDALL de respecter la stratégie de prompt déclarée par un profil de JARVIS Watchtower, et de borner une demande avec `num_ctx` et `num_predict` lus dans son manifeste. Watchtower publie ses manifestes en YAML (`manifests/<profil>/<version>.yaml`, `schema_version: 1`). La passerelle ne lit que du JSON, avec Jackson (`prototypes/quarkus-gateway/pom.xml`), et sa règle interdit toute dépendance nouvelle sans ADR (`.claude/rules/java-prototype.md`).

Le propriétaire a retenu le 17 décembre 2026 que la passerelle lit le fichier publié par Watchtower, plutôt qu'une copie de ses champs dans la configuration.

**Critères de décision**

| Critère | Pourquoi il compte |
| --- | --- |
| Fidélité au manifeste publié | Une copie manuelle peut diverger du profil qualifié sans que personne ne le voie |
| Entrée bornée | Un manifeste est un fichier extérieur à la passerelle |
| Licence compatible | Le prototype n'embarque que des licences permissives |
| Coût de sortie | Un seul mainteneur |

**Options envisagées**

| Option | Fidélité | Entrée bornée | Licence | Limite principale |
| --- | --- | --- | --- | --- |
| `jackson-dataformat-yaml`, version gérée par le BOM de Quarkus | fichier publié lu | taille bornée avant lecture, profondeur par les contraintes de lecture de Jackson, ancres refusées d'après les événements de SnakeYAML | Apache-2.0, comme SnakeYAML | Deux bibliothèques de plus dans l'image ; les limites de chargement de SnakeYAML (profondeur, alias) ne s'appliquent pas à Jackson, qui n'utilise que son analyseur |
| Extension `quarkus-config-yaml` | fichier lu comme configuration | non : la configuration est de confiance | Apache-2.0 | Mêle le manifeste d'un tiers à la politique du serveur |
| Champs recopiés dans `application.properties` | copie manuelle | sans objet | sans objet | Écart possible avec le profil qualifié |
| Analyseur YAML écrit pour la passerelle | fichier publié lu | à prouver | sans objet | Code d'analyse d'une entrée extérieure à maintenir |

## Decision

**Statut : Proposé (2026-12-17).**

La passerelle lit un manifeste de Watchtower avec `jackson-dataformat-yaml`, dans la version que gère le BOM de Quarkus (2.21.8 avec SnakeYAML 2.5 pour Quarkus 3.33.5). Seul le paquet `watchtower` en dépend.

- Le chemin du manifeste vient de la configuration du serveur (`heimdall.engine.profile-manifest`) ; il est lu au démarrage. Sans manifeste, la passerelle appelle son modèle de base.
- Le fichier est borné : 64 Kio, mesurés avant la lecture ; 20 niveaux d'imbrication, racine comprise (`StreamReadConstraints` de Jackson) ; aucune ancre ni alias, car Jackson lit un alias comme le nom de son ancre ; aucune clé en double.
- Seuls ces champs sont lus : `schema_version` (1), `id`, `version`, `runtime.provider` (`ollama`), `runtime.model_name`, `prompt_strategy`, `generation.num_ctx` et `generation.num_predict`.
- Un manifeste refusé arrête le démarrage avec le motif interne `MANIFEST_INVALID` et le nom du champ fautif, jamais une valeur du fichier.
- Le chargement du catalogue de Watchtower et le choix d'un profil par client restent hors de cette décision.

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
- Retour arrière : retirer la dépendance et le paquet `watchtower` ; la configuration sans manifeste reste valide.

## Compliance and Enforcement

### Automated Enforcement

- `ArchitectureTest` (ArchUnit) : le paquet `watchtower` ne dépend que du JDK, du domaine, de Jackson et de SnakeYAML.
- `ManifestReaderTest` : refus des champs absents, inconnus ou hors bornes, d'un fichier trop grand ou illisible, d'une imbrication au-delà de 20 niveaux, d'une ancre ou d'un alias, d'une clé en double, et lecture d'un extrait du manifeste d'Alfred. Chaque borne est testée à sa limite et au-delà.

### Manual Enforcement

- Relire toute évolution du format des manifestes de Watchtower au regard des champs lus.

### Validation de la décision

- Preuve de réussite : PRS-01 du changement OpenSpec `strategie-de-prompt` passe et le manifeste publié d'Alfred est lu.
- Remise en cause : Watchtower publie ses manifestes dans un autre format, ou la passerelle charge un catalogue complet.

## References

- [ARCH-005](ARCH-005-strategie-de-prompt-des-profils.md) · [ARCH-004](ARCH-004-decomposition-hexagonale-legere.md)
- Changement OpenSpec `strategie-de-prompt` · [Stratégie de solution](../arc42/04-strategie-solution.md)
- JARVIS Watchtower, décision 0009, dépôt privé `FTurleque/jarvis-watchtower`
- Remplace : — · Remplacé par : —

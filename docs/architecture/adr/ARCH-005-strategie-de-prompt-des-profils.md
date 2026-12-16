---
id: ARCH-005
title: Stratégie de prompt des profils
domain: architecture
rules: false
---

# Stratégie de prompt des profils

## Context

JARVIS Watchtower conçoit, versionne et qualifie des profils de modèles. Le prompt système d'un profil est intégré à son runtime Ollama par le `Modelfile`, et l'évaluateur de Watchtower qualifie ce runtime sans réinjecter de prompt. HEIMDALL envoie son instruction dans un message `system` (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/ollama/OllamaAdapter.java`). Appeler un profil publié de cette façon remplacerait ou doublerait le comportement qualifié, sans erreur visible.

Cette décision est partagée : Watchtower la reprend dans sa décision 0009 pour sa part du contrat. Ce fichier en est la source.

**Critères de décision**

| Critère | Pourquoi il compte |
| --- | --- |
| Comportement exécuté égal au comportement qualifié | Une qualification ne vaut que pour ce qui s'exécute |
| Un seul propriétaire par instruction | Deux sources divergent sans que personne ne le voie |
| Refus explicite plutôt que comportement implicite | Le remplacement d'un prompt ne produit aucune erreur |
| Coût pour HEIMDALL | Un seul mainteneur |

**Options envisagées**

| Option | Comportement qualifié exécuté | Propriétaire unique | Limite principale |
| --- | --- | --- | --- |
| Prompt dans le `Modelfile`, stratégie déclarée | oui | oui | Une stratégie à publier et à contrôler |
| Prompt publié par Watchtower, envoyé par HEIMDALL | à requalifier | non : texte copié à l'exécution | Requalification de chaque profil |
| Ne rien faire : HEIMDALL envoie toujours son instruction | non | non | Remplacement silencieux |

## Decision

**Statut : Accepté (2026-12-16).** Décideur : propriétaire du projet.

Le prompt système d'un profil publié par Watchtower vit dans son `Modelfile`. Watchtower reste propriétaire de son comportement, de son versionnement et de sa qualification. HEIMDALL garde le prompt de ses propres opérations quand il appelle un modèle de base.

Le manifeste d'un profil déclare `prompt_strategy`, sans valeur par défaut :

| Valeur | Instruction système | Obligation de HEIMDALL |
| --- | --- | --- |
| `EMBEDDED` | Intégrée au runtime par Watchtower | N'envoyer ni message `system`, ni champ `system` ou `template`, ni option de génération |
| `INJECTED` | Envoyée à l'exécution | Envoyer une seule instruction ; refuser un runtime qui en porte une |

Le cumul des deux est interdit. Un modèle de base appelé directement est `INJECTED`, avec l'instruction de l'opération de HEIMDALL.

Pour un profil `EMBEDDED`, les paramètres de génération du `Modelfile` s'appliquent. HEIMDALL lit `num_ctx` et `num_predict` dans le manifeste pour borner la demande, et refuse celle qui n'y tient pas.

Pour un profil `INJECTED` publié par Watchtower, l'instruction de référence qui a servi à le qualifier appartient à Watchtower. Une instruction différente exige une nouvelle qualification du profil.

## Do's and Don'ts

### Do

- Refuser un profil dont la stratégie est absente ou inconnue.
- Refuser au démarrage une opération qui associe une instruction à un profil `EMBEDDED`.
- Prouver la stratégie par des tests de non-régression qui lisent le corps envoyé au moteur.

### Don't

- Réinjecter, compléter ou remplacer l'instruction d'un profil `EMBEDDED`.
- Supposer une stratégie quand le manifeste n'en déclare pas.
- Journaliser le texte d'une instruction, intégrée ou injectée.

## Consequences

### Positive

- Le runtime exécuté par HEIMDALL est celui que Watchtower a qualifié.
- Un remplacement de prompt devient une erreur au démarrage ou au contrôle de disponibilité.

### Negative

- Le contrat des manifestes de Watchtower change : chaque profil doit déclarer sa stratégie avant d'être appelé.
- Un profil `EMBEDDED` ne peut pas recevoir l'instruction d'une opération de HEIMDALL ; une opération qui en a besoin appelle un modèle de base.

### Neutral

- L'opération de résumé actuelle est `INJECTED` et son appel au moteur ne change pas.
- Retour arrière : le changement de code est local à la passerelle ; revenir au commit précédent.

## Compliance and Enforcement

### Automated Enforcement

- Tests de non-régression du changement OpenSpec `strategie-de-prompt`, PRS-01 à PRS-07, sur faux moteur.
- `ArchitectureTest` (ArchUnit) garde la règle de stratégie dans `domain`.

### Manual Enforcement

- Relire tout manifeste publié par Watchtower et toute modification de `OllamaAdapter` au regard de cette décision.

### Validation de la décision

- Preuve de réussite : PRS-01 à PRS-07 passent, et un essai sur moteur réel avec un runtime `EMBEDDED` montre un corps sans instruction ni option.
- Remise en cause : un profil dont le comportement exige une instruction propre à l'opération, ou un moteur qui ne permet pas de savoir si un runtime porte une instruction.

## References

- Changement OpenSpec `strategie-de-prompt` · [Concepts transverses](../arc42/08-concepts-transverses.md)
- [ARCH-002](ARCH-002-frontiere-entre-metier-et-inference.md), proposé · [ARCH-004](ARCH-004-decomposition-hexagonale-legere.md)
- JARVIS Watchtower, décision 0009, dépôt privé `FTurleque/jarvis-watchtower`
- Remplace : — · Remplacé par : —

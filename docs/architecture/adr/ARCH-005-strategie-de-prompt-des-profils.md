---
id: ARCH-005
title: Stratégie de prompt des profils
domain: architecture
rules: false
---

# Stratégie de prompt des profils

## Context

JARVIS Watchtower conçoit, versionne et qualifie des profils de modèles. Le prompt système d'un profil est intégré à son runtime Ollama par le `Modelfile`, et l'évaluateur de Watchtower qualifie ce runtime sans réinjecter de prompt.

HEIMDALL envoie son instruction dans un message `system` (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/ollama/OllamaAdapter.java`). Appeler un profil publié de cette façon remplacerait ou doublerait le comportement qualifié, sans erreur visible. L'[essai H-20](../../benchmarks/h20/rapport.md), postérieur à la décision, confirme le remplacement sur Ollama 0.40.22.

Cette décision est partagée : Watchtower la reprend dans sa décision 0009 pour sa part du contrat. Ce fichier en est la source.

### Critères de décision

| Critère | Pourquoi il compte |
| --- | --- |
| Comportement exécuté égal au comportement qualifié | Une qualification ne vaut que pour ce qui s'exécute |
| Un seul propriétaire par instruction | Deux sources divergent sans que personne ne le voie |
| Refus explicite plutôt que comportement implicite | Le remplacement d'un prompt ne produit aucune erreur |
| Coût pour HEIMDALL | Un seul mainteneur |

Seule l'option retenue satisfait les deux premiers critères. Son coût est une stratégie à publier et à contrôler.

### Alternatives

Options étudiées pour la décision du 16 décembre 2026.

- **Prompt publié par Watchtower, envoyé par HEIMDALL** — le texte est copié à l'exécution, donc sans propriétaire unique, et chaque profil est à requalifier.
- **Ne rien faire : HEIMDALL envoie toujours son instruction** — le comportement qualifié est remplacé en silence.

## Decision

**Statut : Accepté (2026-12-16).** Décideur : propriétaire du projet.

Le prompt système d'un profil publié par Watchtower vit dans son `Modelfile`. Watchtower reste propriétaire de son comportement, de son versionnement et de sa qualification. HEIMDALL garde le prompt de ses propres opérations quand il appelle un modèle de base.

Le manifeste d'un profil déclare `prompt_strategy`, sans valeur par défaut :

| Valeur | Instruction système | Obligation de HEIMDALL |
| --- | --- | --- |
| `EMBEDDED` | Intégrée au runtime par Watchtower | N'envoyer ni message `system`, ni champ `system` ou `template`, ni option de génération |
| `INJECTED` | Envoyée à l'exécution | Envoyer une seule instruction ; refuser un runtime qui en porte une |

- **Cumul** : interdit. Un modèle de base appelé directement est `INJECTED`, avec l'instruction de l'opération de HEIMDALL.
- **Profil `EMBEDDED`** : les paramètres de génération du `Modelfile` s'appliquent. HEIMDALL lit `num_ctx` et `num_predict` dans le manifeste pour borner la demande, et refuse celle qui n'y tient pas.
- **Profil `INJECTED` publié par Watchtower** : l'instruction de référence qui a servi à le qualifier appartient à Watchtower. Une instruction différente exige une nouvelle qualification du profil.

Périmètre : l'appel au moteur par la passerelle (`domain`, `ollama`, `rest`) et le manifeste des profils de Watchtower. Hors périmètre : la bibliothèque et les bornes de lecture du manifeste ([ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md)).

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

- L'opération de résumé est `INJECTED` ; la stratégie ne modifie pas son appel au moteur.

### Risks

- **Profil `EMBEDDED` jamais prêt** ([R-12](../risks/register.md#r-12)) — réduit si Watchtower qualifie un `num_predict` qui laisse sa place à la réponse.
- **Autre traitement du message `system`** par une nouvelle version d'Ollama ou une nouvelle famille de modèle — rejouer l'[essai H-20](../../benchmarks/h20/rapport.md#limites).
- **Réévaluation** : un profil dont le comportement exige une instruction propre à l'opération, ou un moteur qui ne permet pas de savoir si un runtime porte une instruction.

### Réversibilité

Le code concerné est local à la passerelle : annuler les commits de `strategie-de-prompt` suffit. Le champ `prompt_strategy` des manifestes de Watchtower relève de son dépôt.

## Compliance and Enforcement

### Automated Enforcement

`mvn -f prototypes/quarkus-gateway/pom.xml verify` exécute, sur faux moteur, les tests des exigences PRS-01 à PRS-07 :

| Exigences | Tests |
| --- | --- |
| PRS-01 | `ManifestReaderTest`, `PromptStrategyTest` |
| PRS-02, PRS-07 | `PromptStrategyTest`, `EmbeddedProfileContractTest` |
| PRS-03 | `PromptStrategyTest`, `PromptStrategyContractTest` |
| PRS-04 | `PromptStrategyTest` |
| PRS-05 | `PromptStrategyContractTest`, `EmbeddedProfileContractTest` |
| PRS-06 | `SummaryReferenceTest` |

`ArchitectureTest` (ArchUnit) garde `domain`, qui porte la règle de stratégie, indépendant du moteur.

### Manual Enforcement

- Relire tout manifeste publié par Watchtower et toute modification de `OllamaAdapter` au regard de cette décision.
- Preuve de réussite : PRS-01 à PRS-07 passent, et un essai sur moteur réel avec un runtime `EMBEDDED` montre un corps sans instruction ni option.
- État de la preuve : sur moteur réel, le résumé suit l'instruction intégrée ([rapport H-20](../../benchmarks/h20/rapport.md)). Le corps sans instruction ni option n'est lu que sur faux moteur (PRS-02, PRS-07). Le runtime réel d'Alfred reste indéterminé.

## References

- Changement OpenSpec : [`strategie-de-prompt`](../../../openspec/changes/archive/2026-12-18-strategie-de-prompt/proposal.md), archivé
- Vues arc42 : [§8 Concepts transverses](../arc42/08-concepts-transverses.md) · Risque : [R-12](../risks/register.md#r-12)
- Décisions liées : [ARCH-002](ARCH-002-frontiere-entre-metier-et-inference.md) · [ARCH-004](ARCH-004-decomposition-hexagonale-legere.md) · [ARCH-006](ARCH-006-lecture-des-manifestes-de-watchtower.md) · JARVIS Watchtower, décision 0009, dépôt privé `FTurleque/jarvis-watchtower`
- Étude : [rapport H-20](../../benchmarks/h20/rapport.md)
- Remplace : — · Remplacé par : —

---
name: heimdall-routage-documentaire
description: Dit où écrire chaque information dans HEIMDALL (exigence → OpenSpec, arbitrage → ADR, explication → arc42, mesure → docs/benchmarks/, état → STATUS.md) et quelles portes de jalon s'appliquent (H-10 avant M2, ADR accepté avant M3). À utiliser avant d'écrire une exigence, une décision, une explication d'architecture ou un résultat de mesure, et à chaque doute sur le support ou sur l'autorisation de commencer un travail.
---

# Routage documentaire et portes de jalon

## Où écrire quoi

| Information | Support | Détail |
| --- | --- | --- |
| Comportement exigé, scénario, tâche | OpenSpec | `openspec/changes/<nom>/` ; skills `openspec-*` du poste ; validation `verify --only=changes` |
| Arbitrage coûteux à inverser, dépendance structurante, frontière | ADR | `docs/architecture/adr/<PRÉFIXE>-<NNN>-<slug>.md`, statut `Proposé` ; ligne dans `docs/architecture/arc42/09-decisions.md` ; skill `adr-author` du poste |
| Explication de la structure (contexte, blocs, exécution, déploiement, concepts, qualité, risques) | arc42 | `docs/architecture/arc42/` ; diagrammes Mermaid ; règle `.claude/rules/arc42-architecture.md` |
| Mesure, qualification, rapport de campagne | `docs/benchmarks/` | `m0/`, `m1/`, `m2/` ; données sans texte utilisateur |
| État publié (ce qui est prouvé, versions, blocages) | `docs/project/STATUS.md` | lien vers la preuve, jamais une affirmation seule |
| Traçabilité exigence → preuve | `docs/project/TRACEABILITY.md` | dix colonnes ; statut `prouvé`, `partiel` ou `à faire` ; lien de preuve obligatoire |
| Tâches H-01 à H-18, dépendances | `docs/etude/backlog.md` | un changement OpenSpec par tâche |
| Procédure du développeur | `docs/developer/` | contrôles, installation, OpenSpec, Archgate |

Les autres supports renvoient vers ces sources ; ils ne recopient pas leur contenu. Deux emplacements pour la même chose divergent.

## Un ADR est-il nécessaire ?

Oui si le choix est coûteux à inverser, modifie une frontière ou une dépendance majeure, engage une technologie structurante, répond à un objectif qualité critique, introduit un risque important ou a demandé de comparer des options. Sinon : documentation, convention ou tâche. Un ADR `Accepté` ne se réécrit ni ne se supprime : un nouvel ADR le remplace, sur décision écrite du propriétaire, qui seul accepte, remplace ou supprime.

## Portes

| Porte | Condition | Où la lire |
| --- | --- | --- |
| Code de passerelle M2 (quotas, isolation, vectoriel) | H-10 clos | ligne H-10 de `STATUS.md` et ARCH-003. Seul le cadrage du contrat vectoriel (H-12) avance avant |
| Quoi que ce soit de M3 (accès distant, budgets, interface web) | nouvel ADR accepté par le propriétaire | `09-decisions.md` ; l'engagement de SEC-001 pour M3 est `Proposé` |
| Comportement nouveau | exigence OpenSpec validée en mode strict | `openspec validate --all --strict` |
| Archivage OpenSpec | demande explicite du propriétaire | `openspec/config.yaml` |
| `openspec init` | jamais `--scope project` | `docs/developer/openspec.md` |

## Vérité

Information non confirmée : « Hypothèse à valider » et la preuve nécessaire. Information absente : « Non déterminé ». Un ADR `Proposé` se cite comme proposition. Un contrôle non exécuté est « indéterminé ».

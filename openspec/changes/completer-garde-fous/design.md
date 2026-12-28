# Design

**Profil** : complet

## Context

[Existant vérifié] `.claude/hooks/rules-bash.mjs` juge chaque commande et rend un refus, une demande ou un avertissement. `deps.directories` liste les dossiers courants possibles après un `cd`, un `pushd` ou `git -C`. `.claude/hooks/_common.mjs` lit l'accord dans le manifeste du worktree `.claude/worktrees/fury-<campagne>`.

[Existant vérifié] Les sept manifestes de `docs/project/sprints/campaigns/` portent `"approved": true`. Leurs campagnes sont livrées.

## Goals / Non-Goals

**Goals:** la même décision pour la même action, et un accord qui finit avec la livraison qu'il couvre.

**Non-Goals:** ajouter un champ à tenir à la main dans les manifestes.

## Composants et contrats

| Commande | Décision |
| --- | --- |
| `git push origin +branche`, `git push origin +HEAD:branche` | refus, comme `--force` |
| `git push origin branche` | passe |
| `openspec archive <changement du plan>`, tous les dossiers possibles dans le worktree de la campagne | passe |
| La même, avec un seul dossier possible ailleurs | demande |
| La même, quand chaque changement du plan est déjà archivé | demande |
| Écriture par le shell d'un manifeste de campagne | refus, avec renvoi vers l'édition |
| Copie d'un manifeste déjà confirmé, écriture d'un autre fichier de `docs/project/sprints/` | passe |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels modules des hooks changent ? | Garde-fous des assistants | — | `.claude/README.md` |
| Séquence | UML | Non applicable : la vue d'activité de la décision la remplace, comme pour tout contrôle ou script | — | — | — |
| Classes | UML | Non applicable : ni port, ni valeur du domaine, ni cas d'usage ne change | — | — | — |
| États | UML | Non applicable : l'accord se déduit des archives à chaque commande ; aucun état n'est conservé | — | — | — |
| Activité | flowchart, adaptation UML | Un archivage passe-t-il sans confirmation ? | Garde-fous des assistants | — | `.claude/README.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port réseau, conteneur ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Quels modules des hooks changent ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
C4Component
    title Garde-fous des assistants — modules touchés

    Person(assistant, "Assistant", "Propose une commande ou une édition")
    Container_Boundary(gardeFous, "Garde-fous des assistants") {
        Component(guardBash, "guard-bash.mjs", "Hook", "Existant : reçoit la commande")
        Component(guardPaths, "guard-paths.mjs", "Hook", "Existant : reçoit l'édition")
        Component(rulesBash, "rules-bash.mjs", "Node.js", "Modifié : push, archivage, manifeste")
        Component(rulesPaths, "rules-paths.mjs", "Node.js", "Existant : affiche les ADR ouverts")
        Component(common, "_common.mjs", "Node.js", "Modifié : fin de l'accord")
    }

    Rel(assistant, guardBash, "Soumet une commande")
    Rel(assistant, guardPaths, "Soumet une édition")
    Rel(guardBash, rulesBash, "Fait juger")
    Rel(guardPaths, rulesPaths, "Fait juger")
    Rel(rulesBash, common, "Lit l'accord")
    Rel(rulesPaths, common, "Lit l'accord")
```

Les deux chemins lisent l'accord au même endroit : sa fin s'applique à l'archivage et aux ADR ouverts.

### Un archivage passe-t-il sans confirmation ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
flowchart TD
    debut(["openspec archive d'un changement"]) --> tous{"Tous les dossiers possibles<br/>dans le worktree de la campagne ?"}
    tous -->|Non| demande(["Demander confirmation"])
    tous -->|Oui| accord{"Accord écrit au manifeste ?"}
    accord -->|Non| demande
    accord -->|Oui| reste{"Un changement du plan<br/>reste à archiver ?"}
    reste -->|Non| demande
    reste -->|Oui| plan{"Changement nommé dans le plan ?"}
    plan -->|Non| demande
    plan -->|Oui| passe(["Laisser passer"])
```

## Decisions

- **D1 — Déduire la fin de l'accord des archives.** Un changement archivé a son dossier sous `openspec/changes/archive/` du worktree. Écarté : un champ `closed`, à écrire à la main et donc à oublier.
- **D2 — Refuser l'accord écrit par le shell.** Le contenu écrit par une redirection ou un script n'est pas lisible avant l'exécution : la confirmation ne peut pas montrer les ADR. L'édition le peut. Écarté : une confirmation qui prévient seulement, que l'on accepte sans lire.
- **D3 — Une porte franchie se lit dans l'état du projet.** Les consignes renvoient à `docs/project/STATUS.md` au lieu de répéter H-10. Le hook garde sa lecture, avec son test.
- **D4 — Mécanisme.** Cherché dans les hooks : `positionalArguments`, `approvedPlan` et `isCampaignPath` suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Un motif de refus cite la commande et le chemin, jamais le contenu du fichier. Un manifeste illisible n'accorde rien.

## Concurrence et admission

Non applicable.

## Observabilité

La raison de la décision s'affiche dans l'assistant.

## Vérification

Chaque ligne du tableau a un cas qui bloque et un cas qui passe dans `.claude/hooks/tests/hooks.test.mjs`, sous Bash et sous PowerShell quand la syntaxe diffère. Les tests s'exécutent en CI sous Windows et Linux.

## Migration Plan

Fusionner, puis ouvrir une nouvelle session. Retour : annuler les commits. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Campagne arrêtée entre deux archivages] → l'accord reste actif tant qu'un changement du plan n'est pas archivé : c'est l'effet voulu.
- [Outil FURY qui écrit son manifeste par le shell] → l'essai de la tâche 1.4 le dit avant la fusion ; il passe alors par l'édition.
- [Configuration des assistants protégée] → chaque édition de `.claude/hooks/` demande la confirmation du propriétaire.

## Open Questions

Aucune. `parseCommands` perd aujourd'hui le séparateur des commandes : la tâche 1.2 le garde pour distinguer `&&` des autres.

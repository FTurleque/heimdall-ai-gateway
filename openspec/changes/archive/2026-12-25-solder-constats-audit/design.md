# Design

**Profil** : complet

## Context

Constats et sources : `proposal.md`. Les deux gardes lisent la même liste de chemins protégés dans `.claude/hooks/_common.mjs`. Le moteur FURY lit le manifeste et ne l'écrit pas ; le pilote le copie dans le worktree de chaque sprint, sans personne devant l'écran.

## Goals / Non-Goals

**Goals:** aucun accord de campagne posé sans confirmation ; aucune confirmation pendant une campagne déjà approuvée.

**Non-Goals:** contenir un attaquant qui dispose du shell.

## Composants et contrats

| Action sur `docs/project/sprints/campaigns/*.json` | Décision |
| --- | --- |
| Outil d'édition, contenu final avec `approved` à `true` | confirmation |
| Outil d'édition, contenu final incalculable, ou illisible et contenant cet accord | confirmation |
| Outil d'édition, contenu final avec `approved` à `false` ou absent | passe |
| Redirection, `tee`, `sed -i`, `Set-Content` et autres écritures par le shell | confirmation : le contenu final n'est pas lu |
| Copie ou déplacement, `git mv` compris, depuis une source hors d'un dossier `campaigns/` | confirmation |
| Copie ou déplacement dont toutes les sources sont dans un dossier `campaigns/` du dépôt ou d'un de ses worktrees, y compris après un `cd` littéral dans la même commande | passe : l'accord se confirme à l'écriture de la source |
| `git checkout`, `git restore`, `git rm`, suppression, lecture, création du dossier | passe |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Où se juge l'écriture d'un manifeste ? | Garde-fous des assistants | AUD-SEC-15 | `.claude/README.md` |
| Activité | flowchart, adaptation UML | Quand l'écriture d'un manifeste demande-t-elle une confirmation ? | Garde-fous des assistants | AUD-SEC-15 | `.claude/README.md` |
| Séquence | UML | Non applicable : la vue d'activité la remplace pour un hook | — | — | — |
| Classes | UML | Non applicable : aucun type du domaine | — | — | — |
| États | UML | Non applicable : chaque action se juge seule | — | — | — |
| Paquets | flowchart, adaptation UML | Non applicable : aucun code Java | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ajoutés | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe | — | — | — |
| Stockage | entité-relation | Non applicable : aucune donnée | — | — | — |

### Où se juge l'écriture d'un manifeste ?

**Type** : `C4Component` · **Portée** : cible, sauf mention « existant » · **Exigences** : AUD-SEC-15

```mermaid
C4Component
    title Garde de l'accord d'une campagne

    Person(proprietaire, "Propriétaire", "Accorde ou refuse")

    Container_Boundary(garde, "Garde-fous des assistants") {
        Component(rulesPaths, "rules-paths.mjs", "Node.js", "Modifié : juge le contenu final d'une édition")
        Component(rulesBash, "rules-bash.mjs", "Node.js", "Modifié : juge les écritures par le shell")
        Component(common, "_common.mjs", "Node.js", "Modifié : reconnaît un manifeste et son accord")
    }

    Rel(rulesPaths, common, "Reconnaît le manifeste")
    Rel(rulesBash, common, "Reconnaît le manifeste")
    Rel(rulesPaths, proprietaire, "Demande confirmation")
    Rel(rulesBash, proprietaire, "Demande confirmation")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

La reconnaissance vit dans `_common.mjs` : les deux gardes donnent la même réponse pour le même fichier.

### Quand l'écriture d'un manifeste demande-t-elle une confirmation ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : AUD-SEC-15

```mermaid
flowchart TD
    A(["Action sur un manifeste"]) --> O{"Outil d'édition ?"}
    O -->|Oui| C{"Accord dans le contenu final ?"}
    C -->|Oui| ASK["Confirmation"]
    C -->|Non| OK["Passe"]
    O -->|Non, shell| G{"Suppression, lecture ou Git sauf git mv ?"}
    G -->|Oui| OK
    G -->|Non| S{"Copie ou déplacement depuis campaigns/ ?"}
    S -->|Oui| OK
    S -->|Non| ASK
```

La copie entre dossiers `campaigns/` passe : une campagne approuvée ouvre ses sprints sans attendre le propriétaire.

## Decisions

- **D1 — Juger l'accord, pas chaque écriture.** Écarté : confirmer toute écriture du dossier, qui interrompt la rédaction d'un plan sans rien protéger de plus.
- **D2 — Laisser passer la copie d'un manifeste vers un worktree de sprint.** Écarté : la confirmer, qui arrête une campagne sans surveillance.
- **D3 — La version de Maven se lit dans `maven-wrapper.properties`.** Écarté : contrôler l'égalité dans `verify`, un contrôle de plus pour une copie inutile.
- **D4 — Remplacer l'état des six suivis par le lien de leur pull request**, et ajouter `docs/project/sprints/README.md` : un suivi est l'état avant le push, l'état livré se lit dans la pull request et dans le backlog. Écarté : ne plus versionner les suivis, que FURY versionne avec le manifeste.
- **D5 — Les gardes d'édition lisent le fichier visé**, dans son worktree. Écarté : lire la copie du dossier principal, absente ou différente.

[Existant vérifié] `contentAfter` de `rules-paths.mjs` calcule déjà le contenu final d'une édition ; `copyDestination` et `fileAccess` de `rules-bash.mjs` séparent déjà sources et destination. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Le motif cite le chemin, jamais le contenu. Le hook échoue ouvert, comme les autres.

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable : la raison s'affiche dans l'assistant.

## Vérification

Un cas qui demande et un cas qui passe par ligne de la table, dans `.claude/hooks/tests/hooks.test.mjs`, sous Bash et PowerShell quand la syntaxe diffère. Défaut volontaire : retirer la règle de `_common.mjs` fait échouer les cas « confirmation ».

## Migration Plan

Fusionner ; les hooks s'appliquent quand le dossier principal est à jour. Aucune route touchée. Retour : annuler le commit.

## Risks / Trade-offs

- [Un script écrit le manifeste sans passer par les gardes] → limite documentée dans `.claude/README.md`, avec les autres.

## Open Questions

Aucune.

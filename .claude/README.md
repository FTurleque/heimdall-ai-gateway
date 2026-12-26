# Configuration des assistants (Claude Code)

Elle permet de faire évoluer HEIMDALL, de corriger ses bugs, de l'auditer et de le qualifier, avec les règles du dépôt ([`CLAUDE.md`](../CLAUDE.md)) appliquées par des agents, des skills, des rules et des hooks. Les skills `openspec-*`, `adr-*` et Archgate viennent du poste : ils ne sont pas dupliqués ici.

## Utiliser le superviseur

Le superviseur lit l'état du projet, vérifie les portes (H-10 avant tout code M2, ADR accepté avant M3, aucun ADR accepté ou remplacé sans le propriétaire), pose **toutes** ses questions en une fois, répartit le travail entre les agents spécialisés, fait relire par un agent indépendant et rend un verdict « Terminé » ou « Pas terminé ». Il n'écrit ni code ni document.

| Façon | Commande |
| --- | --- |
| Dans la session courante | `/heimdall:superviser <objectif>` |
| Session dédiée | `claude --agent heimdall-superviseur` |

Un sous-agent ne peut pas en lancer d'autres : le superviseur orchestre donc depuis la session principale, jamais depuis un agent lancé par un autre.

## Relecture automatique du code

Le plugin [`code-supervisor`](https://github.com/FTurleque/ai-toolkit-registry/tree/main/plugins/code-supervisor), activé par [`settings.json`](settings.json) et réglé par [`supervisor.config.json`](supervisor.config.json), relit le code écrit quand un agent rend la main et le renvoie corriger sur un constat `CRITICAL`. Il est distinct de l'agent `heimdall-superviseur`.

- Fin de sous-agent : analyse statique, locale.
- Fin de l'agent principal : analyse statique et relecture par modèle (`claude -p`), qui envoie le diff à Anthropic et consomme des jetons. C'est un outil de développement : la règle « aucun appel payant » porte sur la passerelle et ses recettes.
- Les rapports vont dans `docs/project/rapport-supervisor/`, dossier local non versionné.
- Il demande Python sur le poste. `SUPERVISOR_NO_LLM=1` coupe la relecture par modèle pour une exécution.

## Commandes

| Commande | Usage |
| --- | --- |
| `/heimdall:superviser <objectif>` | Orchestre un objectif de bout en bout |
| `/heimdall:statut` | Branche, PR, OpenSpec, état de H-10 et des portes, trois prochaines actions |
| `/heimdall:evoluer <besoin>` | Exigence OpenSpec, développement test d'abord, relecture, documentation, contrôles |
| `/heimdall:corriger <symptôme>` | Reproduction, cause racine, correctif minimal, non-régression |
| `/heimdall:auditer [portée]` | Audit en lecture seule, constats prouvés |
| `/heimdall:revue [PR ou branche]` | Relecture indépendante d'un diff |
| `/heimdall:doc <sujet>` | arc42, diagrammes, OpenSpec, traçabilité |
| `/heimdall:adr <décision>` | Filtre de pertinence puis brouillon d'ADR `Proposé` |
| `/heimdall:qualifier <windows ou compose>` | Qualification d'un profil, recettes T01 à T10 |
| `/heimdall:mesurer <m0, m1 ou test>` | Rejeu d'une mesure du banc |
| `/heimdall:verifier [portée]` | Contrôles adaptés aux fichiers modifiés |
| `/heimdall:ci [PR]` | Lecture et classement des échecs de la CI |
| `/heimdall:pr [titre]` | Commits, branche, PR ; ne fusionne jamais |

## Agents

| Agent | Rôle | Modèle | Écrit |
| --- | --- | --- | --- |
| `heimdall-superviseur` | Orchestration, portes, questions groupées, compte rendu | opus | non |
| `heimdall-developpeur` | Évolution, tests d'abord | sonnet | code et tests |
| `heimdall-correcteur` | Bug : reproduction, cause, correctif | sonnet | code et tests |
| `heimdall-auditeur` | Audit en lecture seule | opus | non |
| `heimdall-relecteur` | Relecture indépendante | sonnet | non |
| `heimdall-documentaliste` | arc42, OpenSpec, ADR `Proposé`, traçabilité | sonnet | documents |
| `heimdall-qualification` | Qualifications et mesures, rapports de `docs/benchmarks/` | sonnet | rapports |
| `heimdall-controleur` | Exécution des contrôles, lecture de la CI | haiku | non |

[`agent-memory/archgate-developer/`](agent-memory/archgate-developer/MEMORY.md) est la mémoire de l'agent `developer` du plugin Archgate, installé sur le poste : le dépôt versionne sa mémoire, pas l'agent.

## Skills

`heimdall-routage-documentaire` (où écrire quoi, portes), `heimdall-verification` (contrôles par portée), `heimdall-correction-bug`, `heimdall-audit`, `heimdall-qualification-mesures`, `heimdall-pr-ci`.

## Rules

`arc42-architecture`, `gouvernance`, `confidentialite-local` et `langue-et-commits` s'appliquent partout ; les autres s'appliquent par chemin : `java-prototype`, `banc-et-mesures`, `openspec`, `documentation`, `ci-et-scripts`, `configuration-assistants`.

## Garde-fous

Les permissions de [`settings.json`](settings.json) autorisent la lecture et les contrôles locaux ; appels HTTP, tags, publication et réécriture locale de l'historique demandent une confirmation. `git push`, création et fusion de PR, archivage OpenSpec et suppression de branches n'ont pas de règle dans ce fichier : le mode de permissions du poste s'applique, et leur validation suit la section Livraison de [`gouvernance`](rules/gouvernance.md), qui couvre les campagnes FURY approuvées ; les poussées forcées, `--admin`, `--no-verify`, `openspec init --scope project` et la lecture des secrets sont refusés.

| Hook | Événement | Effet |
| --- | --- | --- |
| `guard-bash.mjs` | Avant Bash et PowerShell | **Refuse** : push vers `main`, push forcé, `--no-verify`, `openspec init` hors scope global, `gh pr merge --admin`, suppression ou réécriture d'un ADR depuis le shell, lecture ou écriture d'un fichier de secret (`.env.example` passe), appel à une API de modèle payante. **Demande** : `reset --hard`, `clean -f`, `openspec archive` hors d'une campagne FURY approuvée qui livre ce changement, écriture vers les hooks ou les réglages, écriture d'un manifeste de campagne FURY, hôte hors boucle locale avec ou sans schéma, `node -e`, `python -c`, `nc`, `gh api` qui modifie (un champ sans méthode vaut POST), `gh pr checkout`, `--output` de `git diff`, `git log` et `git show`. **Juge comme une commande** : le texte de `eval` et `Invoke-Expression`. **Avertit** : commit hors Conventional Commits |
| `guard-paths.mjs` | Avant Edit, Write, MultiEdit | **Refuse** : fichiers de secrets, sorties générées, chemin personnel ou jeton dans le texte. **Demande** : réécriture d'un ADR figé, statut `Accepté` écrit par un assistant, changement archivé, configuration des assistants, accord écrit dans un manifeste de campagne FURY |
| `post-edit.mjs` | Après Edit, Write, MultiEdit | **Avertit** : index des ADR, arc42 pour un fichier structurant, marqueur M2 avant la fin de H-10, marqueur M3, hôte non local, affectation qui ressemble à un secret |
| `session-start.mjs` | Début de session | Rappel des portes et de l'état de H-10 |

Les deux gardes lisent la même liste de chemins protégés, dans [`_common.mjs`](hooks/_common.mjs) : un fichier de secret, un hook ou un réglage reçoit la même décision par l'outil d'édition et par le shell. Les autres règles d'édition (sorties générées, changements archivés, texte écrit) ne valent que pour l'outil d'édition.

Les hooks échouent ouverts : une erreur interne laisse passer l'action. Ils jugent ce qui est énuméré, d'où les permissions en première ligne. Limites connues, qui passent sans décision :

- substitutions de commande, variables, alias, fonctions, `xargs`, expansions `{a,b}` et blocs PowerShell `{ … }` ;
- effet d'un `cd` placé dans la même commande sur les chemins relatifs qui suivent, sauf pour un manifeste de campagne ;
- lecture d'un secret par un programme hors liste (`grep`, `awk`, `source`, `Select-String`) et écriture par `rsync`, `tar`, `sort -o`, `find -delete`, `find -exec rm {}` ou `git apply` ;
- copie ou déplacement d'un dossier parent d'un chemin protégé ;
- code reçu sur l'entrée standard (`node -`, `bash < fichier`), fichier de script exécuté, appels .NET de PowerShell et interpréteurs autres que Node et Python ;
- branche de PR placée par `git fetch` puis `git checkout`, que couvre la règle écrite de [`gouvernance.md`](rules/gouvernance.md#code-reçu-dune-pr).

**Accord sur une campagne FURY** : `"approved": true` dans `docs/project/sprints/campaigns/` vaut validation du push et de la fusion ([gouvernance](rules/gouvernance.md#livraison)). L'outil d'édition demande confirmation quand le contenu final porte cet accord ou ne peut pas être calculé ; le shell, pour une écriture dans ce dossier, car le contenu final n'y est pas lu. Copier un manifeste de ce dépôt vers un de ses worktrees passe, y compris après un `cd` littéral dans la même commande : l'accord se confirme à l'écriture de la source. `git checkout`, `git restore`, une suppression et une lecture passent. Une copie dont la source est une variable demande confirmation.

Dans le worktree de cette campagne (`.claude/worktrees/fury-<campagne>`, et `fury-<campagne>-c<rang>` pour un changement), l'accord supprime deux demandes : l'archivage OpenSpec d'un changement du plan, et la modification d'un ADR listé par son chemin exact dans `authorized_files`. La confirmation de l'accord affiche cette liste. Un hook ou un réglage des assistants demande toujours confirmation, même listé. L'effet prend fin avec le worktree.

**Décision du propriétaire sur un ADR** : accepter un ADR ou réécrire un ADR figé déclenche une demande de confirmation, que le propriétaire accorde ou refuse dans l'application. Lister l'identifiant dans `.claude/settings.local.json` (non versionné) supprime la demande pour cet ADR seulement ; la variable se lit au démarrage de la session.

```json
{ "env": { "HEIMDALL_ADR_DECISION": "SEC-001" } }
```

### Où se juge l'écriture d'un manifeste ?

**Type** : `C4Component` · **Portée** : les deux gardes d'écriture

```mermaid
C4Component
    title Garde de l'accord d'une campagne

    Person(proprietaire, "Propriétaire", "Accorde ou refuse")

    Container_Boundary(garde, "Garde-fous des assistants") {
        Component(rulesPaths, "rules-paths.mjs", "Node.js", "Juge le contenu final d'une édition")
        Component(rulesBash, "rules-bash.mjs", "Node.js", "Juge les écritures par le shell")
        Component(common, "_common.mjs", "Node.js", "Reconnaît un manifeste et son accord")
    }

    Rel(rulesPaths, common, "Reconnaît le manifeste")
    Rel(rulesBash, common, "Reconnaît le manifeste")
    Rel(rulesPaths, proprietaire, "Demande confirmation")
    Rel(rulesBash, proprietaire, "Demande confirmation")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

La reconnaissance vit dans `_common.mjs` : les deux gardes protègent les mêmes fichiers.

### Quand l'écriture d'un manifeste demande-t-elle une confirmation ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : les deux gardes d'écriture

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

## Vérifier cette configuration

```powershell
node --test ".claude/hooks/tests/*.test.mjs"
```

Chaque règle a au moins un cas qui bloque et un cas qui laisse passer. Modifier un hook ou `settings.json` demande de rejouer ces tests ; la CI les exécute à chaque pull request dans les jobs « Fondations », sous Windows et Linux.

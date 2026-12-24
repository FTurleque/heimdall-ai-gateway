# Design

**Profil** : complet

## Context

Besoin et preuves : `proposal.md`. Règle applicable : une affirmation d'état cite sa preuve et ne recopie pas le rapport (`.claude/rules/documentation.md`).

## Goals / Non-Goals

**Goals:** un fait, une source ; un lecteur obtient le même état quelle que soit la page d'entrée.

**Non-Goals:** réorganiser la documentation.

## Composants et contrats

| Information | Source unique | Pages qui y renvoient |
| --- | --- | --- |
| Résultat de l'essai vectoriel | `docs/benchmarks/m2/essai-reel-vecteurs.md` | état, backlog, intégration, arc42 03, 05, 06, 08, scénarios, `docs/architecture/diagrams/local-embeddings.md` |
| État des jalons | `docs/project/STATUS.md` | README, feuille de route, configuration OpenSpec |
| Statut d'une exigence | `docs/project/TRACEABILITY.md` | scénarios qualité |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quel contrôle lit quels documents ? | Contrôles et CI, Garde-fous des assistants | — | `docs/developer/controles.md` |
| Séquence | UML | Non applicable : remplacée par l'activité : le changement modifie un script de contrôle | — | — | — |
| Classes | UML | Non applicable : scripts Node, sans classe | — | — | — |
| États | UML | Quand un risque change-t-il d'état ? | Contrôles et CI (registre des risques) | — | `docs/architecture/risks/register.md` |
| Activité | flowchart, adaptation UML | Un fichier Markdown est-il contrôlé ? | Contrôles et CI | — | `docs/developer/controles.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun code Java | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ajoutés | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ou secret | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe | — | — | — |
| Stockage | entité-relation | Non applicable : aucune donnée | — | — | — |

### Quel contrôle lit quels documents ?

**Type** : `C4Component` · **Portée** : existant, sauf la relation vers `.claude/` (cible) · **Constat** : AUD-DOC-15

```mermaid
C4Component
    title Contrôles de la documentation

    Container_Boundary(verify, "scripts/foundation/verify.mjs") {
        Component(documents, "documents()", "Node.js", "Modifié : liste les fichiers Markdown")
        Component(links, "Contrôle links", "Node.js", "Existant : liens relatifs et ancres")
        Component(mermaid, "Contrôle mermaid", "Node.js", "Existant : syntaxe des diagrammes")
        Component(negatifs, "negative.test.mjs", "Node.js", "Modifié : un lien cassé dans .claude/ doit échouer")
    }
    Container_Ext(docs, "docs, openspec, prototypes, benchmarks", "Markdown", "Existant : déjà lus")
    Container_Ext(claude, ".claude", "Markdown", "Cible : lu, sauf worktrees")

    Rel(links, documents, "Demande la liste")
    Rel(mermaid, documents, "Demande la liste")
    Rel(documents, docs, "Parcourt")
    Rel(documents, claude, "Parcourt")
    Rel(negatifs, links, "Provoque un échec")

    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
```

Une seule fonction décide du périmètre : l'étendre suffit aux deux contrôles.

### Un fichier Markdown est-il contrôlé ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Constat** : AUD-DOC-15

```mermaid
flowchart TD
    debut(["Fichier .md du dépôt"]) --> racine{"À la racine ou dans<br/>un dossier déclaré ?"}
    racine -->|Non| ignore(["Non contrôlé"])
    racine -->|Oui| exclu{"node_modules, target, work<br/>ou .claude/worktrees ?"}
    exclu -->|Oui| ignore
    exclu -->|Non| lien{"Liens et ancres résolus ?"}
    lien -->|Non| echec(["Échec, fichier et lien nommés"])
    lien -->|Oui| schema{"Diagrammes lisibles ?"}
    schema -->|Non| echec
    schema -->|Oui| conforme(["Conforme"])
```

`.claude/worktrees/` contient des copies du dépôt : les lire signalerait les défauts d'une autre branche.

### Quand un risque change-t-il d'état ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible, registre des risques et de la dette · **Constat** : AUD-DOC-08

```mermaid
stateDiagram-v2
    state "Ouvert" as ouvert
    state "Accepté" as accepte
    state "Clos" as clos
    [*] --> ouvert: risque identifié
    ouvert --> clos: preuve liée
    ouvert --> accepte: décision du propriétaire et raison
    accepte --> ouvert: événement de révision atteint
    clos --> [*]
```

Une échéance passée sans preuve laisse le risque ouvert : elle se remplace par un événement à venir.

## Decisions

- **D1 — Étendre `documents()` à `.claude/` avant les corrections**, sauf `worktrees/`, qui contient des copies du dépôt. Les corrections suivantes sont alors contrôlées.
- **D2 — Citer le rapport, sans ses chiffres.** Une page d'état dit « essayé sur Ollama réel, profil GPU qualifié », avec le lien. Les points indéterminés du rapport restent indéterminés.
- **D3 — Un chiffre de test porte sa date et son job.** Il décrit une exécution, pas l'état permanent du dépôt.
- **D4 — `openspec/config.yaml` et `.claude/rules/gouvernance.md` renvoient à `STATUS.md`** et ne gardent que les règles stables. [Existant vérifié] La configuration le fait. Écarté : recopier l'état, qui se périme. Une archive OpenSpec ne se corrige pas : son texte date de sa clôture. Le contexte de `openspec/config.yaml` cite l'état de R-01 : il suit le registre et dit « accepté ».
- **D5 — Trois états au registre : ouvert, clos, accepté**, avec la preuve ou la raison. Une échéance passée sans preuve se remplace par un événement à venir. Un identifiant n'est jamais réutilisé : D-04 reste vacant et le registre le dit.
- **D6 — QS-04 et QS-08 deviennent « Partiel »**, avec ce qui reste indéterminé : l'index d'une application pour T08, l'installation du porteur pour T10.

## Sécurité et confidentialité

Non applicable : aucune donnée nouvelle.

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-DOC-15 | `verify --only=links,mermaid` et test négatif sur un lien cassé dans `.claude/` |
| AUD-DOC-02, AUD-DOC-07, AUD-DOC-10 | Recherche des formulations contredites : aucune occurrence hors archives |
| AUD-DOC-04 | Lien vers le job du commit cité |
| AUD-DOC-08, AUD-DOC-09 | Relecture par un agent indépendant : chaque état a sa preuve |

## Migration Plan

Une PR documentaire. Retour : annuler les commits. Le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Les pages dérivent de nouveau] → moins de copies ; le test de lecture de `STATUS.md` (H-22) protège la porte H-10.
- [Un risque clos à tort] → clôture seulement avec un lien ; exposition validée par le propriétaire.

## Open Questions

- Aucune. D-04 désignait la « Sonde qui vérifie la présence du modèle, pas son chargement », échéance H-06 ; le commit `856408d` a retiré l'entrée.

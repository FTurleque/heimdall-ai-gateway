# Vues UML du banc de mesure

Capacités : [`gateway-evaluation`](../../openspec/specs/gateway-evaluation/spec.md) (EVAL-01 à EVAL-11) et [`delegation-evaluation`](../../openspec/specs/delegation-evaluation/spec.md) (DEL-01 à DEL-06). Le banc n'est pas un bloc de HEIMDALL : ses vues restent ici. Mode d'emploi : [banc de mesure](README.md).

| Vue | Où |
| --- | --- |
| Composants (C4) | [Composants d'une campagne](#composants-dune-campagne) |
| Activité | [Campagne](#activité--campagne), [admissibilité et classement](#activité--admissibilité-et-classement), [conclusion de l'étude](#activité--conclusion-de-létude) |
| États | [Unité de mesure](#états--unité-de-mesure) |
| Séquence avec refus | [Demande au simulateur](#séquence--demande-au-simulateur), [délégation](#séquence--délégation) |
| Cas d'utilisation | Non applicable : l'exploitant est le seul acteur, ses commandes sont dans le [mode d'emploi](README.md#reproduire) |
| Classes | Non applicable : modules de fonctions Node, sans classe |
| Déploiement | Tout tourne sur le poste, en boucle locale ; ports dans `benchmarks/src/config.mjs` |
| Stockage | Fichiers JSON par unité, sans relation entre eux |

## Composants d'une campagne

**Question** : Quels modules mesurent un candidat ?

**Type** : `C4Component` · **Portée** : existant, commande `simule` ou `reel` · **Exigences** : EVAL-01, EVAL-03, EVAL-05, EVAL-07

```mermaid
C4Component
    title Banc de mesure — campagne

    Person(exploitant, "Exploitant", "Lance et arrête une campagne")

    Container_Boundary(banc, "Banc de mesure") {
        Component(bench, "bench.mjs", "Node.js", "Lit la commande et relit le manifeste gelé")
        Component(runner, "runner.mjs", "Node.js", "Planifie, exécute et reprend les unités")
        Component(processes, "processes.mjs", "Node.js", "Démarre, échantillonne et arrête les processus")
        Component(store, "store.mjs", "Node.js", "Écrit une unité de façon atomique")
        Component(report, "report.mjs", "Node.js", "Exporte CSV, JSON et Markdown")
        Component(stats, "stats.mjs", "Node.js", "Calcule percentiles, notes et classement")
        Component(simulator, "simulator.mjs", "Node.js", "Simule un moteur à délai fixe")
        Component(engine, "engine.mjs", "Node.js", "Démarre un moteur dédié, cloud désactivé")
    }

    System_Ext(candidat, "Candidat mesuré", "Ollama direct, LiteLLM, Portkey ou prototype")
    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")

    Rel(exploitant, bench, "Lance une commande")
    Rel(bench, runner, "Exécute la campagne")
    Rel(bench, simulator, "Démarre, profil simulé")
    Rel(bench, engine, "Démarre, profil réel")
    Rel(bench, report, "Exporte")
    Rel(runner, processes, "Démarre et échantillonne")
    Rel(runner, store, "Enregistre une unité")
    Rel(runner, candidat, "Envoie le corpus", "HTTP, boucle locale")
    Rel(report, stats, "Calcule")
    Rel(engine, ollama, "Démarre et contrôle", "Processus et HTTP")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Le candidat appelle le simulateur ou le moteur dédié selon le profil. La mesure et le calcul sont séparés : exporter ne relance aucune demande.

## Activité : campagne

**Question** : Quand une campagne démarre-t-elle, reprend-elle ou s'arrête-t-elle ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant · **Exigences** : EVAL-01, EVAL-07, EVAL-11

```mermaid
flowchart TD
    debut(["simule ou reel"]) --> locale{"Moteur en boucle locale ?"}
    locale -->|Non| refus["Refus, aucun appel"]
    locale -->|Oui| gel{"Empreintes égales au gel ?"}
    gel -->|Non| modifie["Refus, éléments modifiés nommés"]
    gel -->|Oui| reste{"Unité manquante ?"}
    reste -->|Non| fin(["Campagne terminée"])
    reste -->|Oui| arret{"Arrêt demandé ou<br/>moins de 2 Gio libres ?"}
    arret -->|Oui| interrompue(["Interrompue, reprise possible"])
    arret -->|Non| mesure["Mesure l'unité"]
    mesure --> ecrit["Écrit l'unité entière"]
    ecrit --> reste
```

Un arrêt pendant une unité la jette : elle se rejoue depuis son début et ne compte jamais deux fois.

## États : unité de mesure

**Question** : Quand une unité compte-t-elle dans les résultats ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : existant, un fichier par profil, phase, série, candidat et concurrence · **Exigences** : EVAL-04, EVAL-07

```mermaid
stateDiagram-v2
    state "Manquante" as manquante
    state "En cours" as enCours
    state "Terminée" as terminee
    [*] --> manquante
    manquante --> enCours: tour de l'unité
    enCours --> manquante: arrêt, lignes jetées
    enCours --> terminee: fichier écrit en une fois
    terminee --> [*]: exportée
```

Les échecs et les délais dépassés sont des lignes d'une unité terminée : ils ne la font pas rejouer.

## Séquence : demande au simulateur

**Question** : Que rend le simulateur, et que retient-il ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant · **Exigences** : EVAL-03, EVAL-05, EVAL-06

```mermaid
sequenceDiagram
    autonumber
    participant runner as runner.mjs
    participant candidat as Candidat mesuré
    participant simulator as simulator.mjs

    runner->>candidat: Article synthétique
    candidat->>simulator: POST /api/chat
    simulator->>simulator: Compte la demande et garde une empreinte
    alt Mode ok
        simulator-->>candidat: Contenu constant après le délai
        candidat-->>runner: Réponse, ligne OK
    else Erreur, corps mal formé ou coupure
        simulator--xcandidat: Panne configurée
        candidat-->>runner: Échec, ligne ERREUR
    else Blocage
        runner->>runner: Délai du client dépassé, ligne DELAI
    else Client parti
        simulator->>simulator: Compte une annulation, sert la suivante
    end
```

Une ligne porte un statut et des durées, jamais le texte ni le résumé.

## Activité : admissibilité et classement

**Question** : Quand un candidat est-il classé ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `admissibility` et `rank` · **Exigences** : EVAL-09, EVAL-10

```mermaid
flowchart TD
    debut(["Six contrôles éliminatoires"]) --> echec{"Un contrôle échoué ?"}
    echec -->|Oui| elimine["Candidat éliminé"]
    echec -->|Non| tous{"Tous réussis ?"}
    tous -->|Non| inconnu["Admissibilité indéterminée"]
    tous -->|Oui| admissible["Candidat admissible"]
    inconnu --> suspendu(["Classement suspendu,<br/>manques nommés"])
    admissible --> notes{"Cinq notes présentes pour<br/>chaque candidat non éliminé ?"}
    notes -->|Non| suspendu
    notes -->|Oui| classe(["Classement publié"])
```

Un contrôle non exécuté suspend le classement entier : il ne vaut ni réussite ni élimination.

## Séquence : délégation

**Question** : Que reçoit le moteur local sur le chemin C ?

**Type** : `sequenceDiagram` (UML) · **Portée** : existant, étude H-19 close · **Exigences** : DEL-04, DEL-05

```mermaid
sequenceDiagram
    autonumber
    participant session as Session Claude Code
    participant adapter as adapter.mjs
    participant ollama as Ollama

    session->>adapter: deleguer, fichiers et consigne
    adapter->>adapter: Contrôle l'adresse et le cloud du moteur
    alt Moteur non local ou cloud non désactivé
        adapter-->>session: Erreur, aucun fichier lu
    else Fichier hors du répertoire autorisé
        adapter-->>session: Erreur, rien envoyé au moteur
    else Entrées acceptées
        loop Pour chaque morceau
            adapter->>ollama: POST /api/chat
            ollama-->>adapter: Relevé
        end
        opt Plusieurs morceaux
            adapter->>ollama: Réduit les relevés
            ollama-->>adapter: Synthèse
        end
        adapter-->>session: Synthèse bornée
    end
    adapter->>adapter: Note compteurs, durée et statut
```

La session, elle, envoie ses missions synthétiques à Anthropic : seule la lecture déléguée reste sur le poste.

## Activité : conclusion de l'étude

**Question** : Comment les seuils du propriétaire décident-ils ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : existant, `verdict` · **Exigences** : DEL-02, DEL-03, DEL-05, DEL-06

```mermaid
flowchart TD
    debut(["Mesures des chemins A, B et C"]) --> criteres["Réduction face au meilleur de A et B<br/>Inventions du chemin C<br/>Hausse des échecs d'ARGOS"]
    criteres --> manque{"Un seuil est-il manqué ?"}
    manque -->|Oui| arret(["Arrêt"])
    manque -->|Non| complet{"Les trois mesures<br/>existent-elles ?"}
    complet -->|Non| indetermine(["Indéterminé"])
    complet -->|Oui| poursuite(["Poursuite"])
```

Le propriétaire a retenu l'arrêt le 17 décembre 2026 ([rapport H-19](h19/rapport.md)).

## Preuves

Tests de `benchmarks/tests/` : `runner`, `store`, `simulator`, `stats`, `controls` et `delegation`. Résultats publiés : [M0](m0/rapport-m0.md), [H-19](h19/rapport.md).

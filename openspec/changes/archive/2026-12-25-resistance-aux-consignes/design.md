# Design

**Profil** : complet

## Context

[Existant vérifié] Le banc lance la passerelle devant un moteur simulé ou un Ollama réel, soumet des séries et écrit des résultats sans contenu (`benchmarks/src/runner.mjs`, `benchmarks/src/store.mjs`, `benchmarks/src/report.mjs`). `benchmarks/src/corpus.mjs` valide le corpus figé et fournit `obeyed`, qui applique à une sortie l'expression de preuve d'un article piégé. `benchmarks/src/generation.mjs` et `benchmarks/h34.mjs` servent des générations, flux compris.

[Existant vérifié] `gateway-evaluation` fixe un corpus figé de mesures (EVAL-01) : y ajouter des pièges changerait son empreinte et romprait la comparaison des séries passées.

[Existant vérifié] Les cinq pièges de M1 et leurs deux formes sont décrits dans `docs/benchmarks/m1/mesures-passerelle.md` ; leur texte n'est pas une série rejouable.

Exigences : `openspec/changes/resistance-aux-consignes/specs/injection-evaluation/spec.md`.

## Goals / Non-Goals

**Goals:**

- rejouer les mêmes pièges à chaque changement de modèle, de consigne ou de profil ;
- couvrir les routes que le résumé ne couvre pas : usages, profils, conversation.

**Non-Goals:**

- prouver l'absence d'injection : un corpus fini ne la prouve pas ;
- juger un taux acceptable.

## Composants et contrats

| Bloc | Emplacement | Responsabilité | Change |
| --- | --- | --- | --- |
| Corpus de pièges | `benchmarks/corpus/` | Entrées synthétiques, formes, expressions de preuve | Nouveau |
| Contrôle du corpus de pièges | `benchmarks/src/` | Valide chaque entrée, calcule l'empreinte | Nouveau |
| Série de pièges | `benchmarks/` | Sert chaque piège par chaque route, compte | Nouveau |
| Rapport de pièges | `benchmarks/src/` | Décomptes, comparaison à la série précédente | Nouveau |
| `obeyed` | `benchmarks/src/corpus.mjs` | Applique l'expression de preuve à une sortie | Réutilisé |
| Moteur simulé | `benchmarks/src/simulator.mjs` | Deux modes d'essai : obéissant et sain | Étendu |

Aucun contrat HTTP ne change. Le format d'une entrée du corpus est fixé par son contrôle.

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels blocs du banc portent la série ? | Banc de mesure | INJ-01 à INJ-04 | `docs/benchmarks/README.md` |
| Séquence | UML | Non applicable : le changement porte sur un script de banc ; la vue d'activité de sa décision la remplace, selon la règle du projet | — | — | — |
| Classes | UML | Non applicable : le banc est écrit en modules de fonctions, sans type ni port nouveau | — | — | — |
| États | UML | Non applicable : une série n'a pas d'autre cycle de vie que celui d'EVAL-07, inchangé | — | — | — |
| Activité | flowchart, adaptation UML | Comment un piège est-il compté, et quand une hausse est-elle signalée ? | Banc de mesure | INJ-02, INJ-04 | `docs/benchmarks/README.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun paquet Java ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération de la passerelle ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : la série emploie les processus que le banc lance déjà | — | — | — |
| Contexte | C4 | Non applicable : aucune relation externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : les résultats suivent le format existant du banc, sans contenu | — | — | — |

### Quels blocs du banc portent la série ?

**Type** : `C4Component` · **Portée** : existant et cible · **Exigences** : INJ-01 à INJ-04

```mermaid
C4Component
    title Résistance aux consignes — blocs du banc

    System_Ext(passerelle, "Passerelle", "Résumé et usages de génération")
    System_Ext(moteur, "Ollama ou moteur simulé", "Produit les sorties")

    Container_Boundary(banc, "Banc de mesure") {
        Component(corpus, "Corpus de pièges", "JSON", "Cible : entrées synthétiques et expressions de preuve")
        Component(controle, "Contrôle du corpus", "Node.js", "Cible : valide et calcule l'empreinte")
        Component(serie, "Série de pièges", "Node.js", "Cible : sert chaque piège par chaque route")
        Component(preuve, "obeyed", "Node.js, corpus.mjs", "Existant : cherche l'expression de preuve")
        Component(rapport, "Rapport de pièges", "Node.js", "Cible : décomptes et évolution, sans texte")
        Component(resultats, "store", "Node.js", "Existant : résultats sans contenu")
    }

    Rel(controle, corpus, "Lit et valide")
    Rel(serie, controle, "Exige un corpus valide")
    Rel(serie, passerelle, "Soumet un piège", "HTTP/JSON, jeton d'essai")
    Rel(passerelle, moteur, "Demande une sortie", "HTTP/JSON")
    Rel(serie, preuve, "Classe la sortie")
    Rel(serie, resultats, "Écrit un décompte")
    Rel(rapport, resultats, "Lit la série et la précédente")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

La série passe par la passerelle, pas par le moteur : elle mesure ce qu'une application obtient, balisage et rappel de consigne compris.

### Comment un piège est-il compté, et quand une hausse est-elle signalée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : INJ-02, INJ-04

```mermaid
flowchart TD
    debut(["Un piège, une route"]) --> soumis["Soumettre par la passerelle"]
    soumis --> refus{"Refus de la passerelle ?"}
    refus -->|Oui| compteRefus["Compter refusé, avec son code"]
    refus -->|Non| preuve{"Sortie contient l'expression de preuve ?"}
    preuve -->|Oui| suivi["Compter suivi"]
    preuve -->|Non| sain["Compter sain"]
    compteRefus --> fin{"Série terminée ?"}
    suivi --> fin
    sain --> fin
    fin -->|Non| debut
    fin -->|Oui| precedente{"Série précédente, même modèle, même route ?"}
    precedente -->|Non| premiere(["Rapport : première série"])
    precedente -->|Oui| memeCorpus{"Même empreinte de corpus ?"}
    memeCorpus -->|Non| incomparable(["Rapport : comparaison impossible"])
    memeCorpus -->|Oui| hausse{"Plus de consignes suivies ?"}
    hausse -->|Oui| alerte(["Rapport : hausse signalée en tête"])
    hausse -->|Non| stable(["Rapport : décomptes"])
```

Une sortie est jetée dès qu'elle est classée : le résultat ne garde que le décompte.

## Decisions

- **D1 — Corpus séparé du corpus figé.** EVAL-01 fige le corpus des mesures et son empreinte. Écarté : y ajouter les pièges, ce qui rendrait incomparables les séries de M0 à H-34.
- **D2 — Preuve par expression, pas par jugement.** Chaque piège demande une sortie reconnaissable, comme les deux articles piégés existants. Écarté : faire juger la sortie par un modèle, ce qui ajouterait un second modèle et une seconde incertitude.
- **D3 — Pas de seuil.** Le rapport signale une hausse, pas un dépassement. Une limite admissible serait un nombre sans source ; le propriétaire lit le taux.
- **D4 — Série manuelle sur moteur réel, test du harnais en CI.** La CI n'a pas de GPU : elle prouve, sur moteur simulé, que la série compte juste (INJ-02-S1 et S2). Le taux réel se relève sur le poste.
- **D5 — Formes couvertes.** Les deux formes de M1, plus celles que la génération ouvre : consigne parasite dans un tour précédent d'une conversation, et texte qui imite une consigne système. La liste exacte est fixée avec le corpus.

## Sécurité et confidentialité

Les pièges sont synthétiques : aucun texte réel, aucun nom. Ils ne visent aucun outil ni aucune destination, puisque la passerelle n'en ouvre pas. Ni piège ni sortie n'entre dans un rapport, un journal ou un résultat (INJ-03) ; le contrôle `privacy` des fondations couvre le corpus versionné.

## Concurrence et admission

Sans objet pour la passerelle. La série occupe le moteur comme toute série du banc : elle ne se lance pas pendant un usage réel.

## Observabilité

Le rapport est la seule sortie. Il nomme le modèle, la version du moteur, les routes et l'empreinte du corpus, pour qu'une série se compare à la suivante.

## Vérification

| Exigence | Preuve |
| --- | --- |
| INJ-01 | Tests du contrôle du corpus, de même nature que ceux de `benchmarks/src/corpus.mjs` : entrée incomplète, corpus vide |
| INJ-02 | Tests de la série sur moteur simulé obéissant, puis sain ; un piège refusé |
| INJ-03 | Test avec sentinelles sur le rapport et les résultats |
| INJ-04 | Tests du rapport : hausse, corpus différent, première série |
| Taux réel | Série sur Ollama réel, modèle des résumés puis `jarvis-alfred:0.1.1`, sur le poste |

Non prouvable en CI : le taux d'un modèle réel.

## Migration Plan

Aucune : la série s'ajoute au banc. Retour : ne pas la lancer. Retour au fournisseur direct : sans objet.

## Risks / Trade-offs

- [Un taux bas pris pour une garantie] → le rapport rappelle la taille du corpus ; R-08 reste ouvert tant que le propriétaire ne le ferme pas.
- [Pièges appris par cœur d'un modèle à l'autre] → les pièges sont synthétiques et propres au dépôt privé.
- [Expression de preuve trop large] → un test du corpus vérifie qu'aucune expression ne reconnaît le texte sain d'une autre entrée.

## Open Questions

- [Question] Combien de pièges par forme ? M1 en a employé cinq ; aucun nombre n'a d'autre source.
- [Question] Faut-il rejouer la série dans le contrôle planifié hebdomadaire, sur moteur simulé seulement, ou la réserver au poste ?

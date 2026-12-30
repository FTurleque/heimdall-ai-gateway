# Design

**Profil** : complet

## Context

[Existant vérifié] `traceability` compte les exigences, contrôle chaque ligne de la matrice et la carte des capacités dans une seule fonction. `controlCandidate` prépare un candidat, joue ses contrôles et arrête tout, dans une fonction de 122 lignes. `benchmarks/tests/controls.test.mjs` couvre le verdict final, pas cette fonction : seule la commande `run controles` l'exerce.

## Goals / Non-Goals

**Goals:** un code plus simple à relire, avec une sortie identique.

**Non-Goals:** amener à zéro le compte d'un outil d'analyse.

## Composants et contrats

Tri des remarques SonarQube :

| Remarque | Décision | Raison |
| --- | --- | --- |
| `scripts/foundation/verify.mjs:250`, S3776 | Oui | Contrôle qui bloque chaque livraison, filet de tests en place |
| `benchmarks/h50.mjs:84`, S1994 | Oui | La condition d'arrêt et la limite se lisent à deux endroits |
| `benchmarks/src/rapport-pieges.mjs:66`, S4624 | Oui | Extraction d'une ligne, texte couvert par des tests |
| `benchmarks/src/lectures.mjs:5`, `scripts/foundation/verify.mjs:89` et `:91`, S7776 | Oui | Sans gain mesurable ; remarque éteinte par une modification d'une ligne |
| `benchmarks/src/stats.mjs:39`, S2681 | Non | Fausse alerte : le code est juste |

Tri du rapport du superviseur :

| Signalement | Décision | Raison |
| --- | --- | --- |
| `controlCandidate`, complexité 38 | Oui, sous condition | Plus grande fonction du banc ; exige une référence avant modification |
| Douze « secrets en dur » | Non | Jetons fictifs du banc |
| Appels `fetch` « non attendus » | Non | Chaque promesse est attendue ou rendue à l'appelant |
| Retours `null` et exception changée en état | Non | Voulus : une donnée absente se publie « indéterminé » |
| `createObserver`, complexité 16 | Non | Un point au-dessus du seuil ; état partagé que le découpage disperserait |
| `trapSeries`, complexité annoncée 21 | Non | Quinze lignes de fonctions courtes : compte additionné par l'outil |
| `benchmarks/h10.mjs`, plus de 800 lignes | Non | Seule preuve : la recette Docker réelle |
| Imbrications des fonctions `real()` | Non | Ouverture et fermeture du moteur, de l'observateur et de la passerelle |
| `docs/api/heimdall.yaml`, 986 lignes | Non | Contrat en un seul fichier, contrôlé par `verify --only=openapi` |
| Trois blocs répétés entre `h11`, `h32`, `h34`, `h36` et `h50` | Non | Constantes et en-têtes de six à neuf lignes ; chaque script décrit sa série |
| Lignes longues, `console.log`, nombres et noms | Non | Aucun seuil du projet ; diff de masse sans effet |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Quels scripts changent ? | Contrôles et CI, Banc de mesure | — | Aucune : découpage interne |
| Séquence | UML | Non applicable : la vue d'activité la remplace, comme pour tout contrôle ou script | — | — | — |
| Classes | UML | Non applicable : aucune classe | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Quand un découpage est-il gardé ? | Contrôles et CI, Banc de mesure | — | Aucune : règle propre à ce changement |
| Paquets | flowchart, adaptation UML | Non applicable : aucun import entre modules ne s'ajoute | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni commande ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni conteneur ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Quels scripts changent ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : aucune, entretien

```mermaid
C4Component
    title Entretien du code — modules touchés

    Person(mainteneur, "Mainteneur", "Lance les contrôles et le banc")
    Container_Boundary(fondations, "Contrôles et CI") {
        Component(verify, "verify.mjs", "Node.js", "Modifié : traçabilité découpée, deux recherches")
        Component(negative, "negative.test.mjs", "Node.js", "Complété : altère le dépôt et lit le refus")
    }
    Container_Boundary(banc, "Banc de mesure") {
        Component(h50, "h50.mjs", "Node.js", "Modifié : échauffement borné")
        Component(lectures, "lectures.mjs", "Node.js", "Modifié : recherche d'une inférence, échauffement")
        Component(rapport, "rapport-pieges.mjs", "Node.js", "Modifié : texte du doute")
        Component(controls, "controls.mjs", "Node.js", "Modifié : un contrôle par fonction")
    }

    Rel(mainteneur, verify, "Lance")
    Rel(mainteneur, h50, "Lance")
    Rel(mainteneur, controls, "Lance par run controles")
    Rel(negative, verify, "Exécute sur un dépôt altéré")
    Rel(h50, lectures, "Fait décrire la série")
```

`rapport-pieges.mjs` écrit les rapports d'injection ; ses appelants ne changent pas.

### Quand un découpage est-il gardé ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : aucune, entretien

```mermaid
flowchart TD
    debut(["Fonction retenue"]) --> reference{"Sortie de référence<br/>relevée avant ?"}
    reference -->|Non| laisse(["Laisser la fonction telle quelle"])
    reference -->|Oui| decoupe["Découper sans toucher aux messages"]
    decoupe --> egal{"Sortie identique ?"}
    egal -->|Non| retire(["Annuler le découpage"])
    egal -->|Oui| garde(["Garder"])
```

## Decisions

- **D1 — Une référence avant chaque découpage.** Les tests actuels cherchent un message, pas l'ordre ni l'absence d'un autre. La sortie entière le montre.
- **D2 — Fonctions locales au module.** Aucun module ni export ne s'ajoute, sauf ce qu'un test doit appeler.
- **D3 — `controlCandidate` sous condition.** Sans candidat jouable avec un processus, aucun relevé ne prouve l'égalité : la fonction reste telle quelle.
- **D4 — Aucune désactivation dans le code.** Une fausse alerte se déclare dans SonarQube, par le propriétaire.
- **D5 — Mécanisme.** `Set` et fonctions de Node.js suffisent. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

Les références portent des messages de contrôle, des statuts et des compteurs. Elles restent hors de Git. Les jetons du banc sont fictifs.

## Concurrence et admission

Non applicable.

## Observabilité

Non applicable : les messages des contrôles restent identiques.

## Vérification

Comparaison des sorties avant et après, tests du banc et des fondations, `scripts/foundation/verify` complet.

## Migration Plan

Fusionner avant H-56. Retour : annuler le commit de la tâche en cause. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Contrôle affaibli sans bruit] → altérations du dépôt rejouées, sortie comparée en entier.
- [Série simulée relancée pour preuve] → elle remplacerait un relevé publié ; la tâche 3.1 vérifie que `docs/benchmarks/` est intact.
- [Statuts variables dans `run controles`] → deux relevés avant modification disent quels champs varient.

## Open Questions

Aucune.

# Design

**Profil** : complet

## Context

[Existant vérifié] `benchmarks/src/engine.mjs` donne `startEngineProcess` et `requireModel` ; chaque script y ajoute son `try`/`finally`, sa mémoire libre, ses variables et son relevé de `/api/version`. `benchmarks/tests/modules.test.mjs` contrôle déjà les imports et l'unicité du chemin du jar.

[Existant vérifié] Les séries H-39 se suivent : bornes communes, puis bornes réglées. Un débit qui change entre les deux se confond avec l'effet des bornes.

## Goals / Non-Goals

**Goals:** un cycle de moteur écrit une fois, et des rapports qui ne disent que ce que leurs données montrent.

**Non-Goals:** changer une valeur publiée ou une mesure passée.

## Composants et contrats

| Module de `benchmarks/src/` | Contenu après le changement |
| --- | --- |
| `engine.mjs` | `withEngine(options, action)` : mémoire libre, démarrage, modèles exigés, arrêt garanti ; `engineState` |
| `bornes.mjs` | `attempt`, seule définition, avec le contrôle d'anonymat |
| `gateway.mjs` | `jarDigest` |
| `processes.mjs` | Attente qui voit `signalCode` ; minuteur annulé |
| `attentes.mjs` (nouveau) | Attentes des séries H-25 et H-40, aujourd'hui dans les scripts |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Qui porte le cycle du moteur ? | Banc de mesure | — | `docs/benchmarks/README.md` |
| Séquence | UML | Non applicable : la vue d'activité de la décision la remplace, comme pour tout contrôle ou script | — | — | — |
| Classes | UML | Non applicable : ni port, ni valeur du domaine, ni cas d'usage ne change | — | — | — |
| États | UML | Par quels états passe un processus lancé par le banc ? | Banc de mesure | — | `docs/benchmarks/README.md` |
| Activité | flowchart, adaptation UML | Quand un écart entre deux séries se publie-t-il comme un effet ? | Banc de mesure | — | `docs/benchmarks/README.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port réseau, conteneur ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Qui porte le cycle du moteur ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
C4Component
    title Banc de mesure — modules touchés

    System_Ext(ollama, "Ollama", "Processus lancé par le banc")
    Container_Boundary(banc, "Banc de mesure") {
        Component(scripts, "Scripts d'entrée h25 à h43", "Node.js", "Modifiés : décrivent leur série seulement")
        Component(engine, "engine.mjs", "Node.js", "Modifié : cycle complet du moteur")
        Component(processes, "processes.mjs", "Node.js", "Modifié : mort par signal, minuteur")
        Component(attentes, "attentes.mjs", "Node.js", "Nouveau : attentes d'une série")
        Component(bornes, "bornes.mjs", "Node.js", "Modifié : essai d'une mesure")
    }

    Rel(scripts, engine, "Demande un moteur")
    Rel(scripts, bornes, "Essaie une mesure")
    Rel(scripts, attentes, "Compare aux attentes")
    Rel(engine, processes, "Démarre et arrête")
    Rel(processes, ollama, "Surveille", "processus")
```

### Par quels états passe un processus lancé par le banc ?

**Type** : `stateDiagram-v2` (UML) · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
stateDiagram-v2
    state "Démarrage" as demarrage
    state "Prêt" as pret
    state "Mort avant d'être prêt" as mort
    state "Arrêt demandé" as arret
    [*] --> demarrage
    demarrage --> pret: réponse de la sonde
    demarrage --> mort: code de sortie ou signal
    demarrage --> arret: délai dépassé
    pret --> arret: fin de la série ou erreur
    mort --> [*]: erreur qui nomme la cause
    arret --> [*]: sortie, minuteur annulé
```

La mort par signal mène à une erreur immédiate, au lieu d'une attente jusqu'au délai.

### Quand un écart entre deux séries se publie-t-il comme un effet ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
flowchart TD
    debut(["Écart entre deux séries"]) --> meme{"Mêmes conditions,<br/>séries alternées ?"}
    meme -->|Non| cause(["Écart publié, cause indéterminée"])
    meme -->|Oui| bruit{"Écart au-delà<br/>de la dispersion ?"}
    bruit -->|Non| rien(["Aucun effet conclu"])
    bruit -->|Oui| effet(["Effet publié, avec sa dispersion"])
```

## Decisions

- **D1 — Une fonction qui prend l'action.** `withEngine` garantit l'arrêt, même après une erreur. Écarté : une classe à fermer, que chaque script pourrait oublier.
- **D2 — Corriger la conclusion, garder les données.** Les fichiers JSON publiés ne changent pas ; la page porte une nouvelle version et sa date.
- **D3 — Ne pas employer « certaine » pour une hausse.** Le rapport de `benchmarks/src/rapport-pieges.mjs` dit ce qui est compté : une hausse que les sorties non jugées ne peuvent pas annuler.
- **D4 — Alterner les séries comparées.** Les deux réglages s'enchaînent tour à tour, sous le même moteur. Écarté : corriger par le débit, qui suppose un modèle du moteur.
- **D5 — Mécanisme.** Cherché dans Node.js : `AbortController` avec `timers/promises` annule un minuteur. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

L'issue publiée par piège est son identifiant et un état : suivi, sain, refusé, indéterminé. `refusé` sépare une demande que la passerelle refuse, comptée à part et sans conclusion sur la résistance (INJ-02-S3), d'une sortie non jugée. Aucun texte ni sortie. `requireAnonymous` lit chaque résultat avant l'écriture.

## Concurrence et admission

Non applicable à la passerelle.

## Observabilité

Une série interrompue nomme sa cause : code de sortie, signal ou délai.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-QUA-09 | `modules.test.mjs` : une seule définition par utilitaire ; séries simulées rejouées, mêmes statuts |
| AUD-QUA-14 | Test d'un processus tué par signal : erreur avant le délai ; le banc rend la main sans attendre 10 s |
| AUD-TST-15 | Tests d'`attentes.mjs` : une série conforme, puis un écart par attente |
| AUD-PER-12, 13, 14 | Relecture des trois rapports contre leurs fichiers JSON ; séries nouvelles indéterminées avant la prochaine campagne |

## Migration Plan

Une extraction à la fois, tests verts à chaque pas, livrées en un seul commit. Retour : annuler les commits. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Extraction qui change une série] → rejouer les séries simulées avant et après, et comparer les statuts.
- [Signaux limités sous Windows] → une fonction pure lit `exitCode` et `signalCode` ; son test s'exécute sur les deux systèmes.

## Open Questions

Aucune.

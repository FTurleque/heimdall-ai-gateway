# Design

## Context

Besoin et preuves : `proposal.md`. Les rapports publiés citent leurs commandes : `node benchmarks/h10.mjs windows` et les autres points d'entrée ne changent pas.

## Goals / Non-Goals

**Goals:** une seule définition par utilitaire ; une logique testable hors des scripts d'entrée.

**Non-Goals:** changer une mesure, un seuil ou un format de fichier.

## Composants et contrats

| Module de `benchmarks/src/` | Contenu |
| --- | --- |
| `gateway.mjs` (nouveau) | Chemin du jar, démarrage de la passerelle, `untilReady`, appel d'un résumé |
| `docker.mjs` (nouveau) | `docker`, `compose`, lecture d'une sonde en conteneur |
| `engine.mjs` | Démarrage du moteur, options des variantes, contrôle de la mémoire libre |
| `store.mjs` (nouveau) | `readRaw` et l'écriture atomique des résultats |

Un module de `src/` n'importe jamais un script d'entrée.

## Flux et états

Non applicable : l'enchaînement des campagnes ne change pas.

## Decisions

- **D1 — Écrire les tests avant l'extraction.** Ils fixent le comportement que le remaniement doit garder.
- **D2 — Les délais deviennent des paramètres.** Chaque appelant garde sa valeur actuelle, 300 s ou 400 s : aucune mesure ne change en silence.
- **D3 — Garder les deux médianes.** Celle de `docs/benchmarks/m2/essai-reel.mjs` moyenne les deux valeurs centrales, celle de `stats.mjs` prend le rang supérieur. Les confondre changerait des chiffres publiés : les nommer différemment.
- **D4 — Pas de seuil de longueur outillé.** Chaque étape d'un profil devient une fonction dont le nom dit le rôle. Écarté : un contrôle automatique pour deux fonctions.
- **D5 — Une sonde en échec rend `erreur` à côté du statut nul**, avec un code ou un nom d'erreur, jamais le corps de la réponse.
- **D6 — Nommer les hôtes acceptés.** La passerelle du poste accepte la boucle locale et `host.docker.internal`. Écarté : désactiver le contrôle de Quarkus, qui protège du détournement de noms. Le profil Compose vide la liste, car ses voisins emploient le nom `heimdall`.

## Sécurité et confidentialité

La cause conservée est un code d'erreur ou une fin de sortie d'erreur sans jeton ; le contrôle de fuite de `qualification.mjs` lit aussi ce champ.

## Concurrence et admission

Non applicable.

## Observabilité

Le rapport distingue une sonde en échec d'une valeur non restituée.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-TST-08 | Tests des trois modules : adresse refusée hors réseau local par `sonde`, modèle absent et empreinte différente pour `engine`, fichier manquant pour `prepare`, sans téléchargement |
| AUD-ARC-01 | Une seule définition par utilitaire (`grep`) ; test des nouveaux modules |
| AUD-QUA-01, AUD-QUA-04 | Recette Windows rejouée : mêmes statuts que le rapport publié |
| AUD-ARC-06 | `report.mjs` n'importe plus `runner.mjs` |

Sans moteur réel ou sans Docker, le rejeu est indéterminé et le rapport le dit.

## Migration Plan

Une extraction par commit, tests verts à chaque pas. Retour : annuler les commits. Aucun client n'est concerné : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Une extraction change une mesure] → comparer les statuts et l'ordre de grandeur des durées à ceux du rapport H-10.
- [Les scripts de `docs/benchmarks/m2/` dépendent de `benchmarks/src/`] → dépendance déjà admise pour `stats.mjs` ; chemin relatif contrôlé par un test d'import.

## Open Questions

Aucune.

# Design

**Profil** : complet

## Context

[Existant vérifié] `verify.mjs` lit chaque ligne de `docs/project/TRACEABILITY.md`, contrôle dix colonnes, les scénarios, le statut, la tâche et l'ADR. La colonne « Test » mêle trois formes : une classe Java (`ClientPolicyTest`), un fichier du banc (`stats.test.mjs`, `benchmarks/h10.mjs`) et une commande (`verify --only=images`, `run controles`). Une ligne « à faire » porte « — ».

[Existant vérifié] `benchmarks/essai-application.mjs` lance la passerelle devant le moteur simulé et s'arrête quand `benchmarks/work/ARRET` existe. Le job « Prototype » construit déjà la passerelle, le client et l'image.

## Goals / Non-Goals

**Goals:** qu'un contrôle vert dise ce qu'il a lu, et qu'une proposition parte d'un contexte complet.

**Non-Goals:** ajouter un job, ce qui changerait la règle de protection de `main`.

## Composants et contrats

| Élément | Règle après le changement |
| --- | --- |
| `traceability`, colonne « Test » | Chaque nom de classe désigne un fichier `<Nom>.java`, chaque nom `.mjs` un fichier suivi par Git. Une commande et un test d'un autre dépôt s'écrivent dans une forme reconnue ; toute autre forme échoue |
| `traceability`, contexte | Chaque dossier de `openspec/specs/` est cité dans la carte des parties |
| `versions`, JDK | La version du JDK des workflows égale celle de l'étiquette de l'image, ou l'écart porte une justification lue par le contrôle, dans `jdkGap` de `tools/foundation/versions.json` ; une justification sans écart échoue |
| `versions`, Dependency-Check | Les deux `pom.xml` déclarent la même version dans leur profil `dependency-check` ; aucun workflow n'en écrit une |
| Job « Prototype » | Lance `essai-application.mjs`, exécute `LiveGatewayTest`, arrête l'essai même en échec |
| `engines` | `^24.15.0 || >=26.0.0`, avec la même règle dans `setup.mjs` |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Qui contrôle quoi ? | Contrôles et CI ; Client de référence | — | `docs/developer/controles.md` |
| Séquence | UML | Non applicable : la vue d'activité de la décision la remplace, comme pour tout contrôle ou script | — | — | — |
| Classes | UML | Non applicable : ni port, ni valeur du domaine, ni cas d'usage ne change | — | — | — |
| États | UML | Non applicable : aucun cycle de vie ne change | — | — | — |
| Activité | flowchart, adaptation UML | Quand une ligne de la matrice est-elle refusée ? | Contrôles et CI | — | `docs/developer/controles.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port réseau, conteneur ni secret ne s'ajoute | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Qui contrôle quoi ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
C4Component
    title Contrôles et CI — blocs touchés

    Container_Boundary(controles, "Contrôles et CI") {
        Component(verify, "verify.mjs", "Node.js", "Modifié : tests nommés, capacités citées, JDK comparé")
        Component(workflow, "controles.yml", "GitHub Actions", "Modifié : essai du client, JDK")
        Component(contexte, "openspec/config.yaml", "YAML", "Modifié : carte des parties complète")
    }
    Container_Boundary(client, "Client de référence") {
        Component(liveTest, "LiveGatewayTest", "JUnit", "Existant : neuf exécutions contre une passerelle lancée")
    }
    Container_Boundary(banc, "Banc de mesure") {
        Component(essai, "essai-application.mjs", "Node.js", "Existant : passerelle devant un moteur simulé")
    }

    Rel(workflow, verify, "Exécute")
    Rel(workflow, essai, "Lance puis arrête")
    Rel(workflow, liveTest, "Exécute avec heimdall.essai")
    Rel(liveTest, essai, "Appelle", "HTTP, boucle locale")
    Rel(verify, contexte, "Compare aux capacités")
```

La vue montre que l'essai du client réunit deux blocs existants : aucun code de production ne change.

### Quand une ligne de la matrice est-elle refusée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : aucune, outillage

```mermaid
flowchart TD
    debut(["Colonne « Test » d'une ligne"]) --> vide{"Vaut « — » ?"}
    vide -->|Oui| afaire{"Statut « à faire » ?"}
    afaire -->|Oui| accepte(["Ligne acceptée"])
    afaire -->|Non| refuse(["Échec, qui nomme l'exigence"])
    vide -->|Non| forme{"Forme de chaque nom ?"}
    forme -->|Classe ou fichier| existe{"Fichier suivi par Git ?"}
    existe -->|Oui| accepte
    existe -->|Non| refuse
    forme -->|Commande ou autre dépôt| connue{"Forme reconnue ?"}
    connue -->|Oui| accepte
    connue -->|Non| refuse
```

Un nom inconnu échoue : une faute de frappe ne passe pas pour une commande.

## Decisions

- **D1 — Contrôler l'existence du test, pas ce qu'il prouve.** La revue juge la preuve. Écarté : relier chaque scénario à une méthode, car un tiers des preuves sont des campagnes du banc.
- **D2 — Contrôler les capacités dans `traceability`.** Ce contrôle lit déjà `openspec/specs/`. Écarté : un contrôle de plus, à nommer et à documenter.
- **D3 — Essayer le client dans le job « Prototype ».** Il a déjà le jar et Node.js. Écarté : un job neuf, qui imposerait de modifier la règle de `main`.
- **D4 — Choisir le nombre de fils après mesure.** Quatre fils, comme pour le client, sont la valeur de départ. Un test sensible au parallélisme se corrige ou fait garder la valeur antérieure, avec la mesure.
- **D5 — Mécanisme.** Cherché dans le dépôt : `git ls-files` et la lecture de la matrice existent dans `verify.mjs` ; PIT offre `<threads>` et Maven les profils. Aucune dépendance ne s'ajoute.

## Sécurité et confidentialité

L'essai emploie les jetons fictifs du banc, sur la boucle locale. Aucun secret ne s'ajoute à la CI.

## Concurrence et admission

Non applicable à la passerelle. Les fils de PIT exécutent des mutants dans des processus séparés.

## Observabilité

`verify` nomme l'exigence et le test absent. Le journal du job porte le nombre de tests exécutés par `LiveGatewayTest`.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-DOC-22, AUD-TST-14 | Tests négatifs de `scripts/foundation/tests/negative.test.mjs` : classe inexistante, forme inconnue, capacité non citée ; et la matrice réelle, acceptée |
| AUD-TST-13 | Rapport de Surefire lu sur le poste et par l'étape du job « Prototype » : neuf exécutions, aucune sautée |
| AUD-DEP-13 | Durée sur le poste avant et après, sur deux exécutions ; durée en CI relevée sur la pull request |
| AUD-DEP-21 | Test négatif : versions différentes refusées |
| AUD-DEP-15 | `verify`, `help:effective-pom` des deux modules ; exécution planifiée vérifiée après la fusion |
| AUD-DEP-17 | Test de `setup.mjs` : 24.14 refusé, 24.15 accepté, 25 refusé, 26 accepté |

## Migration Plan

Fusionner. Retour : annuler les commits. Aucune route n'est touchée : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Essai du client instable en CI] → attendre l'état prêt de la passerelle, sans durée fixe ; arrêter l'essai dans une étape qui s'exécute toujours.
- [Mutants départagés autrement avec plusieurs fils] → comparer le nombre de mutants détruits aux 578 sur 608 publiés dans `docs/benchmarks/h44/rapport.md`.
- [Lignes existantes de la matrice refusées] → corriger la ligne, pas le contrôle.

## Open Questions

Aucune. Temurin publie un JDK 21.0.13.1+2 ([version du 18 novembre 2026](https://github.com/adoptium/temurin21-binaries/releases/tag/jdk-21.0.13.1%2B2)). Le code de `setup-java` 6.3.0 l'associe à la demande `21.0.13.1+2`, numéro de construction compris ; `21.0.13.1` seul n'y correspond pas. Aucun écart ne reste à justifier. L'installation en CI se constate sur la pull request.

# Design

**Profil** : complet

## Context

[Existant vérifié] Le banc sait lancer un Ollama en boucle locale, cloud désactivé, sur les poids déjà présents (`benchmarks/src/engine.mjs`), et une passerelle avec plusieurs clients (`benchmarks/h37.mjs`).

[Existant vérifié] `docs/benchmarks/m2/comparer.mjs` compare des versions d'Ollama par images Docker. Aucune image 0.40.26 n'est sur le poste : la version installée se mesure en natif, la référence 0.40.21 dans son image.

Exigences : `openspec/changes/profil-de-reference/specs/shared-engine/spec.md`.

## Goals / Non-Goals

**Goals:** un profil décrit, essayé et mesuré avant la première bascule.

**Non-Goals:** basculer une application ; régler la file ou le quota ; choisir un modèle par usage réel.

## Composants et contrats

| Bloc | Emplacement | Responsabilité | Change |
| --- | --- | --- | --- |
| Essai du profil de référence | `benchmarks/h33.mjs` | Joue droits, profil partagé, charge commune, changement de modèle et accès depuis un conteneur | Nouveau |
| Profil de référence | `docs/etude/exploitation.md` | Décrit moteur, passerelle et fichier des clients | Étendu |

Clients du profil, valeurs fictives pour les jetons :

```properties
heimdall.clients.argos.token=<jeton>
heimdall.clients.argos.operations=summary,generation
heimdall.clients.minos.token=<autre jeton>
heimdall.clients.minos.operations=vectors
heimdall.clients.jarvis.token=<troisième jeton>
heimdall.clients.jarvis.operations=vectors,generation
```

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Non applicable : aucun bloc de la passerelle ne change | — | — | — |
| Séquence | UML | Comment deux applications emploient-elles un même profil ? | Déploiement ; Banc de mesure | MOT-02, MOT-06, MOT-07 | `docs/etude/exploitation.md` |
| Classes | UML | Non applicable : aucun type ne change | — | — | — |
| États | UML | Non applicable : les états d'une bascule sont dans `moteur-unique` | — | — | — |
| Activité | flowchart, adaptation UML | La version installée du moteur convient-elle ? | Déploiement | MOT-07 | `docs/etude/exploitation.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucun paquet ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Où s'exécutent le moteur, la passerelle et les applications ? | Déploiement | MOT-02, MOT-06 | `docs/architecture/arc42/07-vue-deploiement.md` |
| Contexte | C4 | Non applicable : la vue des applications basculées est dans `moteur-unique` | — | — | — |
| Stockage | entité-relation | Non applicable : aucun stockage | — | — | — |

### Où s'exécutent le moteur, la passerelle et les applications ?

**Type** : `C4Deployment` · **Portée** : cible, profil Windows natif · **Exigences** : MOT-02, MOT-06

```mermaid
C4Deployment
    title Diagramme de déploiement — profil de référence

    Deployment_Node(poste, "PC Windows", "Boucle locale 127.0.0.1") {
        Deployment_Node(docker, "Docker Desktop", "Projets Compose des applications") {
            Container_Ext(apps, "ARGOS, MINOS, JARVIS", "Applications clientes", "Portent un jeton chacune, sans adresse de moteur")
        }
        Deployment_Node(jvm, "Processus HEIMDALL", "JVM 21, fichier des clients protégé") {
            Container(passerelle, "Passerelle", "Quarkus, Java 21", "Authentifie, admet et transmet les demandes")
        }
        Deployment_Node(moteur, "Processus Ollama", "GPU NVIDIA, cloud désactivé") {
            Container_Ext(ollama, "Ollama", "Serveur natif", "Exécute les modèles locaux")
        }
    }

    Rel(apps, passerelle, "Demandent une opération permise", "HTTP 8085, host.docker.internal")
    Rel(passerelle, ollama, "Demande une inférence", "HTTP 11434, 127.0.0.1")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="2")
```

Le profil décrit la cible. Les applications y entrent une par une, par `moteur-unique`.

### Comment deux applications emploient-elles un même profil ?

**Type** : `sequenceDiagram` (UML) · **Portée** : essai du banc · **Exigences** : MOT-02, MOT-06, MOT-07

```mermaid
sequenceDiagram
    autonumber
    participant argos as Client argos
    participant jarvis as Client jarvis
    participant passerelle as Passerelle
    participant ollama as Ollama

    par Demandes en même temps
        argos->>passerelle: POST /v1/generations, usage d'argos
    and
        jarvis->>passerelle: POST /v1/generations, usage de jarvis
    end
    alt Opération hors des droits
        passerelle-->>argos: 403 FORBIDDEN, aucune inférence
    else Profil absent du moteur
        passerelle-->>jarvis: 503 UNAVAILABLE
    else File pleine ou quota épuisé
        passerelle-->>argos: 429 et code stable
    else Demandes admises, une à la fois
        passerelle->>ollama: Même profil pour les deux usages
        ollama-->>passerelle: Sortie
        passerelle-->>argos: 200
        passerelle-->>jarvis: 200
    end
```

Aucun client ne nomme le profil : la route de chaque usage le désigne.

### La version installée du moteur convient-elle ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : exploitation · **Exigences** : MOT-07

```mermaid
flowchart TD
    debut(["Version d'Ollama installée"]) --> mesure{"Vecteurs témoins comparés à la référence ?"}
    mesure -->|Non| indetermine(["Équivalence indéterminée : ne pas la déclarer"])
    mesure -->|Oui| seuil{"Cosinus d'au moins 0,999 pour chaque texte ?"}
    seuil -->|Non| refuser(["Ne pas déclarer la version équivalente"])
    seuil -->|Oui| declarer(["Version équivalente possible, décision du propriétaire"])
```

Le critère est celui de la comparaison du 18 décembre 2026 (`docs/benchmarks/m2/compatibilite-versions-minos-jarvis.md`).

## Decisions

- **D1 — Clients synthétiques.** La charge des applications réelles demande leurs adaptateurs, dans leurs dépôts. Écarté : attendre H-13 et H-14 pour toute mesure.
- **D2 — Moteur lancé par le banc, sur les poids du poste.** L'Ollama de l'utilisateur n'est ni arrêté ni réglé. Un modèle absent laisse la mesure indéterminée ; le script ne télécharge rien.
- **D3 — Comparaison native contre conteneur.** Le système diffère entre les deux mesures. Le rapport publie ce facteur, et un écart sous le seuil reste sans cause attribuée.
- **D4 — Profil partagé : Alfred, statut `experimental`** ([Décision] propriétaire, 26 décembre 2026 : seul statut admis). Son manifeste reste dans Watchtower ; le script en reçoit le chemin.
- **D5 — Modèle de vecteurs : `nomic-embed-text`**, celui de MINOS et de JARVIS.

## Sécurité et confidentialité

Moteur et passerelle en boucle locale, cloud désactivé (SEC-001). Jetons et textes fictifs. Le relevé ne porte que des issues, des compteurs, des durées et de la mémoire.

`Hypothèse à valider` : un conteneur atteint peut-être le moteur natif par `host.docker.internal`. Preuve : l'essai de 3.4, dans un conteneur éphémère d'une image déjà présente.

## Concurrence et admission

Un traitement actif, une file de quatre et un quota par application (ARCH-008, accepté), inchangés. L'attente se lit sous ces valeurs.

## Observabilité

Les compteurs de `GET /v1/metrics` et l'en-tête `Server-Timing` donnent l'attente et la durée du moteur par client.

## Vérification

| Exigence | Preuve |
| --- | --- |
| MOT-02 | Trois jetons, une opération permise et une interdite chacun ; aucun appel au moteur sur un refus |
| MOT-06 | Deux jetons servis par le même profil ; liste des modèles du moteur ; route vers un profil absent |
| MOT-07 | Relevé de charge et de changement de modèle sur moteur réel |

Les règles du script se testent sur moteur simulé (`node --test "benchmarks/tests/*.test.mjs"`). Ce qui n'est pas prouvé : la charge des applications réelles.

## Migration Plan

Rien n'est activé. Retour au fournisseur direct : sans objet, aucune application ne change.

## Risks / Trade-offs

- [Charge synthétique peu représentative] → le rapport en donne la composition ; `moteur-unique` la rejoue avec les demandes réelles.
- [Mémoire du GPU insuffisante pour trois modèles] → c'est l'objet de la mesure ; R-16 et R-17 sont mis à jour avec son résultat.
- [Autres programmes sur le GPU pendant la mesure] → mémoire libre relevée avant chaque série.

## Open Questions

- Aucune qui bloque ce changement. La priorité des demandes interactives se décide sur le relevé.

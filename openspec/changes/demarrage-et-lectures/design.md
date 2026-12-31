# Design

**Profil** : complet

## Context

[Existant vérifié] `OllamaAdapter.chatOf`, `OllamaAdapter.summarize` et `OllamaEmbeddings.identity` lisent le moteur en série, sous la place active. Chaque lecture protège une règle.

| Lecture | Ce qu'elle protège | Médiane selon la série de H-50 |
| --- | --- | --- |
| `/api/status` | Sécurité : LOC-02, LOC-03 et SEC-001, contrôle du cloud avant chaque envoi | 7 à 15 ms |
| `/api/tags` | Identité : PID-02, ARCH-011, signature des vecteurs (VEC-03, VEC-12) | 110 à 148 ms |
| `/api/version` | Identité : PID-03, signature des vecteurs | 8 à 12 ms |
| `/api/show` | Instruction portée par le runtime (PRS-03) et place dans le contexte | 26 à 28 ms |
| `/api/ps` | Chargement séparé de l'inférence : CHM-01, ARCH-015 | 11 à 15 ms |

[Existant vérifié] Une génération avec profil lit les cinq. Sans profil, elle lit `/api/status`, `/api/show` et `/api/ps`. Un lot de vecteurs relit état, condensé et version après le calcul, pour voir un remplacement pendant la demande.

[Existant vérifié] Sur le poste, Ollama 0.40.26 et quatorze modèles, une lecture du 30 décembre 2026 montre que `/api/show` ne rend pas le condensé. Il rend `modified_at`, égal à celui de `/api/tags` pour les quatorze.

[Existant vérifié] Démarrages sous Compose avec volumes neufs, même image Ollama 0.40.21 :

| Exécution | Chargement | Échauffement | Prête |
| --- | --- | --- | --- |
| H-29, 23 décembre | 90 s | 100 s | 192,2 s |
| H-44, 27 décembre | 80 s | 58,8 s | 149,1 s |
| H-49, première | 190 s | 180 s | 374,7 s |
| H-49, seconde | 180 s | 170 s | 358,3 s |

Le temps hors de ces deux appels va de 2 à 10 s : l'écart est dans le moteur, pas dans le démarrage de la passerelle. Le journal du moteur arrondit les durées au-delà d'une minute.

## Goals / Non-Goals

**Goals:** une cause du démarrage lent prouvée ou déclarée indéterminée ; moins de temps passé à lire, avec les mêmes refus.

**Non-Goals:** promettre une durée de démarrage ou un gain avant la mesure.

## Composants et contrats

[Proposition] Quatre états des volumes séparent la copie des poids du cache de calcul :

| État | Volume des poids | Volume CUDA |
| --- | --- | --- |
| Neuf | rempli juste avant | vide |
| Poids gardés | gardé | vide |
| Cache gardé | rempli juste avant | gardé |
| Gardé | gardé | gardé |

Aucune cause n'est affirmée. Chaque ligne nomme la mesure qui la départage :

| Cause possible | Mesure qui départage |
| --- | --- |
| Compilation des noyaux CUDA | Écart entre « Poids gardés » et « Gardé » ; taille du volume CUDA avant et après ; processeur du conteneur |
| Lecture des poids sur disque | Écart entre « Cache gardé » et « Gardé » ; octets lus par le conteneur ; relecture immédiate des mêmes poids |
| Processeur du poste occupé | Charge relevée avant et pendant ; même état au calme, puis sous une charge lancée par le banc |
| Mémoire : limite de 12 Gio, échange, mémoire de WSL | `memory.peak`, `memory.events`, `memory.swap.peak` du conteneur ; mémoire libre de WSL |
| GPU occupé ou ralenti | `nvidia-smi` : mémoire, usage, fréquence et processus, avant et pendant |
| Version de Docker, de WSL ou du pilote | Versions des anciens relevés ; Docker est à 29.9.3 dans H-29 et 29.10.2 dans H-44 et H-49. Pilote et WSL : non déterminés |
| Passerelle modifiée entre H-44 et H-49 | Image de la version précédente et image livrée, alternées dans le même état |

[Existant vérifié] H-44 et H-49 ont la même version de Docker et des durées différentes : cette version seule n'explique pas l'écart entre eux.

Lectures après le changement :

| Opération | Groupe 1, avant tout texte | Ensuite |
| --- | --- | --- |
| Génération avec profil | état, condensé, version si elle est exigée | instruction si le condensé est nouveau, modèles en mémoire |
| Génération sans profil | état, instruction | modèles en mémoire |
| Résumé avec profil | état, condensé, version si elle est exigée | modèles en mémoire |
| Résumé sans profil | état | modèles en mémoire |
| Vecteurs, avant et après le calcul | état, condensé, version | modèles en mémoire, avant seulement |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Qui groupe les lectures ? | Moteur et disponibilité | MOT-09 | `docs/architecture/arc42/05-vue-blocs.md` |
| Séquence | UML | Que lit une génération, et dans quel ordre ? | Moteur et disponibilité, Génération | MOT-09, LOC-02, PID-02 | `docs/architecture/diagrams/local-generation.md`, `docs/architecture/diagrams/prompt-strategy.md`, `docs/architecture/arc42/06-vue-execution.md` |
| Classes | UML | Non applicable : aucun port ni valeur du domaine ne change | — | — | — |
| États | UML | Non applicable : la longueur gardée n'a ni durée ni transition, elle se retrouve par son condensé | — | — | — |
| Activité | flowchart, adaptation UML | Comment l'étude attribue-t-elle un écart ? | Banc de mesure | — | `docs/benchmarks/README.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : ni acteur ni opération ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : la pile d'essai reprend le fichier Compose livré, sans nouveau conteneur | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe ne s'ajoute | — | — | — |
| Stockage | entité-relation | Non applicable : aucune base | — | — | — |

### Qui groupe les lectures ?

**Type** : `C4Component` · **Portée** : cible · **Exigences** : MOT-09

```mermaid
C4Component
    title Lectures du moteur — blocs touchés

    System_Ext(ollama, "Ollama", "Exécute les modèles locaux")
    Container_Boundary(passerelle, "Passerelle") {
        Component(ollamaAdapter, "OllamaAdapter", "Java, paquet ollama", "Modifié : demande le groupe, puis infère")
        Component(ollamaEmbeddings, "OllamaEmbeddings", "Java, paquet ollama", "Modifié : demande le groupe avant et après")
        Component(readings, "EngineReadings", "Java, paquet ollama", "Nouveau : lance, attend et abandonne un groupe")
        Component(runtimeCheck, "RuntimeCheck", "Java, paquet ollama", "Modifié : juge le condensé et la version lus")
        Component(engineModels, "EngineModels", "Java, paquet ollama", "Existant : lit le moteur")
    }

    Rel(ollamaAdapter, readings, "Demande les lectures d'une demande")
    Rel(ollamaEmbeddings, readings, "Demande les lectures d'un lot")
    Rel(readings, engineModels, "Lance chaque lecture")
    Rel(readings, runtimeCheck, "Fait juger le runtime")
    Rel(engineModels, ollama, "Lit état, condensé, version", "HTTP/JSON, boucle locale")
```

Un seul bloc connaît la règle du groupe : les trois opérations refusent de la même façon.

### Que lit une génération, et dans quel ordre ?

**Type** : `sequenceDiagram` (UML) · **Portée** : cible, route avec profil · **Exigences** : MOT-09, LOC-02, PID-02, PID-03

```mermaid
sequenceDiagram
    autonumber
    participant useCase as GenerateUseCase
    participant adapter as OllamaAdapter
    participant ollama as Ollama

    useCase->>adapter: Demande, place active tenue
    par Groupe, sans aucun texte
        adapter->>ollama: GET /api/status
    and
        adapter->>ollama: GET /api/tags
    and Version minimale déclarée
        adapter->>ollama: GET /api/version
    end
    alt Cloud actif, condensé différent ou moteur trop ancien
        adapter->>adapter: Abandonne les lectures en cours
        adapter-->>useCase: UNAVAILABLE
    else Runtime attendu
        opt Condensé sans longueur d'instruction gardée
            adapter->>ollama: POST /api/show
        end
        adapter->>ollama: GET /api/ps, puis chargement si besoin
        adapter->>ollama: POST /api/chat
        adapter-->>useCase: Sortie
    end
```

Le texte part après le jugement de toutes les lectures. Les refus gardent la priorité d'une lecture en série.

### Comment l'étude attribue-t-elle un écart ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : essai · **Exigences** : aucune, étude

```mermaid
flowchart TD
    debut(["Trois tours alternés des quatre états"]) --> stable{"Écart entre états supérieur<br/>à l'écart entre tours ?"}
    stable -->|Non| poste["Faire varier une condition du poste"]
    stable -->|Oui| etat["Rejouer l'état lent,<br/>une condition changée"]
    poste --> effet{"Effet reproduit ?"}
    etat --> effet
    effet -->|Oui| retenue(["Cause retenue, avec sa mesure"])
    effet -->|Non, mesure lisible| ecartee(["Cause écartée"])
    effet -->|Mesure illisible| inconnue(["Cause indéterminée"])
```

## Decisions

- **D1 — Grouper les lectures indépendantes.** N'affaiblit aucune exigence : chaque lecture a lieu à chaque demande et finit avant l'envoi. Le nombre de lectures reste égal ; leur durée tend vers celle de la plus longue. Les lectures du groupe portent au plus le nom du modèle.
- **D2 — Garder la longueur de l'instruction par condensé.** N'affaiblit aucune exigence : le condensé désigne le contenu du runtime, et il est relu dans la même demande. Une génération avec profil passe de cinq à quatre lectures. Sans profil, aucun condensé n'est lu : `/api/show` reste.
- **D3 — Écarter ce qui affaiblit une exigence acceptée.** Chacune de ces options demande un nouvel ADR du propriétaire :

| Option écartée | Ce qu'elle affaiblit |
| --- | --- |
| Garder le condensé ou la version pendant une durée fixe | PID-02, PID-03, VEC-03, VEC-12 et ARCH-011 : un runtime remplacé sert jusqu'à l'expiration |
| Relire le condensé seulement quand `modified_at` change | PID-02 et ARCH-011 : une date égale ne prouve pas un contenu égal ; une copie peut la garder |
| Prendre le condensé dans `/api/ps` | PID-02 : la liste décrit le modèle en mémoire, pas celui que le nom désigne |
| Espacer l'état du cloud | SEC-001, LOC-02 et LOC-03 |
| Supprimer `/api/ps` | CHM-01 et ARCH-015 |
| Lire avant d'obtenir la place active | SEC-001 et PID-02 : l'attente dans la file vieillit la lecture |

- **D4 — Mécanisme.** `java.net.http.HttpClient`, déjà employé par `EngineHttp`, lance les demandes en asynchrone et sait les abandonner. `StructuredTaskScope` est en aperçu dans Java 21 : écarté.
- **D5 — Priorité des refus.** Les résultats se jugent dans l'ordre état, condensé, version, instruction. Un refus abandonne les lectures restantes.
- **D6 — Essai séparé de la recette.** `benchmarks/h56.mjs` a son projet et ses volumes. `benchmarks/h10.mjs` garde sa limite de 400 s et son rôle de recette.

## Sécurité et confidentialité

Aucun texte ne part avant la fin du groupe. La passerelle garde une longueur et un condensé en mémoire, jamais l'instruction. Les relevés publient des durées, des compteurs, des versions et des états.

## Concurrence et admission

Les lectures restent sous la place active : une seule demande lit à la fois pour une inférence. Le moteur reçoit jusqu'à trois lectures simultanées. Échéance, départ du client et arrêt abandonnent tout le groupe.

## Observabilité

Inchangée : mêmes codes, mêmes journaux, mêmes compteurs.

## Vérification

| Exigence | Preuve |
| --- | --- |
| MOT-09-S1 à S5 | Tests de contrat et de l'adaptateur sur le faux moteur |
| LOC-02, LOC-03, PID-02, PID-03, VEC-03, CHM-01 | Tests existants, assertions inchangées |
| Gain | Séries avant et après, même poste |

## Migration Plan

Aucune configuration ne change. Retour : annuler le commit du groupement. Le retour au fournisseur direct suit `docs/etude/exploitation.md`, sans changement.

## Risks / Trade-offs

- [Lectures simultanées plus lentes chacune] → la série 2.6 mesure le temps écoulé ; sans gain, le groupement est retiré.
- [Gain différent sous Compose, où le moteur tient peu de modèles] → indéterminé ; la tâche 2.2 mesure l'effet du nombre de modèles.
- [Écart de démarrage non reproduit] → la cause reste « indéterminée », et le rapport le dit.
- [Étude sur le GPU de l'exploitant] → tâche 1.3, accord préalable.

## Open Questions

- [Question] Quand réserver le poste pour les démarrages (tâche 1.3) ?
- [Question] Quelle suite donner à la cause trouvée (tâche 1.6) ?

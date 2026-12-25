# HEIMDALL · AI Gateway

**[Étude de conception](docs/etude/README.md)** · [Architecture](docs/architecture/README.md) · [Backlog](docs/etude/backlog.md) · [Recette](docs/etude/validation.md) · [Rapport M0](docs/benchmarks/m0/rapport-m0.md) · [État](docs/project/STATUS.md)


Passerelle IA pour partager Ollama entre applications, choisir un modèle selon la tâche et contrôler les données envoyées aux fournisseurs distants.

**[État des jalons](docs/project/STATUS.md)** — M1 : H-04 à H-08 et H-10 sont terminés, les quatre preuves du jalon sont réunies, avec des points indéterminés listés. M2 : H-12 est terminé ; H-11 est réalisé et qualifié sur moteur simulé ; H-13 à H-15 ne sont pas lancés.

Quatre chemins vers Ollama sont mesurés dans le [rapport M0](docs/benchmarks/m0/rapport-m0.md). [La décision](docs/architecture/adr/ARCH-003-reprise-jusqu-a-m1.md) est de construire une passerelle étroite jusqu'à M1, sans besoin de partage démontré. Le dépôt contient un banc de mesure et un prototype, aucune version utilisable en production.

## Pourquoi Heimdall ?

Dans la mythologie nordique, Heimdall veille sur le Bifröst, le pont qui mène à Asgard. Le projet reprend cette idée de passage contrôlé. Chaque application demande une opération et la passerelle vérifie où les données peuvent être traitées.

## Premier cas d’usage

[ARGOS](https://github.com/FTurleque/argos-tech-platform) demande le résumé d’un article. HEIMDALL vérifie les droits du client, choisit un modèle local et transmet la demande à Ollama. Si le modèle est indisponible, ARGOS poursuit la collecte sans résumé. Une panne locale ne vaut jamais autorisation de transmettre l’article à un service distant.

## Architecture envisagée

```mermaid
flowchart TD
    A["ARGOS · Résumés"] --> G["HEIMDALL · API REST"]
    B["MINOS et JARVIS · Embeddings"] --> G
    G --> P["Identité, quotas et confidentialité"]
    P -->|Refus| E["Erreur explicite"]
    P -->|Autorisé| R["Choix du modèle"]
    R --> L["Ollama partagé"]
    R -->|Autorisation explicite| C["API distante"]
    L --> M["Modèle de conversation"]
    L --> V["Modèle d'embeddings"]
```

| Application | Intégration envisagée |
| --- | --- |
| [ARGOS](https://github.com/FTurleque/argos-tech-platform) | Brancher un adaptateur sur la passerelle interne et préserver les quotas par espace. |
| [MINOS](https://github.com/FTurleque/minos-code-intelligence) | Produire les vecteurs de code en conservant la compatibilité avec les index existants. |
| [JARVIS](https://github.com/FTurleque/jarvis) | Vectoriser les documents tout en conservant la recherche dans Qdrant. |
| [NEXUS](https://github.com/FTurleque/nexus-context-engine) | Évaluer une compression facultative du contexte sélectionné. |
| [MORPHEUS](https://github.com/FTurleque/morpheus-engine) | Aucune dépendance prévue ; une aide facultative à la rédaction serait étudiée en M3. |

## Vérifier le prérequis local

Avec [Ollama](https://ollama.com/download/windows) démarré sous Windows, exécuter dans PowerShell pour lister les modèles déjà installés.

```powershell
(Invoke-RestMethod -Uri 'http://localhost:11434/api/tags').models |
    Select-Object name, size
```

Cette commande interroge directement Ollama. Une liste vide indique qu’aucun modèle local n’est encore installé.

## Choix techniques à valider

Le premier jalon compare Ollama seul, LiteLLM, Portkey et une implémentation Java 21 avec Quarkus et Maven. Le [banc](docs/benchmarks/README.md) rejoue ces mesures sur un PC Windows, sans NAS.

Les décisions structurantes sont dans le [registre des ADR](docs/architecture/arc42/09-decisions.md). Pour contribuer, lire [CONTRIBUTING.md](CONTRIBUTING.md). La [feuille de route](docs/ROADMAP.md) précise les tests attendus, du premier résumé local au contrôle des budgets distants.

## Droits

Copyright © 2026 Fabrice Turleque. Tous droits réservés : voir [LICENSE](LICENSE). Les dépendances gardent leurs propres licences.

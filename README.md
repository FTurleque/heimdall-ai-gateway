# HEIMDALL · AI Gateway

**[Étude de conception](docs/etude/README.md)** · [Architecture](docs/architecture/README.md) · [Backlog](docs/etude/backlog.md) · [Recette](docs/etude/validation.md) · [Rapport M0](docs/benchmarks/m0/rapport-m0.md) · [État](docs/project/STATUS.md)


Passerelle IA pour partager Ollama entre applications, choisir un modèle selon la tâche et contrôler les données envoyées aux fournisseurs distants.

**[État des jalons](docs/project/STATUS.md)** — la passerelle sert trois opérations. Seule ARGOS a un adaptateur, pour ses résumés, désactivé par défaut ; aucune version n'est publiée.

Quatre chemins vers Ollama sont mesurés dans le [rapport M0](docs/benchmarks/m0/rapport-m0.md). [La décision](docs/architecture/adr/ARCH-003-reprise-jusqu-a-m1.md) est de construire une passerelle étroite jusqu'à M1, sans besoin de partage démontré ; [ARCH-009](docs/architecture/adr/ARCH-009-moteur-mutualise-et-generation.md) ouvre ensuite le partage du moteur et la génération.

## Ce que sert la passerelle

| Interface | Rôle |
| --- | --- |
| `POST /v1/summaries` | Résumer un texte, avec la consigne du serveur |
| `POST /v1/vectors` | Calculer les vecteurs d'un lot de textes et signer leur espace |
| `POST /v1/generations` | Répondre à la consigne d'une application, en une fois ou au fil de l'eau |
| `GET /v1/metrics` | Lire les compteurs d'usage par application, sans contenu |
| `GET /health/live`, `GET /health/ready` | Lire la vivacité et l'état de chaque opération |

[Contrat](docs/api/heimdall.yaml) · [intégrer une application](docs/etude/integration.md) · [client Java de référence](docs/developer/versions.md#client-de-référence) · [essayer sans GPU](docs/benchmarks/essai-application.md) · [exploiter](docs/etude/exploitation.md)

## Pourquoi Heimdall ?

Dans la mythologie nordique, Heimdall veille sur le Bifröst, le pont qui mène à Asgard. Le projet reprend cette idée de passage contrôlé. Chaque application demande une opération et la passerelle vérifie où les données peuvent être traitées.

## Premier cas d’usage

[ARGOS](https://github.com/FTurleque/argos-tech-platform) demande le résumé d’un article. HEIMDALL vérifie les droits du client, choisit un modèle local et transmet la demande à Ollama. Si le modèle est indisponible, ARGOS poursuit la collecte sans résumé. Une panne locale ne vaut jamais autorisation de transmettre l’article à un service distant.

## Architecture

```mermaid
flowchart TD
    A["Application · son jeton"] --> G["HEIMDALL · API REST"]
    G --> P["Identité, droits, quota et file"]
    P -->|Refus| E["Erreur explicite"]
    P -->|Résumé| L["Ollama local"]
    P -->|Vecteurs| L
    P -->|Génération| L
    P -.->|"M3, non lancé"| C["API distante"]
```

Le serveur choisit le modèle. Vues détaillées : [dossier d'architecture](docs/architecture/README.md).

| Application | Intégration envisagée |
| --- | --- |
| [ARGOS](https://github.com/FTurleque/argos-tech-platform) | Brancher un adaptateur sur la passerelle interne et préserver les quotas par espace. |
| [MINOS](https://github.com/FTurleque/minos-code-intelligence) | Produire les vecteurs de code en conservant la compatibilité avec les index existants. |
| [JARVIS](https://github.com/FTurleque/jarvis) | Vectoriser les documents tout en conservant la recherche dans Qdrant, puis servir la génération « Approfondir ». |
| [NEXUS](https://github.com/FTurleque/nexus-context-engine) | Évaluer une compression facultative du contexte sélectionné. |
| [MORPHEUS](https://github.com/FTurleque/morpheus-engine) | Aucune dépendance prévue ; une aide facultative à la rédaction serait étudiée en M3. |

## Vérifier le prérequis local

Avec [Ollama](https://ollama.com/download/windows) démarré sous Windows, exécuter dans PowerShell pour lister les modèles déjà installés.

```powershell
(Invoke-RestMethod -Uri 'http://localhost:11434/api/tags').models |
    Select-Object name, size
```

Cette commande interroge directement Ollama. Une liste vide indique qu’aucun modèle local n’est encore installé.

## Choix techniques

Le premier jalon compare Ollama seul, LiteLLM, Portkey et une implémentation Java 21 avec Quarkus et Maven. Le [banc](docs/benchmarks/README.md) rejoue ces mesures sur un PC Windows, sans NAS.

Les décisions structurantes sont dans le [registre des ADR](docs/architecture/arc42/09-decisions.md). Pour contribuer, lire [CONTRIBUTING.md](CONTRIBUTING.md). La [feuille de route](docs/ROADMAP.md) précise les tests attendus, du premier résumé local au contrôle des budgets distants.

## Droits

Copyright © 2026 Fabrice Turleque. Tous droits réservés : voir [LICENSE](LICENSE). Les dépendances gardent leurs propres licences.

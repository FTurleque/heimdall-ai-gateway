# 7. Vue de déploiement

Les procédures sont dans le [guide d'exploitation](../../etude/exploitation.md). Cette vue situe les processus et les frontières réseau.

## Où s'exécutent les composants sur le PC ?

Cible proposée, profil Windows de référence.

```mermaid
flowchart TD
    subgraph PC["PC Windows"]
        subgraph HOTE["Hôte Windows"]
            C["Applications clientes"]
            G["HEIMDALL · 127.0.0.1:8085"]
            O["Ollama · 127.0.0.1:11434"]
            GPU["GPU NVIDIA"]
        end
        subgraph WSL["WSL 2"]
            DD["Moteur Docker Desktop"]
            K["Conteneurs"]
            DD --> K
        end
    end
    C --> G --> O --> GPU
    K -.->|host.docker.internal| G
```

| Emplacement | Ce que désigne `localhost` | Conséquence |
| --- | --- | --- |
| Hôte Windows | l'hôte | Profil de référence |
| Distribution WSL | la distribution, selon le mode réseau de WSL | Connectivité à vérifier avant usage |
| Conteneur | le conteneur | Joindre l'hôte exige une adresse dédiée |

En mode natif, les autres processus du même utilisateur peuvent toujours joindre Ollama. Ce profil suppose un poste de confiance.

## Comment isoler le moteur avec Compose ?

Cible proposée, non qualifiée : H-10.

```mermaid
flowchart LR
    C["Client"] --> P["127.0.0.1:8085"]
    P --> G["HEIMDALL"]
    subgraph INT["Réseau interne inference"]
        G --> O["ollama:11434"]
        O --> V[("Poids préchargés")]
    end
```

Aucun port du moteur n'est publié.

## NAS facultatif

Le Synology DS1522+ n'est pas nécessaire. Sa qualification relève de H-15 : mémoire, impact sur les services existants et PC éteint.

## Poste de mesure M0

Un moteur dédié écoute sur `127.0.0.1:11500`. Il lit les poids locaux sans les modifier et n'interfère pas avec l'instance personnelle du port 11434.

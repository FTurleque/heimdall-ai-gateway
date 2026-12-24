# Design

**Profil** : court

## Context

[Existant vérifié] MORPHEUS interdit toute dépendance à un client d'IA par sa règle `no-llm-client-dependency`. NEXUS fonctionne sans IA, avec un contexte déterministe (`docs/etude/integration.md`).

## Goals / Non-Goals

**Goals:** trois réponses indépendantes et sourcées.

**Non-Goals:** trouver un usage à HEIMDALL.

## Composants et contrats

| Extension | Bénéfice à prouver | Mode autonome à garder | Motif de refus |
| --- | --- | --- | --- |
| Interface web | Une tâche d'exploitation fréquente, plus longue en ligne de commande | Configuration par fichier | Aucune tâche fréquente relevée |
| Compression pour NEXUS | Contexte plus court à réponses équivalentes | Contexte non compressé | Une référence perdue |
| Rédaction pour MORPHEUS | Temps gagné sur une spécification relue par un humain | Contrôles déterministes inchangés | Dépendance introduite dans un contrôle |

## Vues du changement

Profil court : aucun comportement exécutable ne change. Deux vues suffisent à cadrer les décisions ; elles rejoignent `docs/etude/integration.md`. Une extension retenue dessine ses propres vues dans son changement.

### Qui demanderait quoi à HEIMDALL ?

**Type** : `flowchart`, adaptation du diagramme de cas d'utilisation UML · **Portée** : cible, trois cas à arbitrer · **Tâche** : H-18

```mermaid
flowchart LR
    exploitant["Exploitant"]
    nexus["NEXUS"]
    morpheus["MORPHEUS"]
    subgraph heimdall["HEIMDALL, extensions non décidées"]
        web(["Administrer par une interface web"])
        compresser(["Compresser un contexte"])
        rediger(["Aider à rédiger une spécification"])
    end
    subgraph autonome["Fonctionnement autonome à garder"]
        fichier(["Configurer par fichier"])
        entier(["Contexte déterministe non compressé"])
        controles(["Contrôles sans client d'IA"])
    end
    exploitant -.->|à arbitrer| web
    nexus -.->|à arbitrer| compresser
    morpheus -.->|à arbitrer| rediger
    exploitant --- fichier
    nexus --- entier
    morpheus --- controles
```

Chaque acteur dispose déjà d'un fonctionnement sans HEIMDALL : l'extension s'y ajoute ou se refuse, elle ne le remplace pas.

### Comment une extension est-elle jugée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible, une fois par extension · **Tâche** : H-18

```mermaid
flowchart TD
    debut(["Une extension"]) --> usage{"Utilisateur et tâche identifiés ?"}
    usage -->|Non| refus(["Refusée, motif consigné"])
    usage -->|Oui| essai["Essai sur copie, données synthétiques"]
    essai --> mesure{"Bénéfice mesuré ?"}
    mesure -->|Non| refus
    mesure -->|Indéterminé| report(["Reportée, preuve manquante nommée"])
    mesure -->|Oui| seul{"Mode autonome intact ?"}
    seul -->|Non| refus
    seul -->|Oui| decision{"Décision du propriétaire"}
    decision -->|Refuser| refus
    decision -->|Reporter| report
    decision -->|Retenir| suite(["ADR et changement propres"])
```

Le parcours se rejoue pour chaque extension : le résultat de l'une n'entre pas dans celui d'une autre.

## Decisions

- **D1 — Une décision par extension.** Écarté : une décision globale, qui ferait passer la plus faible avec la plus forte.
- **D2 — Refus par défaut** en l'absence de bénéfice mesuré.
- **D3 — MORPHEUS garde sa règle** : une aide éventuelle vit hors de ses contrôles.

## Sécurité et confidentialité

Une interface web ajoute une surface d'accès : la retenir exigerait authentification et analyse de menaces dans son propre changement.

## Concurrence et admission

Non applicable : aucun service modifié.

## Observabilité

Non applicable : aucun service modifié.

## Vérification

Un rapport d'essai par extension, sur données synthétiques, avec la mesure du bénéfice et la preuve du mode autonome.

## Migration Plan

Rien n'est déployé. Les essais se font sur des copies ; les applications gardent leur fonctionnement et leur fournisseur direct.

## Risks / Trade-offs

- [Étude qui s'étire] → une extension sans utilisateur identifié est refusée sans essai.

## Open Questions

- [Question] Quelles tâches d'exploitation le propriétaire répète-t-il ? Réponse par l'usage de M1 et M2.

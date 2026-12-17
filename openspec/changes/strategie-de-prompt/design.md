# Design

## Context

[Existant vérifié] `OllamaAdapter` envoie à `POST /api/chat` un message `system` (l'instruction de `heimdall.engine.instruction`) et un message `user`. Le modèle `granite4:7b-a1b-h` ne porte aucune instruction intégrée (`ollama show granite4:7b-a1b-h --system` ne rend rien, Ollama 0.40.22, 16 décembre 2026).

[Existant vérifié] Le manifeste `manifests/alfred/0.1.1.yaml` de Watchtower désigne le runtime `jarvis-alfred:0.1.1`, la version de son prompt et ses paramètres, et indique que l'évaluateur n'injecte ni prompt ni option. Il ne déclare pas de stratégie de prompt.

[Hypothèse à valider] Sur `/api/chat`, un message `system` de l'appelant remplace le `SYSTEM` du `Modelfile`. Preuve nécessaire : un essai sur un runtime à instruction intégrée, absent de ce poste.

## Goals / Non-Goals

**Goals:**

- Une seule instruction système par appel, dont le propriétaire est déclaré.
- Un refus avant inférence pour toute déclaration absente ou contradictoire.

**Non-Goals:**

- Charger le catalogue de Watchtower ou router par capacité.
- Versionner les prompts des profils dans HEIMDALL.

## Composants et contrats

- **Manifeste** (propriété de Watchtower) : `prompt_strategy: EMBEDDED | INJECTED`, obligatoire, sans valeur par défaut.
- **`domain`** : un type fermé `PromptStrategy` et la règle qui construit les messages d'une demande ; ni Jackson ni YAML (ARCH-004).
- **`ollama`** : appelle `POST /api/show` pour savoir si le runtime porte une instruction ; aucune décision n'y est prise.
- **Configuration** : un modèle de base est `INJECTED` par construction ; l'instruction de l'opération reste dans `application.properties`. `heimdall.engine.profile-manifest` désigne le manifeste d'un profil ; il remplace alors le modèle de base et ses bornes.
- **`watchtower`** : `ManifestReader` lit le manifeste YAML publié ([ARCH-006](../../../docs/architecture/adr/ARCH-006-lecture-des-manifestes-de-watchtower.md), proposé) et produit un `ModelProfile`.

## Flux et états

### Quelle instruction part vers le moteur ?

Portée : cible · Exigences : PRS-01 à PRS-04

```mermaid
flowchart TD
    D["Demande autorisée"] --> S{"Stratégie du modèle"}
    S -->|absente ou inconnue| R1["Refus MANIFEST_INVALID"]
    S -->|EMBEDDED| E["Message user seul"]
    S -->|INJECTED| I{"Instruction intégrée au runtime ?"}
    I -->|oui| R2["Non prêt, UNAVAILABLE"]
    I -->|non| J["Message system de HEIMDALL, puis message user"]
```

Le cumul de configuration (PRS-04) est refusé avant ce flux, au démarrage.

## Decisions

- **D1** — Pas de valeur par défaut : un profil sans stratégie est refusé. Une valeur implicite reproduirait le remplacement silencieux à éviter.
- **D2** — `INJECTED` exige un runtime sans instruction intégrée plutôt que de compter sur le remplacement par Ollama, dont le comportement est une hypothèse et peut varier selon le gabarit du modèle.
- **D3** — La stratégie se lit au démarrage et lors du contrôle de disponibilité, pas à chaque demande.
- **D4** — Un profil `EMBEDDED` reçoit un corps sans `options` : température, seed, contexte et longueur de sortie sont ceux que Watchtower a qualifiés. La borne d'entrée de `OllamaAdapter` s'applique avec `num_ctx` et `num_predict` du manifeste au lieu de la configuration de HEIMDALL (décision du propriétaire, 16 décembre 2026).
- **D5** — Un profil `INJECTED` publié par Watchtower n'est appelé qu'avec l'instruction de référence qui l'a qualifié. Une opération qui a besoin d'une autre instruction appelle un modèle de base.
- **D6** — La passerelle lit le manifeste publié par Watchtower plutôt qu'une copie de ses champs (décision du propriétaire, 17 décembre 2026) ; la dépendance YAML relève d'ARCH-006.
- **D7** — Un runtime `EMBEDDED` doit porter une instruction : sans elle, la stratégie déclarée est fausse et le service se déclare non prêt. La longueur de cette instruction, lue par `/api/show`, entre dans la borne d'entrée ; son texte n'est ni conservé ni journalisé.
- **D8** — Pour un profil `EMBEDDED`, la passerelle garde le gabarit de message de l'opération, qui délimite le texte du client dans le message `user`, et son `keep_alive`, qui n'est pas une option de génération.
- **D9** — Le corps de référence de PRS-06 se compare champ pour champ : `Map.of` ne fixe pas l'ordre des clés d'une exécution à l'autre. Assouplissement de « octet pour octet » validé par le propriétaire le 17 décembre 2026.
- ADR lié : [ARCH-005](../../../docs/architecture/adr/ARCH-005-strategie-de-prompt-des-profils.md), accepté.

## Sécurité et confidentialité

Une instruction intégrée n'est jamais journalisée ni recopiée dans un rapport. Le refus de PRS-04 nomme l'opération et le profil, jamais le texte. Le client ne choisit ni profil ni stratégie (ARCH-002).

## Concurrence et admission

Inchangées : la stratégie ne change pas l'admission.

## Observabilité

La ligne de journal par demande gagne la stratégie et la version du profil (PRS-05).

## Vérification

Tests de non-régression sur faux moteur qui enregistre le corps reçu, exécutés par `mvn -f prototypes/quarkus-gateway/pom.xml verify` :

| Exigence | Test |
| --- | --- |
| PRS-01 | chargement de manifestes synthétiques invalides |
| PRS-02 | aucun `system` ni `template` dans le corps |
| PRS-03 | un seul `system` ; runtime à instruction intégrée déclaré non prêt |
| PRS-04 | démarrage refusé |
| PRS-05 | ligne de journal sans contenu |
| PRS-06 | corps de référence enregistré avant le changement |
| PRS-07 | aucun champ `options` ; refus 422 avec un `num_ctx` réduit |

Un essai sur moteur réel avec un runtime `EMBEDDED` reste indéterminé tant qu'aucun runtime de Watchtower n'est installé sur ce poste.

## Migration Plan

La configuration actuelle reste `INJECTED` et son corps ne change pas (PRS-06). Retour : revenir au commit précédent ; aucune donnée ni client n'est touché. Les clients gardent leur fournisseur direct.

## Risks / Trade-offs

- [Le manifeste de Watchtower ne porte pas encore `prompt_strategy`] → les profils sont refusés jusqu'à sa publication (décision 0009 de Watchtower).
- [`/api/show` change de forme] → disponibilité refusée, jamais supposée.

## Open Questions

- Aucune. `/api/show` d'Ollama 0.40.22 ne rend pas de champ `system` pour `granite4:7b-a1b-h`, sans instruction intégrée (constat du 17 décembre 2026) ; sa présence pour un runtime qui en porte une est vérifiée par l'essai de la tâche 3.2.

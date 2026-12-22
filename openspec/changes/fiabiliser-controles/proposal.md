# Proposal

## Why

L'audit du 19 décembre 2026 (commit `67ab1d2`, rapport hors dépôt) relève cinq contrôles dont le résultat dépend du poste ou dont le périmètre est incomplet. Les corrections de la passerelle (`borner-passerelle`) et les chiffres publiés (`aligner-etat-projet`) s'appuient sur ces contrôles : ils passent en premier.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-TST-04 | Moyenne | `prototypes/quarkus-gateway/pom.xml` : `targetTests` liste huit classes ; `EmbedUseCaseTest`, `VectorBatchTest`, `VectorSignatureTest` et `EmbeddingEnginePolicyTest` manquent, alors que `targetClasses` couvre le code qu'elles testent |
| AUD-TST-02 | Faible | `benchmarks/tests/controls.test.mjs` lit le nom d'utilisateur et le nom d'hôte réels ; `personalData` écarte les valeurs de deux caractères ou moins : le test échoue sur un poste au nom court |
| AUD-TST-06 | Faible | `EnginePolicyTest` conclut à l'arrêt du gardien après 50 ms ; `AdmissionGateTest.awaitQueued` attend 20 ms que le fil entre dans la file |
| AUD-DEP-06 | Faible | Aucun Maven wrapper ; `requireMavenVersion` sans borne haute ; `ubuntu-latest`, `windows-latest` et `java-version: 21` dans les deux workflows ; `engines` accepte Node 22 alors que la CI n'essaie que Node 24 |
| AUD-SEC-10 | Faible | Le contrôle `privacy` de `scripts/foundation/verify.mjs` écarte tout chemin contenant `skills/` et ignore les formats `github_pat_` et `xox…-`, que `.claude/hooks/rules-paths.mjs` refuse |

## What Changes

- Compter les tests vectoriels dans la mutation.
- Rendre hermétique le test des données personnelles et supprimer deux attentes à durée fixe.
- Figer Maven, le JDK, Node et les images de runner.
- Étendre le contrôle `privacy` à tous les fichiers suivis et aux mêmes jetons que le hook.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Seul l'outillage change ; EVAL-02 (`gateway-evaluation`) garde son texte et son scénario.

### Modified Capabilities

Aucune.

## Hors périmètre

- Les autres `Thread.sleep` des tests Java : ils simulent la latence d'un moteur ou scrutent un état avec une borne.
- Étendre la mutation à `rest` et `ollama` (AUD-TST-05, information sans action).
- Signaler un outil absent dans les tests négatifs (AUD-TST-03, information sans action).

## Impact

- **Contrats et clients** : aucun
- **ADR** : aucun ; ni frontière ni technologie structurante ne changent
- **Dépendances et licences** : Maven Wrapper (Apache-2.0), distribution épinglée par empreinte
- **Tâches du backlog** : H-21. Sans dépendance ; précède H-25 et H-26
- **Documentation durable** : `docs/developer/controles.md`, `docs/developer/README.md`

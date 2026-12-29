# Proposal

## Why

L'audit du dépôt au commit `723c00f` (rapport hors dépôt) relève sept constats sur les contrôles, la CI et le contexte donné aux propositions OpenSpec. Chacun est relu sur `main` au commit `c6fb1f6`. Les autres changements de l'audit s'appuient sur ces contrôles : ce lot passe en premier.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-DOC-22 | Moyenne | `openspec/config.yaml` ne cite pas neuf capacités de `openspec/specs/` : `client-isolation`, `injection-evaluation`, `interactive-generation`, `local-generation`, `model-loading`, `profile-identity`, `shared-engine`, `token-rotation`, `usage-bounds`. Il présente deux opérations, « résumé, vecteurs », et aucune partie Génération |
| AUD-DEP-13 | Moyenne | Le job « Mutation » a duré 21 min sur les 40 permises ([exécution du 27 décembre 2026](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/52154256059)). `prototypes/quarkus-gateway/pom.xml` ne fixe pas `<threads>` ; `prototypes/java-client/pom.xml` en fixe quatre |
| AUD-DEP-21 | Faible | La CI emploie le JDK 21.0.13, l'image de `prototypes/quarkus-gateway/Dockerfile` la version 21.0.13.1. Aucun contrôle ne compare les deux |
| AUD-TST-14 | Faible | Le contrôle `traceability` de `scripts/foundation/verify.mjs` exige une colonne « Test » non vide, sans vérifier que le test nommé existe |
| AUD-TST-13 | Faible | `LiveGatewayTest` ne s'exécute qu'avec `heimdall.essai=true`, qu'aucun workflow ne donne |
| AUD-DEP-15 | Faible | Archgate, Gitleaks, Dependency-Check, Node.js et le JDK échappent à Dependabot. « Versions figées » de `docs/developer/controles.md` n'a ni les trois premiers ni échéance de revue |
| AUD-DEP-17 | Faible | `tools/foundation/package.json` et `scripts/foundation/setup.mjs` acceptent toute version de Node.js à partir de 24.0 |

## What Changes

- Décrire la génération et citer chaque capacité dans `openspec/config.yaml`.
- Faire échouer `traceability` quand un test nommé n'existe pas, ou quand une capacité manque au contexte.
- Exécuter `LiveGatewayTest` contre la passerelle et le moteur simulé, dans le job « Prototype ».
- Paralléliser la mutation de la passerelle et publier sa durée.
- Aligner le JDK de la CI et celui de l'image, et contrôler leur écart.
- Dater la revue des outils que Dependabot ne suit pas ; déclarer Dependency-Check dans un profil Maven, que Dependabot lit.
- Resserrer les versions de Node.js admises.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Seuls l'outillage et le contexte des propositions changent. REL-03 (`gateway-release`) garde son texte : `LiveGatewayTest` en ajoute une preuve.

### Modified Capabilities

Aucune.

## Hors périmètre

- Étendre la mutation à `rest` et `ollama`, ou relever son seuil : `renforcer-tests-java` (H-47).
- La version minimale du JDK du poste : `exploitation-bornee` (H-49).
- Les chiffres datés de `docs/project/STATUS.md` : `aligner-documentation` (H-52).

## Impact

- **Type et jalon** : outillage, audit
- **Parties touchées** : Contrôles et CI, Client de référence
- **Application et opérations** : aucune application ; aucune opération ne change
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : aucun
- **ADR** : aucun nouvel ADR ; ARCH-012 (accepté) s'applique au client de référence
- **Dépendances et licences** : aucune nouvelle ; Dependency-Check change d'emplacement, pas de version
- **Tâches du backlog** : H-45. Sans dépendance ; précède H-47 et H-49
- **Documentation durable** : `docs/developer/controles.md`, `docs/developer/openspec.md`

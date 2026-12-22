# Design

## Context

Besoin et preuves : `proposal.md`. Les noms de jobs exigés sur `main` ne changent pas (`.claude/rules/ci-et-scripts.md`).

## Goals / Non-Goals

**Goals:** un contrôle rouge désigne le code, jamais le poste ; un contrôle vert couvre ce qu'il annonce.

**Non-Goals:** relever les seuils de couverture ou de mutation.

## Composants et contrats

| Fichier | Changement |
| --- | --- |
| `prototypes/quarkus-gateway/pom.xml` | Quatre classes ajoutées à `targetTests` |
| `benchmarks/src/manifest.mjs` | `personalData` reçoit l'identité en paramètre, celle du poste par défaut |
| `application/ModelKeeper.java` | `close()` attend la fin du fil, avec une borne |
| `prototypes/quarkus-gateway/mvnw`, `.mvn/wrapper/` | Maven figé |
| `.github/workflows/*.yml` | Runner, JDK et Maven figés |
| `scripts/foundation/verify.mjs` | Périmètre et motifs de `privacy` |

## Flux et états

Non applicable : aucun flux nouveau.

## Decisions

- **D1 — Lister les classes, sans motif.** Écarté : `io.heimdall.gateway.*Test`, qui lancerait les tests `@QuarkusTest` dans PIT. Un test compare la liste aux classes sans `@QuarkusTest` : un oubli devient visible.
- **D2 — Le seuil de mutation de 75 % ne baisse pas.** Si les nouvelles classes le font échouer, ajouter les assertions manquantes.
- **D3 — `ModelKeeper.close()` attend la fin du fil.** Le test vérifie ensuite que le fil est terminé, sans durée arbitraire. Écarté : allonger l'attente du test, qui ne prouve toujours pas l'arrêt.
- **D4 — `awaitQueued` observe l'état du fil** (en attente) au lieu de dormir. Le code d'admission ne change pas.
- **D5 — Node 24 devient la version minimale**, seule version essayée en CI. Écarté : une matrice Node 22 et 24, sans besoin connu.
- **D6 — `privacy` lit tous les fichiers suivis.** Aucun des six fichiers de `.claude/skills/` ne contient de chemin personnel ni de jeton : l'exclusion n'a pas d'objet. Une exception future se déclare par chemin exact.
- **D7 — Les motifs de jetons restent dans deux fichiers**, car un hook n'importe rien hors de `.claude/hooks/`. Un test compare les deux jeux sur les mêmes exemples fictifs.

## Sécurité et confidentialité

Le wrapper vérifie l'empreinte SHA-256 de la distribution Maven. Les exemples de jetons des tests sont assemblés à l'exécution, pour que ni `privacy` ni Gitleaks ne les prennent pour des secrets.

## Concurrence et admission

`close()` attend au plus une durée fixe : un moteur bloqué ne retient pas l'arrêt de la passerelle.

## Observabilité

`ModelKeeper` écrit un avertissement sans contenu quand son fil dépasse l'attente de `close()`. Aucun autre journal ne change.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-TST-04 | Rapport PIT avec des mutants de `EmbedUseCase` détectés ; test de complétude de la liste |
| AUD-TST-02 | Test avec une identité injectée, dont un nom de deux caractères |
| AUD-TST-06 | `EnginePolicyTest` et `AdmissionGateTest` réussis 50 fois de suite |
| AUD-DEP-06 | Contrôles de PR verts avec les versions figées |
| AUD-SEC-10 | Tests négatifs : chemin personnel dans un skill, jeton fictif de chaque format |

## Migration Plan

Fusionner en une PR. Retour : annuler les commits. Aucun client n'est concerné : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Une image de runner figée est un jour retirée] → le job échoue avec un message explicite ; montée manuelle.
- [PIT plus long avec quatre classes de plus] → contrôle planifié, hors des PR.

## Open Questions

Aucune. `close()` attend au plus 2 s : face à un serveur local qui ne répond pas, l'arrêt prend quelques millisecondes (essai local du 22 décembre 2026, sonde non versionnée).

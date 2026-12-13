# État du projet

Au 13 décembre 2026, branche locale `feat/m0-technical-foundation`. Rien n'est publié ni fusionné.

| Étape | État | Preuve |
| --- | --- | --- |
| OpenSpec, Archgate, arc42 | En place | [Guide](../developer/README.md), [matrice](TRACEABILITY.md) |
| H-01 — environnement et corpus | Terminé | [Manifeste](../benchmarks/m0/manifest.json) |
| H-02 — banc d'essai | Terminé | [Banc](../benchmarks/README.md) |
| H-03 — prototypes | Terminé | [Rapport M0](../benchmarks/m0/rapport-m0.md) |
| H-09 — CI | Non lancé, avec M1 | [Contrôles prévus](../developer/controles.md) |
| M1 | Ouvert, aucune tâche terminée | [ARCH-003](../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md) |

## Contrôles exécutés

| Contrôle | Résultat |
| --- | --- |
| `scripts/foundation/verify` sur un clone propre, Windows | Conforme ; dix contrôles |
| Tests négatifs des fondations | 16 sur 16 |
| Tests du banc | 26 sur 26 |
| `mvn verify -Pmutation,sbom` | 29 tests ; 40 mutants détectés sur 42 ; SpotBugs sans alerte |
| Gitleaks 8.30.1 sur l'historique | Aucune fuite |
| Vulnérabilités, par interrogation d'OSV | Prototype : aucune ; LiteLLM : 1 paquet ; Portkey : 2 paquets |

Non exécutés : CI, OWASP Dependency-Check, fondations et mesures sous Linux, Compose, WSL et NAS.

## Versions

| Outil | Version |
| --- | --- |
| OpenSpec | 2.2.0 |
| Archgate | 0.61.0 |
| Ollama | 0.40.22, modèle `granite4:7b-a1b-h` |
| LiteLLM Proxy, Portkey Gateway | 1.108.26, 1.15.2 |
| Quarkus, Java | 3.33.5, 21 |

## Blocages et points ouverts

- **M1 ouvert** par [ARCH-003](../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md), accepté le 14 décembre 2026 ; le [relevé d'usage](../benchmarks/m1/releve-usage.md) ne montre aucun moteur partagé.
- M2 : seul le cadrage du contrat vectoriel (H-12) est ouvert.
- Besoin d'une passerelle non démontré : ARGOS, MINOS et JARVIS ont chacun leur Ollama, et seule ARGOS utilise le sien ([relevé](../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste)).
- Consigne parasite suivie dans un article piégé sur deux : sans correction ([relecture](../benchmarks/m0/relecture.md)).
- H-04 à H-08 et H-10 sont ouverts ; H-11, H-13 à H-18 ne le sont pas ([suivi](../etude/backlog.md#suivi-openspec)).
- ARCH-002, SEC-001 et DATA-001 restent proposés.
- Heures de maintenance et tarif d'électricité : absents.
- Compatibilité réelle avec ARGOS et retour arrière (T10) : non essayés, ils relèvent de H-08.

## Reprendre

1. Exécuter `scripts/foundation/setup`, puis `scripts/foundation/verify`.
2. Suivre les tâches de `openspec/changes/resume-local/` et `contrat-vectoriel/`.
3. Rejouer une mesure avec le [banc](../benchmarks/README.md) si un paramètre change.

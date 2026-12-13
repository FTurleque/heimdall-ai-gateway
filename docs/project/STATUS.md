# État du projet

Au 13 décembre 2026, branche locale `feat/m0-technical-foundation`. Rien n'est publié ni fusionné.

| Étape | État | Preuve |
| --- | --- | --- |
| OpenSpec, Archgate, arc42 | En place | [Guide](../developer/README.md), [matrice](TRACEABILITY.md) |
| H-01 — environnement et corpus | Terminé | [Manifeste](../benchmarks/m0/manifest.json) |
| H-02 — banc d'essai | Terminé | [Banc](../benchmarks/README.md) |
| H-03 — prototypes | Mesuré, décision en attente | [Rapport M0](../benchmarks/m0/rapport-m0.md) |
| H-09 — CI | Ouvert | [Contrôles prévus](../developer/controles.md) |
| M1 | Non commencé | Attend ARCH-001 |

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

- ARCH-001 reste proposé, par choix du propriétaire, jusqu'aux preuves manquantes. Ollama direct reste en place.
- Besoin d'une passerelle : ARGOS, MINOS et JARVIS ont chacun leur Ollama ([relevé](../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste)). Volume et chevauchement des demandes : absents.
- Relecture humaine des douze résumés : page locale prête, `benchmarks/work/m0/relecture.html`, non versionnée.
- Acceptation ou refus d'ARCH-002, SEC-001 et DATA-001, proposés.
- Heures de maintenance et tarif d'électricité : absents.
- Compatibilité réelle avec ARGOS et retour arrière (T10) : non essayés, ils relèvent de H-08.

## Reprendre

1. Exécuter `scripts/foundation/setup`, puis `scripts/foundation/verify`.
2. Lire le [rapport M0](../benchmarks/m0/rapport-m0.md) et confirmer le besoin de contrôle par client, relire les douze résumés, puis statuer sur ARCH-001.
3. Rejouer une mesure avec le [banc](../benchmarks/README.md) si un paramètre change.

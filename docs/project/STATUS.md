# État du projet

Au 13 décembre 2026, branche locale `feat/m0-technical-foundation`. Rien n'est publié ni fusionné.

| Étape | État | Preuve |
| --- | --- | --- |
| OpenSpec, Archgate, arc42 | En place | [Guide](../developer/README.md), [matrice](TRACEABILITY.md) |
| H-01 — environnement et corpus | Terminé | [Manifeste](../benchmarks/m0/manifest.json) |
| H-02 — banc d'essai | Terminé | [Banc](../benchmarks/README.md) |
| H-03 — prototypes | Terminé | [Rapport M0](../benchmarks/m0/rapport-m0.md) |
| H-09 — CI | Non lancé, avec M1 | [Contrôles prévus](../developer/controles.md) |
| M1 | Non lancé | [ARCH-001](../architecture/adr/ARCH-001-choix-du-moteur-de-routage.md) garde Ollama direct |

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

- **Projet arrêté à M0**, par décision du propriétaire du 13 décembre 2026 : Ollama direct suffit.
- Besoin d'une passerelle non démontré : ARGOS, MINOS et JARVIS ont chacun leur Ollama, et seule ARGOS utilise le sien ([relevé](../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste)).
- Consigne parasite suivie dans un article piégé sur deux : sans correction ([relecture](../benchmarks/m0/relecture.md)).
- H-04 à H-18 sont cadrés dans OpenSpec, pas lancés ([suivi](../etude/backlog.md#suivi-openspec)). Seul H-09 peut démarrer sans passerelle.
- ARCH-002, SEC-001 et DATA-001 restent proposés : à trancher seulement en cas de reprise.
- Heures de maintenance et tarif d'électricité : absents.
- Compatibilité réelle avec ARGOS et retour arrière (T10) : non essayés, ils relèvent de H-08.

## Reprendre

1. Exécuter `scripts/foundation/setup`, puis `scripts/foundation/verify`.
2. Si deux applications utilisent un même moteur, refaire le [relevé d'usage](../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste), puis proposer un ADR qui remplace ARCH-001.
3. Rejouer une mesure avec le [banc](../benchmarks/README.md) si un paramètre change.

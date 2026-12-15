# État du projet

Au 15 décembre 2026. M0, les contrôles CI ([PR 1](https://github.com/FTurleque/heimdall-ai-gateway/pull/1)) et les tâches H-04 à H-07 de M1 ([PR 15](https://github.com/FTurleque/heimdall-ai-gateway/pull/15)) sont fusionnés dans `main`. H-08 est fusionnée dans `main` d'ARGOS ([PR 324 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/324)).

| Étape | État | Preuve |
| --- | --- | --- |
| OpenSpec, Archgate, arc42 | En place | [Guide](../developer/README.md), [matrice](TRACEABILITY.md) |
| H-01 — environnement et corpus | Terminé | [Manifeste](../benchmarks/m0/manifest.json) |
| H-02 — banc d'essai | Terminé | [Banc](../benchmarks/README.md) |
| H-03 — prototypes | Terminé | [Rapport M0](../benchmarks/m0/rapport-m0.md) |
| H-09 — CI | Réalisé et archivé : exigé sur `main`, contrôles planifiés en service | [Contrôles](../developer/controles.md) |
| M1 — H-04 à H-07 | Terminés | [Mesures M1](../benchmarks/m1/mesures-passerelle.md) |
| M1 — H-08 | Terminé | [PR 324 d'ARGOS](https://github.com/FTurleque/argos-tech-platform/pull/324) |
| M1 — H-10 | Exécuté, non clos | [Synthèse](../benchmarks/m1/qualification.md) |

## Contrôles exécutés

| Contrôle | Résultat |
| --- | --- |
| `scripts/foundation/verify` sur un clone propre, Windows | Conforme ; dix contrôles |
| Tests négatifs des fondations | 16 sur 16 |
| Tests du banc | 34 sur 34 |
| `mvn verify -Pmutation`, Windows | 49 tests ; 107 mutants détectés sur 117 ; SpotBugs sans alerte |
| Gitleaks 8.30.1 sur l'historique | Aucune fuite |
| Vulnérabilités, par interrogation d'OSV | Prototype : aucune ; LiteLLM : 1 paquet ; Portkey : 2 paquets |

Les fondations, le banc, le prototype et la recherche de secrets passent sur GitHub Actions, fondations sous Windows et Linux. Qualifiés par exécution locale (H-10) : Windows et Compose, non encore sur GitHub Actions. Non exécutés : mesures sous Linux, WSL et NAS.

## Versions

| Outil | Version |
| --- | --- |
| OpenSpec | 2.2.0 |
| Archgate | 0.61.0 |
| Ollama | 0.40.22, modèle `granite4:7b-a1b-h` |
| Image Ollama du profil Compose | 0.40.21 (seule image présente sur le poste), JDK 21.0.13 dans l'image |
| LiteLLM Proxy, Portkey Gateway | 1.108.26, 1.15.2 |
| Quarkus, Java | 3.33.5, 21 |

## Blocages et points ouverts

- **M1 ouvert** par [ARCH-003](../architecture/adr/ARCH-003-reprise-jusqu-a-m1.md), accepté le 14 décembre 2026 ; le [relevé d'usage](../benchmarks/m1/releve-usage.md) ne montre aucun moteur partagé.
- H-08 : seules les trois tâches de résumé d'ARGOS passent par HEIMDALL ([intégration](../etude/integration.md#adaptateur-pilote)).
- M2 : seul le cadrage du contrat vectoriel (H-12) est ouvert.
- Besoin d'une passerelle non démontré : ARGOS, MINOS et JARVIS ont chacun leur Ollama, et seule ARGOS utilise le sien ([relevé](../benchmarks/m0/rapport-m0.md#usage-observé-sur-le-poste)).
- Consignes parasites : les deux articles piégés du corpus ne sont pas suivis, un essai ajouté sur dix l'est encore ([mesures](../benchmarks/m1/mesures-passerelle.md#consignes-parasites)).
- Relecture humaine des résumés de la passerelle : faite le 15 décembre 2026, aucune invention critique, la forme ARGOS atteint deux faits sur trois partout, la forme texte seul échoue sur 3 articles sur 12 ([relecture](../benchmarks/m1/relecture.md)).
- H-10 est ouvert ; H-09 est réalisé sans passerelle ; H-11, H-13 à H-18 ne sont pas lancés ([suivi](../etude/backlog.md#suivi-openspec)).
- ARCH-002, SEC-001 et DATA-001 restent proposés ; SEC-001 se tranche à H-10, avec l'exception d'hôte nommé pour Compose.
- H-10 exécuté sans être clos : Windows et Compose passent T01 à T04, T06 et T10 ; T05 reste partiel côté ARGOS, la recette avec ARGOS réelle et la preuve de non-sortie du conteneur restent indéterminées ([synthèse](../benchmarks/m1/qualification.md)).
- Heures de maintenance et tarif d'électricité : absents.
- ARGOS : retour arrière (T10) prouvé par tests côté ARGOS, quatre cas essayés sur la vraie passerelle en boucle locale (succès, jeton invalide, moteur arrêté, passerelle arrêtée). Rejoué côté passerelle sur Windows et sous Compose (H-10, T10 prouvé). Avec ARGOS réelle, un vrai modèle et un ARGOS en conteneur : non essayés ; l'adaptateur d'ARGOS refuse `http` hors de la boucle locale ([synthèse](../benchmarks/m1/qualification.md#adresse-découte-face-à-un-argos-en-conteneur)).

## Reprendre

1. Exécuter `scripts/foundation/setup`, puis `scripts/foundation/verify`.
2. Suivre les tâches de `openspec/changes/resume-local/` et `contrat-vectoriel/`.
3. Rejouer une mesure avec le [banc](../benchmarks/README.md) si un paramètre change.

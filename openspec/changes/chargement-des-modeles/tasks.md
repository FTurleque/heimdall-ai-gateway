# Tasks

## 1. Préalable

- [x] 1.1 H-44 — **(manuelle, propriétaire)** Statuer sur ARCH-015. Aucune tâche de code ne commence avant. Preuve : ARCH-015 accepté le 27 décembre 2026, l'[index des décisions](../../../docs/architecture/arc42/09-decisions.md)
- [ ] 1.2 H-44 — Vérifier sur un Ollama lancé par le banc que `POST /api/embed` avec une liste vide charge un modèle de vecteurs. Parties : Banc de mesure. Dépend de : 1.1. Fin : le modèle apparaît dans `/api/ps`, ou `OllamaLoads` emploie un texte synthétique fixe. Preuve : relevé dans `docs/benchmarks/h44/`

## 2. Chargement d'une demande

- [ ] 2.1 H-44 — Ajouter `LoadPort`, `LoadTarget` et `OllamaLoads` (CHM-01). Parties : Moteur et disponibilité. Dépend de : 1.2. Fin : le contexte envoyé au chargement est celui de l'inférence ; cloud actif ou runtime non qualifié refusent le chargement. Preuve : test de l'adaptateur sur faux moteur, comme `EnginePolicyTest`
- [ ] 2.2 H-44 — Ajouter `ModelLoads` et le transfert de la place par `Admission` (CHM-01, CHM-02). Parties : Moteur et disponibilité, Identité et admission. Dépend de : 2.1. Fin : CHM-01-S1 à S5 et CHM-02-S1 à S3 passent sur doublure, sans attente fixe ; la mutation qui oublie de rendre la place, ou qui interrompt le chargement, est détectée ; la classe de test figure dans `targetTests`. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify -Pmutation`
- [ ] 2.3 H-44 — Appeler `ModelLoads` depuis le résumé, les vecteurs, la génération et son flux (CHM-01). Parties : Résumé, Vecteurs, Assemblage et configuration. Dépend de : 2.2. Fin : CHM-01-S1, S2 et S4 passent pour chaque opération ; un flux reçoit son refus avant le premier fragment (DLG-05). Preuve : tests de contrat des trois opérations sur faux moteur

## 3. Maintien et disponibilité

- [ ] 3.1 H-44 — Faire prolonger sans recharger par `ModelKeeper`, sous la place active (CHM-03). Parties : Moteur et disponibilité. Dépend de : 2.1. Fin : CHM-03-S1 à S3 passent ; S1 est apparié à S2, qui prouve que la prolongation existe. Preuve : `ModelKeeperTest`
- [ ] 3.2 H-44 — Rendre prêt un service dont le modèle est évincé (Disponibilité, OBS-04). Parties : Moteur et disponibilité. Dépend de : 3.1. Fin : RDY-01 à RDY-06 et OBS-04-S1 à S5 passent. Preuve : `ModelKeeperTest`, `AvailabilityTest`, `SummaryContractTest`
- [ ] 3.3 H-44 — Mettre à jour les descriptions de `/health/ready` et d'`OperationStates` dans `docs/api/heimdall.yaml`, selon la règle de version du contrat. Parties : Réception HTTP. Dépend de : 3.2. Preuve : `verify --only=openapi,versions`

## 4. Documentation

- [ ] 4.1 H-44 — Reporter chaque ligne de « Vues du changement » à sa destination, avec `docs/architecture/arc42/08-concepts-transverses.md`. Dépend de : 3.2. Fin : version et date de chaque en-tête arc42 incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 4.2 H-44 — Retirer de `docs/etude/exploitation.md` le chargement manuel des modèles, et décrire 504 puis 429 pendant un chargement. Dépend de : 5.1. Preuve : `verify --only=links,configuration`

## 5. Essai sur moteur réel

- [ ] 5.1 H-44 — Rejouer `node benchmarks/h33.mjs reel` sur la passerelle modifiée : premier accès, changements de modèle, charge commune et sonde. Parties : Banc de mesure. Dépend de : 3.2. Fin : demandes servies et sondes à 200 comparées au relevé de H-33 ; Alfred et les vecteurs finissent par répondre 200 sans chargement manuel, ou l'écart est publié ; la première lecture du disque, si elle n'est pas provoquée, reste indéterminée. Preuve : rapport dans `docs/benchmarks/h44/`
- [ ] 5.2 H-44 — Rejouer la recette du profil Compose. Dépend de : 3.2. Fin : mêmes statuts, ou écart expliqué ; non exécutée, elle est publiée indéterminée. Preuve : même rapport

## 6. Clôture

- [ ] 6.1 H-44 — Mettre à jour R-15, R-16 et R-17 dans `docs/architecture/risks/register.md` et `docs/architecture/arc42/11-risques-dette.md`. Dépend de : 5.1. Preuve : `verify --only=links`
- [ ] 6.2 H-44 — Mettre à jour `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md` et `docs/etude/backlog.md`. Fin : chaque exigence a sa preuve ou la nomme manquante. Preuve : `verify --only=traceability`
- [ ] 6.3 H-44 — Exécuter `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

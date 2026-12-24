# Tasks

## 1. Décisions

- [x] 1.1 H-27 — Rédiger un nouvel ADR (préfixe GEN) au statut « Proposé », avec l'exception `gabarit/`, et l'ajouter à l'index (AUD-DOC-05). Preuve : `verify --only=registry,rules,links` → [GEN-002](../../../../docs/architecture/adr/GEN-002-registre-unique-et-gabarits.md), 11 décisions reconnues et 8 règles exécutées le 24 décembre 2026
- [x] 1.2 H-27 — **(manuelle, propriétaire)** Accepter le nouvel ADR et passer GEN-001 à « Remplacé par » son identifiant (AUD-DOC-05). Dépend de : 1.1. Preuve : statuts et dates → GEN-002 accepté et GEN-001 remplacé le 24 décembre 2026 dans l'[index](../../../../docs/architecture/arc42/09-decisions.md) ; réponse du propriétaire dans `decisions` de `docs/project/sprints/campaigns/audit-s6.json` (clé `adr`)
- [x] 1.3 H-27 — Transférer les règles de GEN-001 au nouvel ADR et citer `gabarit/` dans `docs/developer/archgate.md` et `.claude/rules/arc42-architecture.md` (AUD-DOC-05). Dépend de : 1.2. Preuve : `verify --only=registry,rules,types` → conforme le 24 décembre 2026 ; [guide Archgate](../../../../docs/developer/archgate.md#écrire-une-décision)
- [x] 1.4 H-27 — Corriger le statut de SEC-001 dans le commentaire d'`application.properties` (AUD-DOC-06). Preuve : `prototypes/quarkus-gateway/src/main/resources/application.properties` → le commentaire cite SEC-001 sans statut

## 2. Références d'usage

- [x] 2.1 H-27 — Écrire la référence de configuration dans `docs/etude/exploitation.md` : clés, variables, défauts, fichier des clients, renvoi au contrat pour les codes d'erreur (AUD-DOC-12). Preuve : relecture d'un démarrage suivi pas à pas → [référence](../../../../docs/etude/exploitation.md#référence-de-configuration) ; [relevé des démarrages](#relevé-des-démarrages), avec ce qui reste non prouvé
- [x] 2.2 H-27 — Renommer `docs/benchmarks/README.md` « Banc de mesure », y décrire les scripts de `m2/`, et corriger le libellé du guide du développeur (AUD-DOC-13). Preuve : `verify --only=links` → [banc de mesure](../../../../docs/benchmarks/README.md#comparer-et-essayer-les-vecteurs-m2), [guide du développeur](../../../../docs/developer/README.md)
- [x] 2.3 H-27 — Retirer la plage de numéros des quatre libellés du backlog (AUD-DOC-11). Preuve : aucune occurrence de « H-01 à H-18 » → aucune occurrence hors de ce changement, qui cite le constat
- [x] 2.4 H-27 — Ajouter le test de couverture des variables `HEIMDALL_*` (AUD-DOC-12). Parties : Contrôles et CI, Assemblage et configuration. Dépend de : 2.1. Fin : une variable retirée de la page le fait échouer, une liste vide aussi. Preuve : test et son défaut volontaire → contrôle `configuration` de [verify.mjs](../../../../scripts/foundation/verify.mjs) et sept défauts volontaires dans [negative.test.mjs](../../../../scripts/foundation/tests/negative.test.mjs)

## 3. Outillage

- [x] 3.1 H-27 — Réécrire `.archgate/lint/README.md` en français, sans fichier absent (AUD-DOC-14). Preuve : page mise à jour → [page](../../../../.archgate/lint/README.md)
- [x] 3.2 H-27 — Dire dans `.claude/README.md` que `agent-memory/archgate-developer/` appartient à l'agent du plugin Archgate (AUD-DOC-14). Preuve : page mise à jour → [section Agents](../../../../.claude/README.md#agents)
- [x] 3.3 H-27 — **(manuelle)** Constater le rendu des vues C4 des chapitres arc42 03, 05 et 07 sur GitHub et dater le constat dans `docs/architecture/README.md` (AUD-DOC-14). Preuve : page mise à jour → [rendu des diagrammes](../../../../docs/architecture/README.md#rendu-des-diagrammes), sept vues lues

## 4. Clôture

- [x] 4.1 H-27 — Reporter chaque ligne de « Vues du changement » à sa destination : `docs/developer/controles.md` et `docs/developer/archgate.md`. Preuve : `verify --only=mermaid,links` → 112 diagrammes conformes ; [variables documentées](../../../../docs/developer/controles.md#variables-documentées), [remplacement d'une décision](../../../../docs/developer/archgate.md#remplacer-une-décision-qui-porte-des-règles)
- [x] 4.2 H-27 — Exécuter `scripts/foundation/verify`. Fin : sortie 0 → `node scripts/foundation/verify.mjs`, sortie 0, 13 contrôles, sous Windows le 24 décembre 2026

## Relevé des démarrages

Tâche 2.1, 24 décembre 2026, Windows 10, JDK 21.0.13.1, jar construit par `mvn verify`. L'adresse du moteur est un port de boucle locale fermé. Une valeur refusée au démarrage, ou un autre port, montre la source retenue ; chaque couple est essayé dans les deux sens.

| Variable | Valeur distinctive | Fichier de `QUARKUS_CONFIG_LOCATIONS` et variable | `config/application.properties` et variable |
| --- | --- | --- | --- |
| `HEIMDALL_PORT` | 18096 au lieu de 18095, port d'écoute du journal | fichier | fichier |
| `HEIMDALL_ENGINE_URL` | hôte non autorisé, refusé | fichier | variable |
| `HEIMDALL_ENGINE_MODEL` | `essai:cloud`, refusé | fichier | variable |
| `HEIMDALL_ENGINE_INSTRUCTION` | vide avec un modèle de base, refusée | fichier | variable |
| `HEIMDALL_MAX_WAIT` | `invalide`, refusée | fichier | fichier |
| `HEIMDALL_MAX_TOTAL` | `6M`, refusée | fichier | fichier |

| Autre essai | Résultat |
| --- | --- |
| Profil `EMBEDDED` (`embedded.yaml` des tests), consigne par défaut | refusé |
| Même profil, `heimdall.engine.instruction=` dans l'un ou l'autre fichier | démarre |
| `$env:X = ""` sous Windows PowerShell 5.1 | variable supprimée |
| `QUARKUS_CONFIG_LOCATIONS` : chemin relatif, ou `file:///` | fichier lu |
| `QUARKUS_CONFIG_LOCATIONS` : chemin Windows avec lettre de lecteur | refusé, `Scheme … not supported` |
| `QUARKUS_CONFIG_LOCATIONS` : fichier absent | démarre, sans message |
| Jeton en double, jeton vide | refusés |
| `HEIMDALL_MAX_TOTAL=5M` ; `heimdall.admission.body-timeout` à `15S` | refusés |
| Hôte du moteur listé dans `heimdall.engine.allowed-hosts` | démarre |
| `heimdall.vectors.model` sans `reference-version` | refusé |

Non prouvé par ces essais : tout effet pendant une demande (codes, délais, graine, durée de garde du modèle), relu dans le code seulement ; les variables du Compose, relues dans `compose.yaml` ; Linux ; un démarrage avec moteur.

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

# Tasks

## 1. Images

- [x] 1.1 H-23 — Désigner les images Temurin, Ollama et Node par version et empreinte, et supprimer `HEIMDALL_OLLAMA_VERSION` (DPL-02, AUD-DEP-01). Preuve : `docker compose config` → [`compose.yaml`](../../../../prototypes/quarkus-gateway/deploiement/compose.yaml), [images](../../../../docs/benchmarks/h23/rapport.md#images)
- [x] 1.2 H-23 — Contrôler les empreintes dans `scripts/foundation/verify`, avec un test négatif (DPL-02, AUD-DEP-01). Dépend de : 1.1. Preuve : `node --test scripts/foundation/tests/negative.test.mjs` → [tests négatifs](../../../../scripts/foundation/tests/negative.test.mjs)
- [x] 1.3 H-23 — Passer l'image à un JRE 21 et lui donner un `HEALTHCHECK` (AUD-DEP-03). Dépend de : 1.1. Fin : conteneur sain hors Compose. Preuve : sortie de `docker inspect` → [images](../../../../docs/benchmarks/h23/rapport.md#images)
- [x] 1.4 H-23 — Ajouter à Dependabot les écosystèmes du Dockerfile et du Compose, Ollama ignoré (AUD-DEP-02). Preuve : journal de la première exécution → 22 décembre 2026, [Dockerfile](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51087961984) (Temurin proposé), [Compose](https://github.com/FTurleque/heimdall-ai-gateway/actions/runs/51087963219) (Node proposé, « All versions of ollama/ollama ignored »)

## 2. Ressources et jetons

- [x] 2.1 H-23 — Mesurer la mémoire et les processus de chaque service, puis fixer les limites (DPL-03, AUD-DEP-03). Preuve : rapport dans `docs/benchmarks/` → [ressources](../../../../docs/benchmarks/h23/rapport.md#ressources)
- [x] 2.2 H-23 — Essayer `ollama` et `chargement-poids` sans root ; garder root avec sa raison écrite si l'essai échoue (AUD-DEP-03). Preuve : commentaire du Compose et résultat dans le rapport → [exécution sans root](../../../../docs/benchmarks/h23/rapport.md#exécution-sans-root)
- [x] 2.3 H-23 — Lire les clients dans un secret Compose et retirer les jetons de `environment` (DPL-01, AUD-SEC-06). Preuve : recette Compose → [jetons](../../../../docs/benchmarks/h23/rapport.md#jetons)
- [x] 2.4 H-23 — Adapter `benchmarks/h10.mjs` au fichier de clients et y ajouter les relevés de DPL-01 et DPL-03. Dépend de : 2.1, 2.3. Preuve : `node benchmarks/h10.mjs compose` → [relevé](../../../../docs/benchmarks/h23/qualification-compose.json)

## 3. Droits

- [x] 3.1 H-23 — Écrire « tous droits réservés » dans `LICENSE`, `README.md`, `pom.xml` et les `package.json` du dépôt (AUD-DEP-05). Preuve : fichiers publiés → [LICENSE](../../../../LICENSE)
- [x] 3.2 H-23 — **(manuelle, propriétaire)** Relire le texte de `LICENSE` avant la fusion (AUD-DEP-05). Preuve : accord du propriétaire donné le 22 décembre 2026 dans la session coordinatrice, sur le texte du commit `735cae4` → [LICENSE](../../../../LICENSE)

## 4. Clôture

- [x] 4.1 Rejouer la recette H-10 Compose complète et publier son rapport. Fin : aucun recul par rapport à `docs/benchmarks/m1/qualification-compose.md` → [recette](../../../../docs/benchmarks/h23/rapport.md#recette-h-10)
- [x] 4.2 Mettre à jour `docs/project/TRACEABILITY.md`. Fin : DPL-01 à DPL-03 ont un statut et une preuve. Preuve : `verify --only=traceability` → [matrice](../../../../docs/project/TRACEABILITY.md)
- [x] 4.3 Reporter les informations durables dans `docs/etude/exploitation.md` et `docs/architecture/arc42/07-vue-deploiement.md`. Preuve : pages mises à jour → [exploitation](../../../../docs/etude/exploitation.md), [§7](../../../../docs/architecture/arc42/07-vue-deploiement.md)
- [x] 4.4 Exécuter `scripts/foundation/verify`. Fin : sortie 0 → sortie 0 le 22 décembre 2026, [contrôle](../../../../scripts/foundation/verify.mjs)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

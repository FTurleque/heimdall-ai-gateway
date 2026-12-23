# Tasks

## 1. Recette Compose

- [x] 1.1 H-29 — Accepter le dossier de relevé `h29` dans `benchmarks/h10.mjs`, puis rejouer `node benchmarks/h10.mjs compose h29` sur les images de `main` (AUD-DEP-10). Fin : mêmes statuts que H-23, ou écart consigné. Preuve : `docs/benchmarks/h29/` → mêmes statuts que H-23, [relevé](../../../docs/benchmarks/h29/qualification-compose.json), [comparaison](../../../docs/benchmarks/h29/rapport.md#statuts)
- [x] 1.2 H-29 — Publier le rapport de la recette avec ses points indéterminés, et y renvoyer depuis `docs/etude/exploitation.md` (AUD-DEP-10). Dépend de : 1.1. Preuve : pages mises à jour → [points indéterminés](../../../docs/benchmarks/h29/rapport.md#indéterminé), [exploitation](../../../docs/etude/exploitation.md#docker-compose--profil-isolé)

## 2. Montées automatiques

- [x] 2.1 H-29 — Construire l'image dans le job « Prototype » et attendre l'état sain (AUD-DEP-10). Fin : les mêmes commandes réussissent sur le poste, et échouent avec une image qui ne démarre pas. Preuve : `controles.yml` et sortie des deux essais → [`controles.yml`](../../../.github/workflows/controles.yml), [essais sur le poste](../../../docs/benchmarks/h29/rapport.md#image-construite-à-chaque-pull-request) ; exécution sur GitHub Actions indéterminée jusqu'à la PR
- [x] 2.2 H-29 — Ignorer les versions majeures de Node pour le Compose dans `.github/dependabot.yml` (AUD-DEP-10). Preuve : fichier mis à jour → [`dependabot.yml`](../../../.github/dependabot.yml)

## 3. Fins de ligne

- [x] 3.1 H-29 — Refuser dans `verify` un fichier texte enregistré en CRLF ou mixte, avec un test négatif (AUD-DEP-11). Preuve : `scripts/foundation/tests/negative.test.mjs` → [tests négatifs](../../../scripts/foundation/tests/negative.test.mjs), [contrôle](../../../scripts/foundation/verify.mjs)

## 4. Clôture

- [x] 4.1 Mettre à jour `docs/developer/controles.md`, le backlog et l'état du projet (H-29). Preuve : pages mises à jour → [contrôles](../../../docs/developer/controles.md#fins-de-ligne), [backlog](../../../docs/etude/backlog.md#suivi-openspec), [état du projet](../../../docs/project/STATUS.md)
- [x] 4.2 Exécuter `scripts/foundation/verify`, ses tests négatifs, les tests du banc et `mvn verify`. Fin : sortie 0 → sortie 0 le 23 décembre 2026 : 12 contrôles, 53 tests négatifs, 72 tests du banc, 144 tests Java ; [commandes](../../../docs/developer/controles.md)

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

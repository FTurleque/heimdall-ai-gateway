# Tasks

## 1. Recette Compose

- [ ] 1.1 H-29 — Accepter le dossier de relevé `h29` dans `benchmarks/h10.mjs`, puis rejouer `node benchmarks/h10.mjs compose h29` sur les images de `main` (AUD-DEP-10). Fin : mêmes statuts que H-23, ou écart consigné. Preuve : `docs/benchmarks/h29/`
- [ ] 1.2 H-29 — Publier le rapport de la recette avec ses points indéterminés, et y renvoyer depuis `docs/etude/exploitation.md` (AUD-DEP-10). Dépend de : 1.1. Preuve : pages mises à jour

## 2. Montées automatiques

- [ ] 2.1 H-29 — Construire l'image dans le job « Prototype » et attendre l'état sain (AUD-DEP-10). Fin : les mêmes commandes réussissent sur le poste, et échouent avec une image qui ne démarre pas. Preuve : `controles.yml` et sortie des deux essais
- [ ] 2.2 H-29 — Ignorer les versions majeures de Node pour le Compose dans `.github/dependabot.yml` (AUD-DEP-10). Preuve : fichier mis à jour

## 3. Fins de ligne

- [ ] 3.1 H-29 — Refuser dans `verify` un fichier texte enregistré en CRLF ou mixte, avec un test négatif (AUD-DEP-11). Preuve : `scripts/foundation/tests/negative.test.mjs`

## 4. Clôture

- [ ] 4.1 Mettre à jour `docs/developer/controles.md`, le backlog et l'état du projet (H-29). Preuve : pages mises à jour
- [ ] 4.2 Exécuter `scripts/foundation/verify`, ses tests négatifs, les tests du banc et `mvn verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

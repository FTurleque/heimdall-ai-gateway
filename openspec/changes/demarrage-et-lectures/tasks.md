# Tasks

Les groupes 1 et 2 sont indépendants.

## 1. Démarrage à froid : étude

- [ ] 1.1 H-56 — Écrire `benchmarks/h56.mjs` : quatre états des volumes, relevés du design, limite d'attente de 900 s, projet Compose `heimdall-h56` supprimé à la fin. Parties : Banc de mesure. Fin : `heimdall_modeles`, `heimdall_cuda` et l'image de l'exploitant ne sont ni montés ni supprimés ; une mesure illisible vaut « indéterminé ». Preuve : `node --test "benchmarks/tests/*.test.mjs"`, avec un nom de volume de l'exploitant refusé et un nom du projet accepté
- [ ] 1.2 H-56 — Comparer les versions de Docker, de WSL et du pilote graphique que publient les relevés de H-29, H-44 et H-49. Fin : chaque version est citée avec son fichier, ou « Non déterminé ». Preuve : `docs/benchmarks/h56/rapport.md`
- [ ] 1.3 H-56 — **(manuelle, propriétaire)** Réserver le poste : passerelle de l'exploitant arrêtée, aucune compilation ni autre moteur sur le GPU, accord pour créer puis supprimer la pile `heimdall-h56`. Preuve : date et état du poste dans le rapport
- [ ] 1.4 H-56 — Jouer trois tours alternés des quatre états. Dépend de : 1.1, 1.3. Fin : chargement, échauffement et reste séparés ; état absent ou tour perdu publié indéterminé. Preuve : `docs/benchmarks/h56/demarrage.json`
- [ ] 1.5 H-56 — Rejouer l'état que 1.4 désigne avec une seule condition changée, prise dans le tableau des causes. Dépend de : 1.4. Fin : chaque cause est « retenue », « écartée » ou « indéterminée », avec sa mesure. Preuve : même rapport
- [ ] 1.6 H-56 — **(manuelle, propriétaire)** Choisir la suite d'après 1.5 : garder et documenter, ou ouvrir une correction. Preuve : réponse datée dans le rapport

## 2. Lectures avant une inférence

- [ ] 2.1 H-56 — Relever la série de référence avant toute modification, sur moteur réel. Parties : Banc de mesure. Fin : version d'Ollama, nombre de modèles installés et empreinte de la passerelle publiés. Preuve : `docs/benchmarks/h56/lectures-avant.json`
- [ ] 2.2 H-56 — Mesurer `/api/tags` selon le nombre de modèles, dans un dossier de modèles du banc et sans téléchargement. Dépend de : 2.1. Fin : au moins trois nombres relevés, ou « indéterminé ». Preuve : `docs/benchmarks/h56/rapport.md`
- [ ] 2.3 H-56 — Écrire les tests de MOT-09-S1 à S5 sur le faux moteur, puis grouper les lectures d'une génération, d'un résumé et d'un lot de vecteurs. Parties : Moteur et disponibilité, Résumé, Génération, Vecteurs. Fin : S1 échoue avec des lectures en série ; LOC-02, LOC-03, PID-02, PID-03 et VEC-03 passent sans modification de leurs assertions. Preuve : `mvn -f prototypes/quarkus-gateway/pom.xml verify`
- [ ] 2.4 H-56 — Garder la longueur de l'instruction sous le condensé relu. Dépend de : 2.3. Fin : MOT-09-S3 et S4 passent ; sans condensé lu, `/api/show` reste lu à chaque demande. Preuve : même commande, `GenerationReferenceTest` et `SummaryReferenceTest` inchangés
- [ ] 2.5 H-56 — Adapter le banc : comparer un groupe de lectures sans son ordre, et mesurer le temps écoulé au lieu de la somme. Parties : Banc de mesure. Dépend de : 2.4. Fin : une lecture en trop, en moins ou placée après l'inférence reste un écart. Preuve : `benchmarks/tests/lectures.test.mjs`
- [ ] 2.6 H-56 — Rejouer la série de 2.1 après la modification, même poste et mêmes modèles. Dépend de : 2.5. Fin : médianes avant et après publiées par opération ; un groupement sans gain est retiré, et MOT-09 avec lui. Preuve : `docs/benchmarks/h56/lectures-apres.json`
- [ ] 2.7 H-56 — Exécuter les mutations sur les paquets touchés. Dépend de : 2.4. Fin : aucun mutant survivant ne supprime un refus. Preuve : rapport PIT du profil `mutation`

## 3. Clôture

- [ ] 3.1 H-56 — Reporter chaque ligne de « Vues du changement » à sa destination. Fin : version et date de chaque en-tête arc42 touché incrémentées. Preuve : `verify --only=mermaid,links`
- [ ] 3.2 H-56 — Mettre à jour `docs/benchmarks/README.md`, `docs/project/TRACEABILITY.md`, `docs/project/STATUS.md`, `docs/etude/backlog.md` et, selon 1.6, `docs/etude/exploitation.md`. Preuve : `verify --only=traceability,links`
- [ ] 3.3 H-56 — Exécuter les tests du banc, `mvn verify` sous JDK 21 et `scripts/foundation/verify`. Fin : sortie 0

## Workflow follow-up

- Archiver après revue et décision du propriétaire.

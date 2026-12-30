# Tasks

## 1. Configuration

- [x] 1.1 H-55 — Refuser une attente maximale nulle ou négative (CFG-01). Parties : Assemblage et configuration. Fin : 0 et −1 ms arrêtent le démarrage, une nanoseconde passe. Preuve : `LifecycleTest`. Fait : les cas à 0 et à −1 ms échouent sans le contrôle et passent avec lui
- [x] 1.2 H-55 — Refuser un jeton hors de l'ASCII visible (JET-06). Parties : Identité et admission. Fin : JET-06-S1 à S4 passent ; le message ne porte que la clé et la règle. Preuve : `ClientPolicyTest`, `ClientSettingsTest`. Fait : bornes 0x20, 0x21, 0x7E et 0x7F, tabulation, fin de ligne, espace insécable, lettre accentuée, caractères de largeur nulle et émoji, au début, au milieu et à la fin du jeton ; ces cas échouent sans le contrôle
- [x] 1.3 H-55 — Vérifier que les jetons fictifs des tests, du banc, des recettes et des exemples restent admis. Parties : Identité et admission, Banc de mesure. Preuve : relecture des déclarations, `mvnw verify` et tests du banc. Fait : aucun jeton à remplacer ; ils sont écrits en lettres, chiffres et tirets, ou tirés en hexadécimal

## 2. Documentation

- [x] 2.1 H-55 — Écrire les deux règles et leur contrôle préalable dans `docs/etude/exploitation.md`. Fin : la commande dit si les caractères sont admis sans afficher un jeton. Preuve : commande jouée sur un fichier fictif, `verify --only=links,configuration`. Fait : une espace ou une tabulation, une lettre accentuée, une espace insécable ou idéographique au début ou à la fin, un saut de ligne final dans une variable et une valeur vide y donnent `False`, un jeton admis `True`, sous PowerShell 5.1 et 7 ; `verify` conforme
- [x] 2.2 H-55 — Reporter les vues dans `docs/architecture/arc42/05-vue-blocs.md` et `docs/architecture/arc42/08-concepts-transverses.md`, versions et dates incrémentées. Preuve : `verify --only=mermaid,links`. Fait : sections 5.2, 8.1 et 8.7, `verify` conforme

## 3. Clôture

- [x] 3.1 H-55 — Mettre à jour `docs/project/STATUS.md`, préalable du propriétaire compris, `docs/project/TRACEABILITY.md` et `docs/etude/backlog.md`. Preuve : `verify --only=traceability,links`. Fait : `verify` conforme
- [x] 3.2 H-55 — Exécuter `mvnw verify` avec un JDK 21, les tests du banc et `scripts/foundation/verify`. Fin : sortie 0. Fait : sortie 0 sur le poste, le 30 décembre 2026 ; 1 079 tests de la passerelle et 274 du banc, aucun sauté
- [x] 3.3 H-55 — Exécuter `mvnw verify -Pmutation`. Fin : la mutation qui supprime un refus ajouté est détruite par un test. Fait : sortie 0 sur le poste, le 30 décembre 2026 ; 1 104 mutants détruits sur 1 147, dont tous ceux de `ClientPolicy` et des contrôles de durée de `Lifecycle`

## Workflow follow-up

- Archiver après l'accord du propriétaire, donné le 30 décembre 2026 avec la livraison.

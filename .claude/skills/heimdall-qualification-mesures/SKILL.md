---
name: heimdall-qualification-mesures
description: Protocole de qualification et de mesure de HEIMDALL — profils Windows et Compose, recettes T01 à T10, banc M0 et M1, corpus synthétique, boucle locale, publication honnête (indéterminé, absent, simulé contre réel). À utiliser pour préparer, exécuter ou relire une qualification (H-10 et suivantes) ou une mesure du banc.
---

# Qualification et mesures

## Cadre

| Élément | Règle |
| --- | --- |
| Corpus | Synthétique (12 articles en français, 3 faits annotés chacun, deux consignes parasites). Aucun contenu métier |
| Moteur | Ollama local, `127.0.0.1`, cloud désactivé ; le banc démarre le sien sur un port dédié et n'arrête que ses processus |
| Réseau | Boucle locale seulement. Aucun appel payant, aucune destination hors boucle locale. Une sortie externe observée est une anomalie à publier |
| Données publiées | Statuts, compteurs, durées. Jamais texte utilisateur, résumé ni jeton |
| Preuve | Commande, versions (Ollama, modèle, JDK, Maven, Node), horodatage, empreintes, profil |

## Recettes

T01 à T10 sont définies dans `docs/etude/validation.md` ; M1 exige T01–T06 et T10, M2 ajoute T07–T08, M3 T09. Une absence de preuve ne vaut pas réussite.

## Commandes

| Besoin | Commande |
| --- | --- |
| Construire le prototype | `mvn -f prototypes/quarkus-gateway/pom.xml package` (JDK 21) |
| Qualifier un profil | `node benchmarks/h10.mjs windows` puis `node benchmarks/h10.mjs compose` (Docker, images déjà présentes, rien n'est téléchargé) |
| Mesurer la passerelle (M1) | `node benchmarks/m1.mjs` |
| Banc M0 | `./benchmarks/run.ps1 <étape>` ou `benchmarks/run.sh <étape>` (étapes dans `docs/benchmarks/README.md`) ; `preparer` télécharge : ne pas le lancer sans accord |
| Tester le banc | `node --test "benchmarks/tests/*.test.mjs"` |

## Publier

1. **Rapport par profil** dans `docs/benchmarks/` (et JSON de statuts) ; la synthèse renvoie vers eux.
2. **Statuts** : réussi, échoué, partiel, indéterminé. Un prérequis absent (JDK 21, Docker, modèle) donne « indéterminé ».
3. **Absent n'est pas zéro** : une colonne que le candidat ne restitue pas reste vide.
4. **Simulé et réel séparés** ; échecs et délais dépassés à part ; un p95 ne se déduit pas de quelques démarrages à froid ; `sorties_externes` est un échantillonnage, « zéro » n'exclut pas une connexion brève.
5. **Décision** : un résultat qui ferait trancher un ADR (par exemple DATA-001) est signalé au propriétaire, avec la preuve ; l'ADR reste `Proposé`.
6. **État** : `STATUS.md` ne reprend que des conclusions liées à leur rapport.

## Avant de lancer

Vérifier qu'aucune autre session ne mène la même qualification (H-10 écrit dans `docs/benchmarks/m1/`) ; mémoire libre suffisante (le banc s'arrête sous 2 Gio) ; port dédié libre ; arrêt par Ctrl+C ou `benchmarks/work/ARRET`.

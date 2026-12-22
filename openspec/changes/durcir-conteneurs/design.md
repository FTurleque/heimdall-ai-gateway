# Design

## Context

Besoin et preuves : `proposal.md`. La recette `node benchmarks/h10.mjs compose` transmet aujourd'hui les jetons par l'environnement de `docker compose`. Les trois images du profil sont présentes sur le poste avec leur empreinte ; aucun téléchargement n'est nécessaire pour la relever.

## Goals / Non-Goals

**Goals:** même commit, mêmes images ; aucun jeton dans `docker inspect`.

**Non-Goals:** publier une image ou changer de moteur de conteneurs.

## Composants et contrats

| Élément | Changement |
| --- | --- |
| `Dockerfile` | Base JRE 21 par empreinte, `HEALTHCHECK` sur `/health/live` |
| `compose.yaml` | Images par empreinte, secret `clients`, limites sur chaque service |
| `.env.example` | Chemin du fichier de clients, sans jeton |
| `verify` | Contrôle des empreintes d'images (DPL-02) |
| `dependabot.yml` | Écosystèmes du Dockerfile et du Compose, Ollama ignoré |

## Flux et états

Non applicable : l'ordre de démarrage du profil ne change pas.

## Decisions

- **D1 — Fichier secret Compose lu par `quarkus.config.locations`.** Le fichier contient les propriétés `heimdall.clients.*` ; seul son chemin figure dans l'environnement. Écarté : accepter le risque documenté, puisque la correction ne demande aucun code Java. Écarté : un gestionnaire de secrets, disproportionné en boucle locale.
- **D2 — Le client de sonde perd sa valeur de repli.** Il se déclare dans le même fichier ou n'existe pas.
- **D3 — Supprimer `HEIMDALL_OLLAMA_VERSION`.** Une étiquette variable contredit une empreinte fixe, et seul `compose.yaml` lit cette variable. Changer de version passe par un commit et une qualification.
- **D4 — Dependabot surveille Temurin et Node, pas Ollama.** Une montée automatique du moteur contredirait la qualification manuelle de DATA-001 (proposé).
- **D5 — JRE, sans `jlink`.** Une image taillée sur mesure ajoute une étape de build sans besoin mesuré.
- **D6 — `ollama` et `chargement-poids` restent root**, avec la raison en commentaire : droits des volumes créés par l'image du moteur. Ils gardent `cap_drop: [ALL]` et `no-new-privileges`. **Hypothèse à valider** : un utilisateur non root ne peut pas écrire le volume ; preuve nécessaire, un essai.
- **D7 — « Tous droits réservés »** : fichier `LICENSE`, `"license": "UNLICENSED"` dans les `package.json` du dépôt et `<licenses>` dans `pom.xml`. Les dépendances gardent leurs licences.

## Sécurité et confidentialité

Le fichier des clients vit hors du dépôt, avec des droits de lecture limités à l'exploitant. La recette écrit le sien, avec des jetons fictifs, dans `benchmarks/work/`, puis le supprime.

## Concurrence et admission

Non applicable : l'admission ne change pas.

## Observabilité

La sonde de l'image et celle du Compose interrogent la même route.

## Vérification

| Exigence | Preuve |
| --- | --- |
| DPL-01 | Recette Compose : jeton cherché dans `docker inspect`, démarrage sans fichier |
| DPL-02 | Contrôle `verify` et son test négatif |
| DPL-03 | Recette Compose : limites relevées sur chaque conteneur, T01 réussi |

La recette H-10 Compose est rejouée en entier : l'image de base change. Sans Docker ou sans GPU, le résultat est indéterminé.

## Migration Plan

L'exploitant crée le fichier des clients, le déclare dans `.env`, puis reconstruit. Retour : reprendre le commit précédent et ses variables. Retour au fournisseur direct : arrêter la passerelle et rétablir le fournisseur Ollama d'ARGOS (T10).

## Risks / Trade-offs

- [L'image JRE ne contient pas `curl`, dont dépend la sonde] → **Hypothèse à valider** par un essai sur l'image ; sinon, sonde écrite en Java.
- [Limite de mémoire trop basse pour le moteur] → mesurer avant de fixer.
- [Dependabot lit mal le Compose] → **Hypothèse à valider** à la première exécution planifiée.

## Open Questions

- [Question] Limites de mémoire et de processus d'Ollama : valeurs à tirer d'une mesure du profil, consignée dans `docs/benchmarks/`.

# Design

## Context

Besoin et preuves : `proposal.md`. La recette `node benchmarks/h10.mjs compose` ne télécharge rien (`--pull never`) : les images doivent être présentes avant son lancement. Les noms de jobs exigés sur `main` ne changent pas.

## Goals / Non-Goals

**Goals:** une qualification qui décrit les images de `main` ; une image qui ne démarre pas fait échouer la PR.

**Non-Goals:** qualifier un autre moteur ou un hôte Linux.

## Composants et contrats

| Fichier | Changement |
| --- | --- |
| `benchmarks/h10.mjs` | Dossier de relevé `h29` accepté |
| `docs/benchmarks/h29/` | Relevé et rapport de la recette |
| `.github/workflows/controles.yml` | Étapes du job « Prototype » : construire l'image et attendre l'état sain |
| `.github/dependabot.yml` | Version majeure de Node ignorée pour le Compose |
| `scripts/foundation/verify.mjs` | Contrôle des fins de ligne enregistrées |

## Flux et états

Non applicable : la recette garde son enchaînement.

## Decisions

- **D1 — Étapes dans le job « Prototype ».** Il produit déjà l'application que l'image copie, et la règle de `main` l'exige. Écarté : un nouveau job, qui demanderait de modifier cette règle.
- **D2 — La CI vérifie la vivacité, pas l'inférence.** `HEALTHCHECK` interroge `/health/live`, qui ne dépend pas du moteur.
- **D3 — Ignorer les versions majeures de Node**, comme celles de Java : l'image sert la copie des poids et le simulateur, sans besoin de la dernière version.
- **D4 — Lire `git ls-files --eol`** : tout fichier texte enregistré en CRLF ou mixte est refusé, y compris ceux que Git extrait en CRLF.

## Sécurité et confidentialité

Les images se désignent par empreinte. L'étape de CI ne lit aucun secret et ne publie aucune image. La recette emploie des jetons fictifs, supprimés à la fin.

## Concurrence et admission

Non applicable.

## Observabilité

Quand l'image n'est pas saine, l'étape affiche les journaux du conteneur, sans contenu métier.

## Vérification

| Constat | Preuve |
| --- | --- |
| AUD-DEP-10 | Relevé de la recette, comparé à celui de H-23 ; étapes d'image exécutées sur le poste, puis exigées par le job « Prototype » de la PR |
| AUD-DEP-11 | Test négatif avec un fichier enregistré en CRLF |

Un contrôle de la recette qui ne s'exécute pas est publié indéterminé.

## Migration Plan

Une PR. Retour : annuler les commits. Si la recette recule, revenir aux images qualifiées par H-23 et le consigner. Aucun client n'est concerné : le retour au fournisseur direct est sans objet.

## Risks / Trade-offs

- [Docker Hub limite les téléchargements anonymes en CI] → une image de base par exécution ; un refus fait échouer le job, à relancer.
- [D'autres conteneurs du poste occupent le GPU] → durées indicatives, statuts seuls comparés.

## Open Questions

Aucune.

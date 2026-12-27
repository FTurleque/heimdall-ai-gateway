# Design

**Profil** : complet

## Context

[Existant vérifié] `.github/workflows/controles.yml` construit le service et l'image à chaque pull request ; le job « Prototype » attend que l'image soit saine. Sept contrôles sont obligatoires sur `main`. Aucun workflow ne réagit à une étiquette.

Exigences : `openspec/changes/publication-artefacts/specs/gateway-release/spec.md`.

## Goals / Non-Goals

**Goals:**

- un binaire qu'une application peut désigner par son empreinte ;
- aucune publication depuis un commit dont les contrôles n'ont pas réussi.

**Non-Goals:**

- promettre une compatibilité entre versions : le contrat est encore en `0.x`.

## Composants et contrats

| Bloc | Emplacement | Responsabilité | Change |
| --- | --- | --- | --- |
| Règles de publication | `scripts/publication/` | Compare l'étiquette, les versions et les contrôles du commit ; rend un refus motivé | Nouveau |
| Workflow de publication | `.github/workflows/publication.yml` | Appelle les règles, construit, attend l'image saine, publie les artefacts et leurs empreintes | Nouveau |

## Vues du changement

| Vue | Type | Question traitée | Parties | Exigences | Destination durable |
| --- | --- | --- | --- | --- | --- |
| Composants | C4 | Non applicable : aucun bloc de la passerelle ne change ; le workflow est le seul ajout, décrit par la vue d'activité | — | — | — |
| Séquence | UML | Non applicable : le changement porte sur un workflow ; la vue d'activité de sa décision la remplace, selon la règle du projet | — | — | — |
| Classes | UML | Non applicable : aucune classe ne change | — | — | — |
| États | UML | Non applicable : une version publiée n'a pas d'état ; elle existe ou non | — | — | — |
| Activité | flowchart, adaptation UML | Une étiquette peut-elle être publiée ? | Contrôles et CI | REL-02 | `docs/developer/controles.md` |
| Paquets | flowchart, adaptation UML | Non applicable : aucune dépendance entre paquets ne change | — | — | — |
| Cas d'utilisation | flowchart, adaptation UML | Non applicable : aucun acteur ni aucune opération de la passerelle ne s'ajoute | — | — | — |
| Déploiement | C4 | Non applicable : aucun processus, port ni conteneur exécuté ne change ; l'image publiée est celle du `Dockerfile` existant | — | — | — |
| Contexte | C4 | Non applicable : aucun système externe n'est joint par la passerelle | — | — | — |
| Stockage | entité-relation | Non applicable : aucun stockage | — | — | — |

### Une étiquette peut-elle être publiée ?

**Type** : `flowchart`, adaptation du diagramme d'activité UML · **Portée** : cible · **Exigences** : REL-02

```mermaid
flowchart TD
    debut(["Étiquette de version poussée"]) --> egale{"Étiquette égale à la version du contrat ?"}
    egale -->|Non| refus(["Échec, rien n'est publié"])
    egale -->|Oui| pom{"Version du pom.xml égale à celle du contrat ?"}
    pom -->|Non| refus
    pom -->|Oui| verts{"Contrôles obligatoires réussis sur ce commit ?"}
    verts -->|Non ou non exécutés| refus
    verts -->|Oui| construire["Construire le jar et l'image"]
    construire --> saine{"Image saine ?"}
    saine -->|Non| refus
    saine -->|Oui| publier(["Publier jar, image et empreintes SHA-256"])
```

Un contrôle non exécuté vaut refus : une donnée absente ne vaut pas réussite.

## Decisions

- **D1 — Étiquette conforme à la version du contrat.** La règle de version vient de `publication-versionnee` ; le workflow la vérifie avant toute construction.
- **D3 — Règles dans un script, pas dans le YAML.** REL-02-S2 et REL-02-S3 se prouvent alors sans étiquette ni réseau, sur des réponses synthétiques de l'API. Écarté : des conditions écrites dans le workflow, invérifiables avant la première étiquette.
- **D4 — « Dépendances » lu sur la pull request.** Ce contrôle ne s'exécute pas sur un push de `main` : son résultat vient de la dernière tête de la pull request fusionnée qui a produit le commit. Les six autres se lisent sur le commit étiqueté. Aucune pull request trouvée vaut refus.
- **D5 — Deux jobs, deux droits.** La vérification et la construction n'ont que la lecture ; seul le job qui publie écrit une version et un paquet.
- **D2 — Empreintes publiées avec les artefacts.** Une application désigne une version par son empreinte, pas par un nom qui peut être déplacé.

## Sécurité et confidentialité

Le workflow n'utilise que le jeton du dépôt, avec les droits d'écrire une version et un paquet, déclarés au plus juste. Un artefact publié depuis un dépôt public est téléchargeable par des tiers.

## Concurrence et admission

Sans objet : aucun comportement du service ne change.

## Observabilité

Le workflow écrit la version, le commit et les empreintes dans son résumé. Rien d'autre.

## Vérification

| Exigence | Preuve |
| --- | --- |
| REL-02-S2, REL-02-S3 | Tests du script sur des réponses synthétiques : étiquette fausse, version différente, contrôle échoué, ignoré, absent ou illisible, commit hors de `main` |
| REL-02-S1 | Acceptation d'un cas conforme par le script ; la publication réelle est indéterminée avant la première étiquette du propriétaire |

## Migration Plan

Activation : pousser la première étiquette. Retour : supprimer le workflow ; le Compose construit l'image sur le poste. Retour au fournisseur direct : sans objet, aucune route ne change.

## Risks / Trade-offs

- [Version publiée par erreur] → un numéro ne se réutilise pas ; seul le propriétaire pousse une étiquette.
- [Artefact repris par un tiers] → la licence réserve les droits, sans empêcher le téléchargement.

## Open Questions

- Aucune. La visibilité relève d'ARCH-014 (accepté).

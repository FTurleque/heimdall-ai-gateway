---
id: ARCH-014
title: Publication des artefacts d'une version
domain: architecture
rules: false
---

# Publication des artefacts d'une version

## Context

[ARCH-012](ARCH-012-version-et-client-de-reference.md) donne une version unique au contrat, au service et au client, et interdit de pousser une étiquette avant H-42. Aucun binaire n'est publié : chaque poste construit le sien, et une application ne peut pas désigner celui qu'elle a qualifié.

Le dépôt est public et sa licence réserve tous les droits. Un artefact publié depuis ce dépôt est téléchargeable par des tiers. L'image contient aussi un JRE, un système de base et des bibliothèques sous leurs propres licences.

Une construction de l'image sur deux postes ne garantit pas la même empreinte : publier la seule empreinte ne permet pas de la vérifier.

### Critères de décision

- Désigner un binaire par son empreinte.
- Ne rien publier depuis un commit dont un contrôle manque.
- Garder au propriétaire le geste qui publie.

### Alternatives

Analyse du 27 décembre 2026.

- **Artefacts privés** — aucun téléchargement par des tiers, mais un jeton de lecture à gérer sur chaque poste, pour un code déjà lisible.
- **Empreintes seules** — aucun binaire diffusé, mais une image reconstruite n'a pas l'empreinte publiée.
- **Aucune publication** — rien à maintenir, mais aucune application ne désigne le binaire qualifié.

## Decision

**Statut : Accepté (2026-12-27).** Décideur : propriétaire du projet.

Ouvrir H-42 (`publication-artefacts`) et publier publiquement les artefacts d'une version.

- **Déclencheur** : une étiquette `v<version du contrat>`, poussée par le propriétaire, et rien d'autre. Un assistant ne pousse aucune étiquette.
- **Contenu** : une version GitHub avec l'archive de l'application, le jar du client, leurs empreintes SHA-256 et le relevé des licences ; une image sur `ghcr.io`, désignée par son empreinte.
- **Conditions** : l'étiquette égale la version du contrat, le commit appartient à `main` et chaque contrôle obligatoire a réussi. « Dépendances » ne s'exécute que sur une pull request : son résultat se lit sur celle qui a produit le commit. Un contrôle absent, ignoré ou illisible vaut refus.
- **Droits** : le jeton du dépôt seul, avec l'écriture limitée au job qui publie.
- **Licence** : la publication n'accorde aucun droit nouveau. La licence du dépôt accompagne les artefacts.

Périmètre : le workflow de publication et sa vérification. Hors périmètre : la compatibilité entre versions, la signature des artefacts et un dépôt Maven.

## Do's and Don'ts

### Do

- Désigner l'image par son empreinte dans un déploiement.
- Relever les licences des bibliothèques embarquées avant la première étiquette.

### Don't

- Réutiliser un numéro publié.
- Publier à la main un artefact construit sur un poste.

## Consequences

### Positive

- Une application nomme et vérifie le binaire qu'elle a qualifié.
- Une étiquette posée par erreur sur un commit non contrôlé ne publie rien.

### Negative

- Un binaire téléchargé par un tiers ne se reprend pas.
- La diffusion de l'image impose de respecter les licences de ses composants.

### Neutral

- Le Compose construit toujours l'image sur le poste par défaut.

### Risks

- **Workflow non prouvé avant la première étiquette** — ses règles se testent en local ; la publication réelle reste indéterminée jusque-là.
- **Réévaluation** : le dépôt devient privé, ou un tiers demande une garantie de compatibilité.

### Réversibilité

Retirer le workflow arrête les publications. Les versions déjà publiées peuvent être supprimées, sans effet sur les copies téléchargées.

## Compliance and Enforcement

### Automated Enforcement

- Aucun à ce jour. H-42 livre les tests des règles de refus, exécutés par la CI.

### Manual Enforcement

- Vérifier en revue les droits du workflow et l'épinglage de ses actions.
- Preuve de réussite : REL-02-S2 et REL-02-S3 par test ; REL-02-S1 à la première étiquette du propriétaire.

## References

- Changement OpenSpec : `publication-artefacts` (H-42)
- Vues arc42 : [§7 Vue de déploiement](../arc42/07-vue-deploiement.md) · [§8 Concepts transverses](../arc42/08-concepts-transverses.md)
- Décisions liées : [ARCH-010](ARCH-010-exploitation-de-la-passerelle-partagee.md) · [ARCH-012](ARCH-012-version-et-client-de-reference.md) · [SEC-001](SEC-001-traitement-local-et-acces-distant.md)
- Remplace : — · Remplacé par : —

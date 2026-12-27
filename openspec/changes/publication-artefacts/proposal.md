# Proposal

## Why

[Existant vérifié] Le Compose construit l'image sur le poste et l'étiquette `local` par défaut (`HEIMDALL_VERSION`, `docs/etude/exploitation.md`). La CI construit l'image à chaque pull request et ne la conserve pas. Le dépôt n'a aucune étiquette Git : une application ne peut pas désigner le binaire qu'elle a qualifié.

[Existant vérifié] Le dépôt est consultable publiquement, et sa licence réserve tous les droits (`LICENSE`). Une version GitHub ou une image publiée depuis ce dépôt serait donc téléchargeable par des tiers.

[Proposition] ARCH-014 (proposé) ouvre ce changement et rend les artefacts publics.

## What Changes

- Publier, pour chaque étiquette de version, le jar et l'image avec leurs empreintes, depuis un commit dont les contrôles obligatoires sont verts.
- Vérifier l'étiquette et les contrôles par un script testé, que le workflow appelle.
- Aucun comportement du service ne change.
- Rien n'est publié tant que le propriétaire ne pousse pas une étiquette.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `gateway-release` : REL-02 s'ajoute aux exigences livrées par `publication-versionnee` (H-38)

## Hors périmètre

- La version unique, le client de référence et le moteur simulé : `publication-versionnee` (H-38).
- La compatibilité ascendante entre versions majeures du contrat.

## Impact

- **Type et jalon** : outillage, M2
- **Parties touchées** : Contrôles et CI, Déploiement
- **Application et opérations** : toute application qui installe la passerelle ; les trois opérations existantes, sans écart entre elles
- **Effets coûteux à inverser** : un numéro de version publié ne se réutilise pas ; un binaire téléchargé par un tiers ne se reprend pas
- **Contrats et clients** : `docs/api/heimdall.yaml` inchangé
- **ADR** : ARCH-014 (proposé) fixe la visibilité et le contenu ; ARCH-012 (accepté) fixe la règle de version dont ce changement dépend
- **Dépendances et licences** : aucune dans le service ; les licences des bibliothèques embarquées dans une image publiée sont à relever
- **Tâches du backlog** : H-42. Dépend de H-38
- **Documentation durable** : `docs/developer/controles.md`, `docs/etude/exploitation.md`

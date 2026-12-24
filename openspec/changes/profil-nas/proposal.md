# Proposal

## Why

Un NAS Synology DS1522+ pourrait garder le service disponible quand le PC est éteint. Rien ne prouve qu'il en a la capacité : aucune mesure n'existe, et ses autres services ne doivent pas en souffrir.

[Décision] ARCH-003 (accepté) n'ouvre pas ce changement ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Mesurer la passerelle seule sur le NAS, avec un moteur simulé.
- Mesurer une inférence locale avec un petit modèle, sous mémoire bornée.
- Décider de garder ou d'abandonner ce profil.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Ce changement mesure et conclut ; un profil retenu ferait l'objet d'un autre changement.

### Modified Capabilities

Aucune. `gateway-deployment` (DPL-01 à DPL-03) s'applique à l'essai sans changer.

## Hors périmètre

- Exposition du moteur ou de la passerelle sur Internet.
- Déploiement permanent.
- Qualification du PC, portée par H-10.

## Impact

- **Type et jalon** : étude de déploiement, M2
- **Parties touchées** : Banc de mesure, Déploiement (essai seulement)
- **Application et opérations** : ARGOS ; résumés
- **Effets coûteux à inverser** : aucun : tout ce que l'essai installe est retiré
- **Contrats et clients** : aucun
- **ADR** : un nouvel ADR, accepté par le propriétaire, doit ouvrir ce travail ; un déploiement retenu demanderait son propre ADR
- **Dépendances et licences** : image Docker de l'architecture du NAS
- **Tâches du backlog** : H-15. H-10, dont il dépend, est terminé
- **Documentation durable** : `docs/etude/exploitation.md`

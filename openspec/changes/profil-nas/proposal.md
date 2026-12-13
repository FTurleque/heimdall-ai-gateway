# Proposal

## Why

Un NAS Synology DS1522+ pourrait garder le service disponible quand le PC est éteint. Rien ne prouve qu'il en a la capacité : aucune mesure n'existe, et ses autres services ne doivent pas en souffrir.

[Décision] ARCH-001 (accepté) garde Ollama direct. Ce changement cadre le travail ; il ne se lance qu'après un nouvel ADR accepté.

## What Changes

- Mesurer la passerelle seule sur le NAS, avec un moteur simulé.
- Mesurer une inférence locale avec un petit modèle, sous mémoire bornée.
- Décider de garder ou d'abandonner ce profil.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Ce changement mesure et conclut ; un profil retenu ferait l'objet d'un autre changement.

### Modified Capabilities

Aucune : `openspec/specs/` ne contient que le banc de mesure (`gateway-evaluation`).

## Hors périmètre

- Exposition du moteur ou de la passerelle sur Internet.
- Déploiement permanent.
- Qualification du PC, portée par H-10.

## Impact

- **Contrats et clients** : aucun
- **ADR** : ARCH-001 (accepté) à remplacer ; un déploiement retenu demanderait son propre ADR
- **Dépendances et licences** : image Docker de l'architecture du NAS
- **Tâches du backlog** : H-15. Dépend de H-10, portée par `resume-local`
- **Documentation durable** : `docs/etude/exploitation.md`

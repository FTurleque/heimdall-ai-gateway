# Proposal

## Why

[Existant vérifié au départ du change] Le service s'appelle `quarkus-gateway-prototype` en version `0.0.0-SNAPSHOT` (`prototypes/quarkus-gateway/pom.xml`), alors que son contrat porte la version `0.9.0` (`docs/api/heimdall.yaml`). Le dépôt n'a aucune étiquette Git. Une application qui s'y branche ne peut désigner ni la version du contrat qu'elle a qualifiée, ni le binaire qui la sert.

[Existant vérifié] Le Compose construit l'image sur le poste et l'étiquette `local` par défaut (`HEIMDALL_VERSION`, `docs/etude/exploitation.md`). La CI construit l'image à chaque pull request et ne la conserve pas.

[Existant vérifié] Chaque application écrit son adaptateur à partir de `docs/etude/integration.md` : jeton, délai supérieur à 30 s, aucune répétition, traitement des deux 429, comparaison de `signature.id`, fin d'un flux par son événement final. ARGOS a écrit le sien (PR 324 d'ARGOS) et doit l'étendre à la génération (MOT-03) ; MINOS et JARVIS doivent écrire le leur (H-13, H-14), et les applications suivantes devront réécrire les mêmes règles.

Le propriétaire veut réutiliser la passerelle dans ses prochaines applications : il leur faut une version à désigner et un client qui porte ces règles.

[Décision] ARCH-010 (accepté) ouvre ce changement ; ARCH-012 (accepté) fixe la règle de version et le module du client.

## What Changes

- Donner au service la version de son contrat, la même au client, et faire échouer le contrôle quand l'une diffère.
- Fournir un client Java de référence, tiré du contrat, que les applications peuvent reprendre.
- Documenter le moteur simulé du banc comme outil d'essai pour les applications.
- Aucun comportement du service ne change.

## Capabilities

### New Capabilities

- `gateway-release` : désigner et consommer une version de la passerelle — préfixe d'exigence `REL`

### Modified Capabilities

Aucune.

## Hors périmètre

- Le déplacement du code hors de `prototypes/` : il casserait les chemins de la documentation et des contrôles ; à décider à part.
- La publication du jar, de l'image et de leurs empreintes, et la première étiquette : `publication-artefacts` (H-42).
- Les droits accordés aux tiers sur le client : le dépôt est consultable publiquement, tous droits réservés (`LICENSE`).
- Des clients dans d'autres langages que Java : les applications connues sont en Java.
- La compatibilité ascendante entre versions majeures du contrat.

## Impact

- **Type et jalon** : outillage, M2
- **Parties touchées** : Contrôles et CI, Banc de mesure ; une partie nouvelle, « Client de référence », à ajouter à la carte des parties d'`openspec/config.yaml`
- **Application et opérations** : MINOS et JARVIS pour H-13 et H-14, puis les applications à venir ; les opérations existantes du contrat, sans écart entre elles
- **Effets coûteux à inverser** : un second module Maven
- **Contrats et clients** : `docs/api/heimdall.yaml` inchangé dans son contenu ; sa version devient la version du service
- **ADR** : ARCH-012 (accepté) fixe la règle de version et place le client hors du découpage d'ARCH-007 (accepté)
- **Dépendances et licences** : aucune dans le service. Le client n'utilise que le JDK et Jackson, dans la version que le service reçoit du BOM de Quarkus ; ses tests ajoutent la lecture de YAML par Jackson
- **Tâches du backlog** : H-38. Sert H-13, H-14 et H-33
- **Documentation durable** : `docs/developer/controles.md`, `docs/developer/versions.md`, `docs/etude/integration.md`

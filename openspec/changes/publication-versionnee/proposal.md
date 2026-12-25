# Proposal

## Why

[Existant vérifié] Le service s'appelle `quarkus-gateway-prototype` en version `0.0.0-SNAPSHOT` (`prototypes/quarkus-gateway/pom.xml`), alors que son contrat porte la version `0.5.0` (`docs/api/heimdall.yaml`). Le dépôt n'a aucune étiquette Git. Une application qui s'y branche ne peut désigner ni la version du contrat qu'elle a qualifiée, ni le binaire qui la sert.

[Existant vérifié] Le Compose construit l'image sur le poste et l'étiquette `local` par défaut (`HEIMDALL_VERSION`, `docs/etude/exploitation.md`). La CI construit l'image à chaque pull request et ne la conserve pas.

[Existant vérifié] Chaque application écrit son adaptateur à partir de `docs/etude/integration.md` : jeton, délai supérieur à 30 s, aucune répétition, traitement des deux 429, comparaison de `signature.id`. ARGOS a écrit le sien (PR 324 d'ARGOS) et doit l'étendre à la génération (MOT-03) ; MINOS et JARVIS doivent écrire le leur (H-13, H-14), et les applications suivantes devront réécrire les mêmes règles.

Le propriétaire veut réutiliser la passerelle dans ses prochaines applications : il leur faut une version à désigner et un client qui porte ces règles.

[Décision] ARCH-009 (accepté) ouvre H-13, H-14, H-32, H-33 et H-34 ; il n'ouvre pas ce changement, qui attend un ADR accepté.

## What Changes

- Donner au service la version de son contrat, et faire échouer le contrôle quand elles diffèrent.
- Publier, pour chaque étiquette de version, le jar et l'image avec leurs empreintes, depuis un commit dont les contrôles obligatoires sont verts.
- Fournir un client Java de référence, tiré du contrat, que les applications peuvent reprendre.
- Publier le moteur simulé du banc comme outil d'essai pour les applications.
- Aucun comportement du service ne change.

## Capabilities

### New Capabilities

- `gateway-release` : désigner, publier et consommer une version de la passerelle — préfixe d'exigence `REL`

### Modified Capabilities

Aucune : `gateway-deployment` (DPL-01 à DPL-03) garde ses règles ; l'image publiée les respecte déjà, puisqu'elle sort du même `Dockerfile`.

## Hors périmètre

- Le déplacement du code hors de `prototypes/` : il casserait les chemins de la documentation et des contrôles ; à décider à part.
- Un dépôt public d'artefacts : le dépôt reste privé, tous droits réservés (`LICENSE`).
- Des clients dans d'autres langages que Java : les applications connues sont en Java.
- La compatibilité ascendante entre versions majeures du contrat.

## Impact

- **Type et jalon** : outillage, M2
- **Parties touchées** : Contrôles et CI, Déploiement, Banc de mesure ; une partie nouvelle, « Client de référence », à ajouter à la carte des parties d'`openspec/config.yaml`
- **Application et opérations** : MINOS et JARVIS pour H-13 et H-14, puis les applications à venir ; les trois opérations existantes, sans écart entre elles
- **Effets coûteux à inverser** : un numéro de version publié ne se réutilise pas ; un second module Maven
- **Contrats et clients** : `docs/api/heimdall.yaml` inchangé dans son contenu ; sa version devient la version du service
- **ADR** : ARCH-007 (accepté) fixe « un module Maven et cinq paquets » : un client dans un second module exige de le réévaluer, par un ADR proposé. La règle de version est une décision structurante, à porter par le même ADR ou un second
- **Dépendances et licences** : aucune dans le service. Le client n'utilise que le JDK et Jackson, déjà déclaré ; à confirmer par le design
- **Tâches du backlog** : H-38. Sert H-13, H-14 et H-33
- **Documentation durable** : `docs/developer/controles.md`, `docs/developer/versions.md`, `docs/etude/exploitation.md`, `docs/etude/integration.md`

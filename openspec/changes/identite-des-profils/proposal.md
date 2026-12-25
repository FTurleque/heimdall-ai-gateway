# Proposal

## Why

[Existant vérifié] Un profil de Watchtower peut être appelé par deux chemins : le résumé, par `heimdall.engine.profile-manifest`, et un usage de génération, par `heimdall.clients.<alias>.generation.<usage>.profile-manifest` (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/rest/GatewayFactory.java`). Dans les deux cas `ManifestReader` lit huit champs, ceux qu'ARCH-006 (accepté) énumère.

[Existant vérifié] Aucun de ces champs ne dit si le profil est publiable ni quel runtime a été qualifié. `ManifestReader` ne lit ni `status`, ni `runtime.digest_prefix`, ni `runtime.minimum_version`. Un profil au statut `design` est servi comme un autre, et un runtime reconstruit sous le même nom l'est aussi : `OllamaAdapter` ne lit dans `/api/show` que la présence d'une instruction.

[Existant vérifié] Brainiac `0.1.0` est au statut `design` et Alfred `0.1.1` au statut `experimental` (`manifests/` du dépôt `FTurleque/jarvis-watchtower`). `GenerationRoute.of` ne garde du profil que son modèle, sa stratégie et ses bornes : ni son identifiant ni sa version n'atteignent le journal d'une génération.

[Existant vérifié] Watchtower propose un schéma du contrat et un jeu de 36 cas, dont 30 valent pour tout consommateur (`manifests/contract/cases.json`, branche `integration/contrat-manifestes`, décision 0011 de Watchtower, au statut proposé). La passerelle teste sa lecture sur des extraits recopiés (`prototypes/quarkus-gateway/src/test/resources/profiles/`).

`moteur-unique` (H-33) installe chaque profil une fois pour plusieurs applications (MOT-06) : une erreur sur le runtime toucherait alors ARGOS et JARVIS ensemble.

[Décision] ARCH-009 (accepté) ouvre H-13, H-14, H-32, H-33 et H-34 ; il n'ouvre pas ce changement, qui attend un ADR accepté.

## What Changes

- Lire dans le manifeste le statut, le condensé déclaré du runtime et la version minimale du moteur.
- Refuser au démarrage une route vers un profil dont le statut n'est pas admis par le serveur.
- Comparer le condensé du runtime et la version du moteur à ceux du manifeste, et rendre la route indisponible tant qu'ils diffèrent.
- Exécuter dans les tests le jeu de contrat publié par Watchtower.
- Nommer le profil et sa version dans le journal d'une demande et dans un en-tête de la réponse.
- Les routes vers un modèle de base ne changent pas.

## Capabilities

### New Capabilities

- `profile-identity` : n'appeler qu'un profil admis, dont le runtime est celui que Watchtower a qualifié — préfixe d'exigence `PID`

### Modified Capabilities

Aucune : `prompt-strategy` (PRS-01 à PRS-07) garde ses règles de lecture, et `local-generation` (GNR-03 à GNR-05) ses règles de route. GNR-04-S3 décrit un modèle absent du moteur ; `profile-identity` décrit un modèle présent mais différent.

## Hors périmètre

- Un catalogue chargé en entier : chaque route nomme son manifeste, ce qui suffit aux trois applications.
- Un profil choisi par la demande, interdit par ARCH-002 et ARCH-009 (acceptés).
- Les vecteurs : `vecteurs-par-profil`.
- Le repli d'un profil vers un autre : aucun repli.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Profils et instruction, Moteur et disponibilité, Assemblage et configuration, Réception HTTP (en-tête de réponse)
- **Application et opérations** : JARVIS, par une route `EMBEDDED` vers Alfred ; ARGOS, si un de ses usages nomme un profil. `POST /v1/summaries` et `POST /v1/generations`, sans écart entre elles. Les vecteurs n'ont pas de manifeste aujourd'hui
- **Effets coûteux à inverser** : un en-tête ajouté au contrat HTTP ; une clé de configuration ajoutée
- **Contrats et clients** : `docs/api/heimdall.yaml` gagne l'en-tête `Heimdall-Profile` ; un client qui l'ignore n'est pas touché
- **ADR** : ARCH-006 (accepté) fixe « Champs lus, et eux seuls » : en lire trois de plus demande un ADR qui l'étend, au statut proposé. ARCH-005 et ARCH-009 (acceptés) sont respectés
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-35. Dépend de H-20 et H-32 (livrés) ; sert H-33
- **Documentation durable** : `docs/architecture/diagrams/prompt-strategy.md`, `docs/architecture/arc42/08-concepts-transverses.md`, `docs/etude/exploitation.md`

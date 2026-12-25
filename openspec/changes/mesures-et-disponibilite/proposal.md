# Proposal

## Why

[Existant vérifié] La passerelle n'expose aucune mesure. Une demande laisse une ligne de journal et un en-tête `Server-Timing` (`prototypes/quarkus-gateway/src/main/java/io/heimdall/gateway/rest/SummaryResource.java`) ; rien ne les additionne. La case M2 de `docs/ROADMAP.md`, « Mesurer délais, erreurs et consommation sans enregistrer le contenu des requêtes », est ouverte et aucune tâche du backlog ne la porte.

[Existant vérifié] `/health/ready` ne porte que sur le modèle des résumés. Le modèle des vecteurs et celui d'un usage de génération se chargent à leur première demande, qui peut finir en 504 (R-15, R-16), et le modèle des résumés peut être évincé par un autre (R-17, `docs/architecture/risks/register.md`).

[Existant vérifié] Un refus `QUOTA_EXHAUSTED` ne dit pas quand l'heure de l'application se ferme : `docs/etude/integration.md` demande à l'adaptateur d'« espacer les demandes suivantes » sans lui donner de durée.

[Existant vérifié] Les valeurs de partage d'ARCH-008 (accepté), une file de 4 et un quota de 600 par heure, sont provisoires et attendent un relevé de charge (R-07). `qualification-minos`, `qualification-jarvis` et `moteur-unique` doivent relever cette charge, celle de trois applications sur un seul moteur ; sans mesure dans la passerelle, ils la relèvent à la main dans les journaux.

[Décision] ARCH-009 (accepté) ouvre H-13, H-14, H-32, H-33 et H-34 ; il n'ouvre pas ce changement, qui attend un ADR accepté.

## What Changes

- Compter les demandes terminées par application, opération et issue, avec leurs durées d'attente et de moteur.
- Exposer ces compteurs par une route réservée à un droit `metrics`.
- Publier dans `/health/ready` l'état de chaque opération servie.
- Annoncer par `Retry-After` la fin de l'heure d'une application dont le quota est épuisé.
- Aucune demande ni aucune réponse existante ne change de corps.

## Capabilities

### New Capabilities

- `service-observability` : mesurer l'usage et l'état de la passerelle sans en enregistrer le contenu — préfixe d'exigence `OBS`

### Modified Capabilities

Aucune : « Disponibilité » de `local-summary` garde son sens, le statut de `/health/ready` reste celui du résumé ; OBS-04 décrit le corps qui s'y ajoute. ISO-04 de `client-isolation` garde ses deux codes ; OBS-05 décrit l'en-tête qui accompagne l'un d'eux.

## Hors périmètre

- Le préchargement du modèle des vecteurs : dans un moteur qui ne garde qu'un modèle, il déchargerait celui des résumés. La décision reste ouverte dans R-15.
- Un tableau de bord, une alerte, un stockage des mesures : les compteurs vivent en mémoire.
- Les mesures du moteur lui-même, mémoire graphique comprise.
- Le suivi des budgets distants, qui relève de M3.

## Impact

- **Type et jalon** : fonctionnel, M2
- **Parties touchées** : Réception HTTP, Identité et admission, Moteur et disponibilité, Assemblage et configuration ; une partie nouvelle, « Mesures », à ajouter à la carte des parties d'`openspec/config.yaml`
- **Application et opérations** : ARGOS, pour le délai d'un refus de quota ; MINOS et JARVIS, pour leur relevé de charge (H-13, H-14) ; les trois, pour la qualification commune de H-33. Les compteurs et l'en-tête valent pour les trois opérations, sans écart
- **Effets coûteux à inverser** : contrat HTTP (route, droit, en-tête et corps de `/health/ready` ajoutés)
- **Contrats et clients** : `docs/api/heimdall.yaml` ; un client qui ignore l'en-tête et le corps ajoutés n'est pas touché
- **ADR** : ARCH-002, ARCH-008 et ARCH-009 (acceptés) sont respectés : une application ne lit rien d'une autre, usages compris. Aucun nouvel ADR si les compteurs sont écrits sans dépendance nouvelle ; une bibliothèque de mesures en exigerait un
- **Dépendances et licences** : aucune dans la proposition
- **Tâches du backlog** : H-37. Sert H-13, H-14 et H-33
- **Documentation durable** : `docs/architecture/arc42/08-concepts-transverses.md`, `docs/architecture/diagrams/service-observability.md`, `docs/etude/exploitation.md`, `docs/etude/integration.md`

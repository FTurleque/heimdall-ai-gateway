# Proposal

## Why

L'audit du dépôt au commit `723c00f` (rapport hors dépôt) relève neuf écarts entre la documentation et le dépôt. Chacun est relu sur `main` au commit `c6fb1f6`. Une page fausse coûte plus qu'une page absente : elle guide une bascule ou une exploitation.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-DOC-21 | Moyenne | `docs/project/STATUS.md` et `docs/etude/backlog.md` disent « livraison par la campagne » pour des tâches fusionnées. Le tableau du backlog n'a pas de ligne H-31. Le backlog dit que H-43 « attend l'accord du propriétaire », alors qu'elle est terminée |
| AUD-DOC-23 | Moyenne | `README.md`, `docs/ROADMAP.md` et `docs/architecture/arc42/01-introduction-objectifs.md` ne citent ni la génération, ni les compteurs, ni le client de référence. L'introduction dit « Aucune capacité n'est livrée » |
| AUD-DOC-24 | Moyenne | Dix passages d'arc42 03, 04, 05, 07, 08 et de `docs/etude/integration.md` décrivent la passerelle d'avant M2 : relations « pas décidées », interfaces sans `POST /v1/generations`, quota « résumés et vecteurs confondus » |
| AUD-DOC-25 | Faible | `docs/architecture/arc42/08-concepts-transverses.md` et `docs/etude/integration.md` donnent 503 à une demande de vecteurs sans politique, sans dire que 401 et 403 passent d'abord |
| AUD-DOC-26 | Faible | Des pages de `docs/architecture/diagrams/` portent des signatures périmées et citent comme changements en cours des changements archivés |
| AUD-DOC-27 | Faible | La licence de HEIMDALL est présentée comme à choisir alors que `LICENSE` existe ; `docs/etude/validation.md` dit PIT « planifié » alors que la CI l'exécute |
| AUD-DOC-29 | Faible | `docs/project/STATUS.md` publie les chiffres de contrôle du 24 décembre 2026 ; la version d'OpenSpec citée diffère de celle qui est épinglée |
| AUD-DOC-30 | Faible | `docs/api/heimdall.yaml` s'intitule « pilote local proposé » et ne déclare ni l'en-tête `Server-Timing` ni la réponse 500 |
| AUD-DOC-31 | Info | `docs/architecture/quality/scenarios.md` et `docs/architecture/risks/register.md` citent DATA-001 sans dire qu'il est proposé |

## What Changes

- Dire l'état présent de chaque tâche, avec sa pull request.
- Présenter les opérations livrées dans les pages d'entrée et dans arc42.
- Corriger codes d'erreur, signatures, licence et statuts d'ADR.
- Déclarer dans le contrat l'en-tête et la réponse que la passerelle rend déjà.
- Aligner les tâches préalables de `qualification-minos` et de `qualification-jarvis` sur ARCH-009, accepté.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Aucun comportement ne change : le contrat décrit ce que la passerelle rend déjà.

### Modified Capabilities

Aucune.

## Hors périmètre

- Changer un comportement pour l'accorder à une page : un tel écart devient un constat.
- Les vues que H-48, H-49 et H-50 mettent à jour elles-mêmes.
- Les conclusions des rapports de mesure : `consolider-banc` (H-51).
- Accepter DATA-001 : décision du propriétaire.

## Impact

- **Type et jalon** : documentaire, audit
- **Parties touchées** : documentation de toutes les parties ; Réception HTTP pour le contrat
- **Application et opérations** : ARGOS, MINOS et JARVIS lisent `docs/etude/integration.md` ; `summary`, `vectors` et `generation`
- **Effets coûteux à inverser** : aucun
- **Contrats et clients** : contrat complété sans rupture ; la version suit la règle de `docs/developer/versions.md`. Aucune PR chez un client
- **ADR** : aucun ne change ; ARCH-009 à ARCH-015 (acceptés) et DATA-001 (proposé) sont cités
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-52. Dépend de H-48, H-49 et H-50, qui changent le code décrit ; dernier lot de l'audit
- **Documentation durable** : pages citées dans le tableau

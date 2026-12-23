# Proposal

## Why

L'audit du 19 décembre 2026 (commit `67ab1d2`, rapport hors dépôt) relève que le banc a grandi par scripts d'entrée : six scripts, 1 772 lignes, recopient les mêmes utilitaires. Une correction se répète à plusieurs endroits et les copies divergent déjà.

| Constat | Sévérité | [Existant vérifié] |
| --- | --- | --- |
| AUD-ARC-01 | Moyenne | `untilReady` existe dans `benchmarks/h10.mjs` (400 s) et `benchmarks/m1.mjs` (300 s) ; `requireFreeMemory` dans `delegation.mjs` et `recette-argos.mjs` ; `startEngine` dans `delegation.mjs` et `essai-system.mjs`, en plus de `benchmarks/src/engine.mjs` ; `docker` dans `h10.mjs` et deux scripts de `docs/benchmarks/m2/` ; le chemin du jar dans sept fichiers |
| AUD-TST-08 | Faible | Aucun test n'importe `engine.mjs`, `sonde.mjs` ni `prepare.mjs` de `benchmarks/src/` |
| AUD-QUA-01 | Faible | `composeProfile` fait environ 100 lignes et `windowsProfile` environ 75 dans `benchmarks/h10.mjs` |
| AUD-ARC-06 | Faible | `benchmarks/src/report.mjs` importe `runner.mjs` pour la seule fonction `readRaw` |
| AUD-QUA-04 | Faible | Trois `catch` de `benchmarks/h10.mjs` rendent un statut nul sans la cause : une sonde en échec ressemble à une donnée absente |

## What Changes

- Tester les trois modules sans test, puis réunir les utilitaires recopiés dans `benchmarks/src/`.
- Découper les deux profils de `h10.mjs` en étapes nommées.
- Séparer la lecture des résultats de l'exécution d'une campagne.
- Conserver la cause d'une sonde en échec.
- Accepter `host.docker.internal` comme nom d'hôte de la passerelle du poste : Quarkus 3.40 le refuse, ce que montre le rejeu de la recette Windows.

## Capabilities

### New Capabilities

Aucune : `skip_specs: true`. Le remaniement garde les commandes, les mesures et les formats publiés.

### Modified Capabilities

Aucune : les exigences `EVAL-xx` de `gateway-evaluation` gardent leur texte.

## Hors périmètre

- Déplacer les scripts de `docs/benchmarks/m2/` (AUD-QUA-06, information) : ils restent à côté de la mesure qu'ils produisent.
- Rejouer les campagnes M0 et M1.
- Le seuil de classement des 429 et l'échantillonneur Linux (AUD-PER-06, AUD-PER-07, informations).

## Impact

- **Contrats et clients** : contrat inchangé ; un client en conteneur joint la passerelle du poste
- **ADR** : aucun
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-24. Dépend de H-23, qui modifie la recette Compose de `h10.mjs`
- **Documentation durable** : `docs/benchmarks/README.md`

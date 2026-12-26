# Origine du jeu de contrat

`cases.json`, `valid/` et `invalid/` sont une copie sans modification du dossier `manifests/contract/` de JARVIS Watchtower (dépôt privé `FTurleque/jarvis-watchtower`).

- Commit : `d4a4cf577c11a4d9fda197130e4c7e2df44d18a2`, branche `integration/contrat-manifestes`.
- Contenu : 36 cas synthétiques, dont 30 de portée `common`. Ni manifeste réel, ni instruction.
- Accord de copie : propriétaire, 25 décembre 2026 ([manifeste de campagne](../../../../../../docs/project/sprints/campaigns/tous-ouverts.json)).

`ManifestContractTest` exécute les cas `common`. Les cas de portée `watchtower` sont des règles de publication que la passerelle n'applique pas.

Pour mettre la copie à jour, reprendre les mêmes fichiers d'un commit plus récent de Watchtower, sans les modifier, et changer le commit ci-dessus.

# Archgate et décisions d'architecture

Le registre unique est [`docs/architecture/adr`](../architecture/adr/README.md), déclaré dans `.archgate/config.json`. `.archgate/adrs/` ne contient qu'un renvoi attendu par la détection du projet.

## Commandes

```powershell
archgate adr list
```

```powershell
archgate check --verbose
```

`archgate review-context` résume les décisions applicables aux fichiers modifiés par rapport à `origin/main` : cette branche doit être récupérée en CI (`fetch-depth: 0`). `archgate check` analyse tout le dépôt.

| Code | Sens |
| --- | --- |
| 0 | Aucune violation. Sans règle chargée, ce code ne prouve rien : `verify` exige l'exécution de chaque règle déclarée. |
| 1 | Violation d'une règle bloquante |
| 2 | Une règle n'a pas pu s'exécuter |

## Règles

Chaque règle vit à côté de sa décision, dans `ADR-NNNN-<slug>.rules.ts`.

| Décision | Règles | Gravité |
| --- | --- | --- |
| ADR-0002 | Adresse par défaut du moteur en boucle locale | avertissement |
| ADR-0003 | Aucun choix de modèle, d'URL ou de priorité dans le contrat | avertissement |
| ADR-0005 | Identifiant, titre, statut, sections, unicité du registre, références | erreur |

Une décision proposée n'est pas une politique : ses règles restent en avertissement jusqu'à son acceptation. ADR-0005 fait exception, bien que proposé : ses règles bloquent, car elles contrôlent la cohérence des fichiers du registre et n'imposent aucun choix au produit. Si le propriétaire refuse ADR-0005, retirer ces règles. Les frontières entre paquets Java sont vérifiées par ArchUnit, pas ici.

Ne pas ajouter de hook global. Les fichiers `rules.d.ts`, régénérés par la CLI, sont ignorés par Git.

## Mettre à niveau

1. Télécharger la nouvelle archive depuis la publication officielle, comparer son empreinte à celle publiée, puis la reporter avec la version dans `tools/foundation/versions.json`.
2. Relancer `setup`, puis `verify`.

`setup` utilise `archgate` du poste si sa version est la bonne, sinon une copie vérifiée dans `.cache/`.

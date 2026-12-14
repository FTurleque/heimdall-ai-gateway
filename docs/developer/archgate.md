# Archgate et décisions d'architecture

Le registre unique est [`docs/architecture/adr`](../architecture/arc42/09-decisions.md), déclaré dans `.archgate/config.json`. `.archgate/adrs/` ne contient qu'un renvoi attendu par la détection du projet.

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

## Écrire une décision

1. Choisir le préfixe du domaine : ARCH, BE, FE, DATA, GEN ou SEC. Prendre le numéro suivant de ce préfixe.
2. Copier la structure d'un ADR existant, au statut `Proposé`, avec ses critères et l'option « ne rien faire ».
3. Ajouter sa ligne à l'[index](../architecture/arc42/09-decisions.md), avec le même statut et la même date.
4. Exécuter `node scripts/foundation/verify.mjs --only=registry,rules,links`.

Le dossier du registre ne contient que des décisions et leurs règles. `tools/foundation/tsconfig.rules.json` contrôle le typage des règles.

## Règles

Chaque règle vit à côté de sa décision, dans `<PRÉFIXE>-<NNN>-<slug>.rules.ts`.

| Décision | Règles | Gravité |
| --- | --- | --- |
| SEC-001 | Adresse par défaut du moteur en boucle locale | avertissement |
| ARCH-002 | Aucun choix de modèle, d'URL ou de priorité dans le contrat | avertissement |
| GEN-001 | Identifiant, titre, statut, sections, unicité du registre, références | erreur |

Une décision proposée n'est pas une politique : ses règles restent en avertissement jusqu'à son acceptation. Celles de GEN-001, accepté, bloquent. Les frontières entre paquets Java sont vérifiées par ArchUnit, pas ici.

Ne pas ajouter de hook global. Les fichiers `rules.d.ts`, régénérés par la CLI, sont ignorés par Git.

## Mettre à niveau

1. Télécharger la nouvelle archive depuis la publication officielle, comparer son empreinte à celle publiée, puis la reporter avec la version dans `tools/foundation/versions.json`.
2. Relancer `setup`, puis `verify`.

`setup` utilise `archgate` du poste si sa version est la bonne, sinon une copie vérifiée dans `.cache/`.

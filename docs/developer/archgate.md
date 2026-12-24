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
2. Partir d'un gabarit de [`gabarit/`](../architecture/adr/gabarit/), au statut `Proposé`, avec ses critères et l'option « ne rien faire ».
3. Ajouter sa ligne à l'[index](../architecture/arc42/09-decisions.md), avec le même statut et la même date.
4. Exécuter `node scripts/foundation/verify.mjs --only=registry,rules,links`.

Le dossier du registre ne contient que des décisions, leurs règles et le dossier `gabarit/`, réservé aux gabarits d'ADR ([GEN-002](../architecture/adr/GEN-002-registre-unique-et-gabarits.md)). `tools/foundation/tsconfig.rules.json` contrôle le typage des règles.

## Règles

Chaque règle vit à côté de sa décision, dans `<PRÉFIXE>-<NNN>-<slug>.rules.ts`.

| Décision | Règles | Gravité |
| --- | --- | --- |
| SEC-001 | Adresse par défaut du moteur en boucle locale | erreur |
| ARCH-002 | Aucun choix de modèle, d'URL ou de priorité dans le contrat | erreur |
| GEN-002 | Identifiant, titre, statut, sections, unicité du registre, références | erreur |

Une décision proposée n'est pas une politique : ses règles restent en avertissement jusqu'à son acceptation. Les règles d'une décision acceptée bloquent. Les frontières entre paquets Java sont vérifiées par ArchUnit, pas ici.

Ne pas ajouter de hook global. Les fichiers `rules.d.ts`, régénérés par la CLI, sont ignorés par Git.

### Remplacer une décision qui porte des règles

Le fichier de règles suit la décision en vigueur : il change de nom à l'acceptation de la remplaçante. Dans chaque état, une seule décision porte les règles, et aucune période ne reste sans contrôle.

**Type** : `stateDiagram-v2` (UML) · **Portée** : remplacement d'une décision et transfert de ses règles

```mermaid
stateDiagram-v2
    state "Décision en vigueur, avec ses règles" as vigueur
    state "Remplaçante proposée, décision en vigueur avec ses règles" as proposee
    state "Remplaçante en vigueur, règles transférées" as remplacee
    [*] --> vigueur
    vigueur --> proposee: rédaction
    proposee --> vigueur: rejet par le propriétaire
    proposee --> remplacee: acceptation par le propriétaire
```

## Mettre à niveau

1. Télécharger la nouvelle archive depuis la publication officielle, comparer son empreinte à celle publiée, puis la reporter avec la version dans `tools/foundation/versions.json`.
2. Relancer `setup`, puis `verify`.

`setup` utilise `archgate` du poste si sa version est la bonne, sinon une copie vérifiée dans `.cache/`.

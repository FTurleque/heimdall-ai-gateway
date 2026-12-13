# Registre des décisions

Registre unique, lu par Archgate ([guide](../../developer/archgate.md)). Les cinq décisions sont proposées ; aucune n'est acceptée.

| ID | Décision | Statut | Domaine | Anciens chemins |
| --- | --- | --- | --- | --- |
| [ADR-0001](ADR-0001-choix-du-moteur-de-routage.md) | Choix du moteur de routage | proposé | architecture | `docs/adr/ADR-0001.md` |
| [ADR-0002](ADR-0002-traitement-local-et-acces-distant.md) | Traitement local et accès distant | proposé | security | `docs/adr/ADR-0002.md` |
| [ADR-0003](ADR-0003-frontiere-entre-metier-et-inference.md) | Frontière entre métier et inférence | proposé | architecture | `docs/adr/ADR-0003.md` |
| [ADR-0004](ADR-0004-compatibilite-vectorielle.md) | Compatibilité vectorielle | proposé | data | `docs/adr/ADR-0004.md` |
| [ADR-0005](ADR-0005-registre-unique-et-roles-documentaires.md) | Registre unique et rôles documentaires | proposé | general | — |

## Écrire une décision

Un ADR fixe un choix durable entre plusieurs options, coûteux à inverser. Une mesure va dans `docs/benchmarks/`, une exigence dans OpenSpec, une description dans arc42.

1. Copier le [gabarit](gabarit/template.md) sous `ADR-NNNN-<slug>.md`, avec le numéro suivant de l'index.
2. Ajouter la ligne à cet index, statut « proposé ».
3. Exécuter `archgate check --verbose`.

Pour accepter une décision, joindre le résultat de validation, la date et le responsable. Conserver les décisions remplacées avec un lien vers leur successeur.

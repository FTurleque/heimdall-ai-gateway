# Proposal

## Why

[Existant vérifié] SEC-001 (accepté) interdit tout envoi hors du poste. Sous Windows, la recette observe les connexions établies, sans rien bloquer (D-05, `docs/architecture/risks/register.md`).

[Décision] Le propriétaire reporte cette preuve à part le 30 décembre 2026 : elle demande une règle de pare-feu qu'il pose lui-même, et ARCH-016 sert les applications sous Compose.

## What Changes

- Servir les trois opérations sous Windows pendant qu'un pare-feu bloque toute sortie de la passerelle et du moteur, et relever les tentatives bloquées.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `network-egress` : preuve sous Windows (EGR-02, ajoutée)

## Hors périmètre

- La preuve sous Compose : `non-sortie-reseau` (H-54).

## Impact

- **Type et jalon** : outillage, dette D-05 de M1
- **Parties touchées** : Banc de mesure
- **Application et opérations** : `summary`, `vectors` et `generation`
- **Effets coûteux à inverser** : aucun ; la règle de pare-feu de l'essai se retire
- **Contrats et clients** : aucun
- **ADR** : aucun nouveau ; SEC-001 (accepté) est la règle prouvée
- **Dépendances et licences** : aucune
- **Tâches du backlog** : H-58. Après H-54, qui écrit le verdict commun (EGR-03)
- **Documentation durable** : `docs/etude/exploitation.md`, `docs/architecture/risks/register.md`

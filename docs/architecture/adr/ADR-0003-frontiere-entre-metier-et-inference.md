---
id: ADR-0003
title: ADR-0003 — Frontière entre métier et inférence
domain: architecture
rules: true
---

# ADR-0003 — Frontière entre métier et inférence

**Statut proposé** · 13 décembre 2026 · Responsable : propriétaire du projet

## Context

Les applications ont déjà leurs quotas et leurs règles de continuité. Les déplacer dans HEIMDALL créerait deux sources de vérité.

Options étudiées : relais transparent du protocole fournisseur, façade OpenAI générique, opération métier étroite et versionnée.

## Decision

Conserver les quotas par espace chez ARGOS. Exposer une opération de résumé versionnée avec identité serveur et erreurs stables. Ne pas exposer une URL libre ni relayer arbitrairement le protocole fournisseur.

## Do's and Don'ts

### Do

- Déduire le client du jeton et la route de la politique serveur.
- Refuser toute propriété inconnue du corps.

### Don't

- Accepter dans la demande un modèle, une URL, un fournisseur ou une identité.
- Faire dépendre le domaine du protocole ou du SDK d'un fournisseur.

## Consequences

Chaque client conserve un adaptateur. Une façade OpenAI générique reste à évaluer pour les clients qui en ont réellement besoin.

Retour arrière : restaurer le fournisseur existant du client avec une option de configuration.

Conditions de révision : plusieurs clients dont le contrat étroit ne couvre pas le besoin.

## Compliance and Enforcement

Acceptation : tests de contrat et mode dégradé ARGOS (T01, T03, T05, T10).

Règle `contract-exposes-no-routing-choice` (avertissement) : le schéma d'entrée d'OpenAPI refuse les propriétés inconnues et ne déclare aucun choix de routage. La direction des dépendances Java relève d'ArchUnit, dans le prototype.

## References

- [Contrat proposé](../../api/heimdall.yaml)
- [Intégration des clients](../../etude/integration.md)

# ADR-0003 — Frontière entre métier et inférence

**Statut proposé** · 13 décembre 2026

## Contexte

Les applications ont déjà leurs quotas et leurs règles de continuité.

## Décision proposée

Conserver les quotas par espace chez ARGOS. Exposer une opération de résumé versionnée avec identité serveur et erreurs stables. Ne pas exposer une URL libre ni relayer arbitrairement le protocole fournisseur.

## Conséquences et alternative

Chaque client conserve un adaptateur. Une façade OpenAI générique reste à évaluer pour les clients qui en ont réellement besoin.

## Acceptation et réversibilité

Tests de contrat et mode dégradé ARGOS. Restaurer son fournisseur existant avec une option de configuration.

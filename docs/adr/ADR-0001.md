# ADR-0001 — Choix du moteur de routage

**Statut proposé** · 13 décembre 2026

## Contexte

Le partage direct fonctionne, mais il manque un contrôle commun des clients.

## Décision proposée

Comparer les quatre chemins en M0. Limiter le prototype spécifique à un processus Quarkus et un seul cas d’usage.

## Conséquences et alternative

Un proxy réutilisé réduit le code à maintenir. Une double passerelle ajoute de la latence et deux politiques à synchroniser.

## Acceptation et réversibilité

Rapport M0 complet, classement reproductible et retour au fournisseur direct.

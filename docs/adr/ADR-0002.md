# ADR-0002 — Traitement local et accès distant

**Statut proposé** · 13 décembre 2026

## Contexte

Un modèle accessible sur un serveur local peut dépendre de services distants.

## Décision proposée

Désactiver le cloud Ollama en M1. En M3 exiger une permission positive par client, tâche, catégorie de données et fournisseur. Appliquer la politique la plus restrictive.

## Conséquences et alternative

Une panne réduit la disponibilité des résumés. Un repli automatique serait plus disponible mais violerait la contrainte de destination.

## Acceptation et réversibilité

Tests sans accès extérieur, avec politique absente et moteur arrêté. Désactiver toutes les routes distantes pour revenir au profil local.
